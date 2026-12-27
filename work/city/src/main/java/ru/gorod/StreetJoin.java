package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import ru.gorod.StreetEnds.End;

/** Detect open road sections in world coordinates, including streets built before the journal existed. */
final class StreetJoin {
    private static final int SNAP=3, MAX=25;
    private record Port(End at,Settings street){}
    record Bridge(int shift,int distance,Settings other,int cap){}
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
    // A rounded tip is only one block wide. Verify the two kerbs, the
    // widening surface and the full-width section before treating it as a road.
    private int rounded(End e,int r){
        if(!road(e,0,0)||!RoadCut.walk(get(e,-1,0))||!RoadCut.walk(get(e,1,0)))return 0;
        for(int n=r+1;n>=2;n--){
            boolean fits=true;
            for(int j=1;j<=n&&fits;j++){
                int edge=StreetEnds.roundedWidth(r,n,j);
                for(int sign:new int[]{-1,1}){
                    if(!road(e,sign*edge,-j)||!road(e,sign*Math.max(1,edge-1),-j)
                       ||edge<r&&!RoadCut.walk(get(e,sign*(edge+1),-j))){fits=false;break;}
                }
            }
            if(fits&&road(e,1-r,-n-1)&&road(e,r-1,-n-1))return n;
        }
        return 0;
    }
    Bridge ahead(Settings s,End e){
        int rad=radius(s);
        for(int j=1;j<=MAX;j++){
            End back=new End(e.x(0,j),e.z(0,j),(e.r()+2)&3);
            int seed=road(back,0,0)?0:road(back,1,0)?1:road(back,-1,0)?-1:road(back,2,0)?2:road(back,-2,0)?-2:99;
            if(seed==99)continue;
            var hit=port(back,seed);
            if(hit==null){
                End tip=new End(back.x(seed,0),back.z(seed,0),back.r());
                int n=rounded(tip,rad);
                if(n==0||!open(e,j,rad,-seed))return null;
                return new Bridge(-seed,j,s,n);
            }
            int shift=Plan.rx(hit.at.x()-e.x(),hit.at.z()-e.z(),-e.r());
            if(Math.abs(shift)>SNAP||rad!=radius(hit.street)||!open(e,j,rad,shift))return null;
            return new Bridge(shift,j,hit.street,0);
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

    // Infer the phase in older worlds from six consecutive dashes/gaps,
    // and from the first roadside pole. Leave ambiguous observations alone.
    boolean phase(Settings s,Plan p){
        if(s.mode!=1||s.special()||s.closed()||StreetEnds.junction(s)||s.edits.length>0)return false;
        for(var e:StreetEnds.ends(s)){
            var b=ahead(s,e);
            if(b==null)continue;
            int sign=NetworkFit.sign(e),tip=StreetEnds.atEnd(s,e,p)+sign*b.distance;
            int r=radius(s),u=r-4;
            if(u>=0&&s.marking!=2){
                int first=b.cap>0?b.cap+1:4;
                String paint=Buildings.palette(s)[15];
                int found=-1;
                for(int phase=0;phase<6;phase++){
                    boolean matches=true;
                    for(int i=first;i<first+6;i++){
                        String id=get(e,u+b.shift,b.distance+i);
                        boolean white=id.equals(paint);
                        boolean predicted=Math.floorMod(phase+s.phaseDirection*(tip+sign*i),6)<3;
                        if(white!=predicted||!white&&!RoadCut.asphalt(id)){matches=false;break;}
                    }
                    if(matches){found=phase;break;}
                }
                if(found>=0)s.stripePhase=found;
            }
            if(s.fixtures&&s.walk>0){
                int offset=r+Math.min(s.walk,s.variant==5?4:s.grass==1?1:2);
                for(int j=0;j<=s.spacing+4;j++)for(int side:new int[]{-1,1}){
                    int x=b.shift+side*offset,z=b.distance+j;
                    var pos=AutoWalk.at(origin,turn,e.x(x,z),e.z(x,z)).up(2);
                    if(world.isChunkLoaded(pos)&&LampRepair.pole(RoadLinks.name(world.getBlockState(pos)))&&
                       LampRepair.pole(RoadLinks.name(world.getBlockState(pos.up())))){
                        s.lampPhase=Math.floorMod(tip+sign*j,s.spacing);return true;
                    }
                }
            }
            return true;
        }
        return false;
    }

    // Only the terminal zebra of a straight segment is redundant. A junction
    // crossing starts further back and is left intact.
    boolean terminal(End e,int rad){
        for(int i=1;i<=3;i++)
            if(!RoadCut.paint(get(e,1,-i))||!RoadCut.asphalt(get(e,rad,-i)))return false;
        return true;
    }
    void bridge(Plan p,Settings s,End e,Bridge b,boolean existing){
        if(!existing)StreetEnds.open(p,s,e);
        int rad=radius(s),d=b.distance;
        End other=new End(e.x(b.shift,d),e.z(b.shift,d),(e.r()+2)&3);
        int start=existing&&terminal(e,rad)?-3:0,finish=d+(b.cap>0?b.cap:terminal(other,rad)?3:0);
        int width=rad+Math.min(s.walk,b.other.walk);
        var road=new Streets(p,s);
        int along=StreetEnds.atEnd(s,e,p),sign=NetworkFit.sign(e);
        for(int j=start;j<=finish;j++){
            int center=Math.round((float)b.shift*Math.clamp(j,0,d)/d);
            int h=j<=0||j>=d?rad:width;
            for(int i=-h;i<=h;i++){
                int x=e.x(i+center,j),z=e.z(i+center,j);
                p.set(x,0,z,road.material(i,along+sign*j,false));
                if(s.divider==3&&i==0)p.set(x,1,z,"azalea_leaves[persistent=true]");
            }
            if(!existing&&j>0&&j<d&&s.fixtures&&width>rad&&Math.floorMod(along+sign*j-s.lampPhase,s.spacing)==0)
                for(int side:new int[]{-1,1}){
                    int u=center+side*Math.min(width,rad+(s.variant==5?4:s.grass==1?1:2));
                    StreetLights.place(p,e.x(u,j),e.z(u,j),Plan.rx(-side,0,e.r()),Plan.rz(-side,0,e.r()),s.lamp,Buildings.palette(s)[14]);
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
