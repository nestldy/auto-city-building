package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import ru.gorod.RoadLinks.End;

/** Detect open road sections in world coordinates, including streets built before the journal existed. */
final class StreetJoin {
    private static final int SNAP=3, MAX=25;
    private record Port(End at,Settings street){}
    record Bridge(int shift,int distance,Settings other){}
    record Side(Settings branch,RoadLinks.Link link){}
    private final World world;
    private final BlockPos origin;
    private final int turn;
    StreetJoin(World world,BlockPos origin,int turn){this.world=world;this.origin=origin;this.turn=turn;}
    String get(End e,int x,int z){return RoadLinks.get(world,origin,turn,e,x,z);}
    boolean road(End e,int x,int z){return RoadCut.road(get(e,x,z));}
    static int radius(Settings s){return Streets.width(s)/2-s.walk;}
    // Scan from a lane, not the median, and permit a single bordered divider.
    private int edge(End e,int x,int dir){
        for(int i=0;i<27;i++,x+=dir){
            if(road(e,x+dir,0))continue;
            if(RoadCut.divider(get(e,x+dir,0))&&RoadLinks.marking(get(e,x,0))&&RoadLinks.marking(get(e,x+dir*2,0)))continue;
            return x;
        }
        return x;
    }
    private Port port(End scan,int u){
        if(!road(scan,u,0)||road(scan,u,1))return null;
        int left=edge(scan,u,-1),right=edge(scan,u,1),rad=(right-left)/2,mid=left+rad;
        if(left+2*rad!=right||rad<2||rad>13||rad%2==1&&rad%4!=1)return null;
        var e=new End(scan.x(mid,0),scan.z(mid,0),scan.r());
        if(road(e,1,1)||road(e,-1,1))return null;
        int good=0,border=0,paint=0,gray=0;
        for(int j=0;j>=-6;j--){
            if(!road(e,-rad+1,j)||!road(e,rad-1,j)||road(e,rad+1,j)||road(e,-rad-1,j))continue;
            if(RoadCut.asphalt(get(e,1,j))||RoadCut.asphalt(get(e,-rad+1,j)))gray++;
            if(RoadLinks.marking(get(e,-rad,j))&&RoadLinks.marking(get(e,rad,j)))border++;
            if(get(e,rad%2==1?1:rad%4==0?0:2,j).equals("yellow_concrete"))paint++;
            good++;
        }
        if(good<4||border<2||gray<2)return null;
        var a=Catalog.fresh(1,11);
        a.speed=3;a.paveGap=0;a.lanes=rad/2;a.walk=0;
        if(rad%2!=0)a.divider=get(e,0,0).equals("moss_block")?2:1;
        a.marking=paint>0?1:0;
        for(int x=1;x<=6;x++){
            if(!RoadLinks.walk(get(e,-rad-x,0))||!RoadLinks.walk(get(e,rad+x,0)))break;
            a.walk++;
        }
        return new Port(e,a);
    }
    // A solid facade or a third road in the gap is not an invitation to extend.
    private boolean open(End e,int length,int radius,int shift){
        for(int j=1;j<length;j++){
            int center=Math.round((float)shift*j/length);
            for(int u=-radius;u<=radius;u++){
                var a=AutoWalk.at(origin,turn,e.x(center+u,j),e.z(center+u,j));
                if(!world.isChunkLoaded(a)||!world.isInBuildLimit(a))return false;
                var floor=world.getBlockState(a);
                if(floor.hasBlockEntity()||!floor.getFluidState().isEmpty()||RoadCut.road(RoadLinks.name(floor)))return false;
                var above=world.getBlockState(a.up());
                if(above.isAir()||above.isReplaceable())continue;
                String b=RoadLinks.name(above);
                if(b.endsWith("_log")||b.endsWith("_leaves")||b.equals("polished_andesite")||
                    b.equals("polished_blackstone")||b.equals("polished_blackstone_wall"))continue;
                return false;
            }
        }
        return true;
    }
    Bridge ahead(Settings s,End e){
        int rad=radius(s);
        for(int j=1;j<=MAX;j++){
            End back=new End(e.x(0,j),e.z(0,j),(e.r()+2)&3);
            int seed=road(back,0,0)?0:road(back,1,0)?1:road(back,-1,0)?-1:road(back,2,0)?2:road(back,-2,0)?-2:99;
            if(seed==99)continue;
            var hit=port(back,seed);
            if(hit==null)return null;
            int shift=Plan.rx(hit.at.x()-e.x(),hit.at.z()-e.z(),-e.r());
            if(Math.abs(shift)>SNAP||rad!=radius(hit.street)||!open(e,j,rad,shift))return null;
            return new Bridge(shift,j,hit.street);
        }
        return null;
    }
    BlockPos snap(Settings s){
        if(s.mode!=1||s.bend!=0||s.edits.length>0)return origin;
        int best=Integer.MAX_VALUE,dx=0,dz=0;
        for(var e:RoadLinks.ends(s)){
            Bridge b=ahead(s,e);
            if(b==null||b.distance>=best)continue;
            best=b.distance;
            dx=Plan.rx(b.shift,0,e.r());dz=Plan.rz(b.shift,0,e.r());
        }
        return origin.add(dx,0,dz);
    }

    // Only the terminal zebra of a straight segment is redundant. A junction
    // crossing starts further back and is left intact.
    boolean terminal(End e,int rad){
        for(int i=1;i<=3;i++)
            if(!RoadCut.paint(get(e,1,-i))||!RoadCut.asphalt(get(e,rad,-i)))return false;
        return true;
    }
    void bridge(Plan p,Settings s,End e,Bridge b,boolean existing){
        int rad=radius(s),d=b.distance;
        End other=new End(e.x(b.shift,d),e.z(b.shift,d),(e.r()+2)&3);
        boolean near=existing?terminal(e,rad):s.mode==1&&s.crosswalk&&
            (s.bend==1||s.bend==2||s.bend==0&&(s.length>35||e.z()==0)||s.bend==4);
        int start=near?-3:0,finish=d+(terminal(other,rad)?3:0);
        int width=rad+Math.min(s.walk,b.other.walk);
        var road=s.copy();road.mode=1;road.bend=0;road.length=d+8;
        road.fixtures=road.trees=road.crosswalk=false;road.walk=width-rad;
        var tiles=new Plan();Streets.generate(tiles,road);
        for(int j=start;j<=finish;j++){
            int center=Math.round((float)b.shift*Math.clamp(j,0,d)/d);
            int h=j<=0||j>=d?rad:width;
            for(int i=-h;i<=h;i++){
                int x=e.x(i+center,j),z=e.z(i+center,j);
                p.set(x,0,z,tiles.get(i,0,j+3));
                if(road.divider==3&&i==0)p.set(x,1,z,"azalea_leaves[persistent=true]");
            }
        }
        p.note("Соединения дорог");
    }
    // Scan both flanks as well, so an avenue placed last accepts existing
    // perpendicular stubs. Skip all remaining lanes of each recognized mouth.
    List<Side> sides(Settings main){
        if(main.mode!=1||main.bend!=0||main.edits.length>0)return List.of();
        var out=new ArrayList<Side>();
        int rad=radius(main);
        for(int sign:new int[]{-1,1}){
            int dir=sign>0?1:3;
            int last=-100;
            for(int k=4;k<main.length-4;k++){
                for(int d=Math.max(1,rad-2);d<=rad+main.walk+MAX;d++){
                    var e=new End(sign*d,k,dir);
                    if(!road(e,0,0))continue;
                    var port=port(e,0);
                    if(port==null)break;
                    var end=port.at;
                    int mid=end.z(),u=radius(port.street);
                    if(mid-u<2||mid+u>=main.length-2||mid-u<=last)break;
                    if(!open(end,d-rad,u,0))break;
                    out.add(new Side(port.street,new RoadLinks.Link(end,d,main)));
                    last=mid+u;k=Math.max(k,last);
                    break;
                }
            }
        }
        return out;
    }
    RoadLinks.Patch repair(){
        RoadLinks.Patch best=null;
        for(int r=0;r<4;r++)for(int z=-31;z<=3;z++){
            var scan=new End(Plan.rx(0,z,r),Plan.rz(0,z,r),r);
            for(int u=-14;u<=14;u++){
                if(!road(scan,u,0)||road(scan,u,1))continue;
                var port=port(scan,u);
                if(port==null)continue;
                var a=port.street;var e=port.at;
                int mid=Plan.rx(e.x(),e.z(),-r);
                u=mid+radius(a);
                if(Math.abs(mid)>radius(a)+4)continue;
                Bridge gap=ahead(a,e);
                var joint=gap==null?RoadLinks.probe(world,origin,turn,a,e):null;
                if(gap==null&&(joint==null||joint.center()<=radius(joint.through())||
                    !open(e,joint.center()-radius(joint.through()),radius(a),0)))continue;
                int dist=gap==null?joint.center()-radius(joint.through()):gap.distance;
                if(z+dist< -3)continue;
                int score=Math.abs(mid)*5+Math.abs(z)+dist;
                if(best!=null&&best.score()<=score)continue;
                Plan plan=new Plan();
                if(gap!=null)bridge(plan,a,e,gap,true);
                else RoadLinks.attach(plan,a,joint);
                best=new RoadLinks.Patch(a,joint,score,plan);
            }
        }
        return best;
    }
}
