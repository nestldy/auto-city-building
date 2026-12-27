package ru.gorod;

import net.minecraft.util.math.BlockPos;
import ru.gorod.StreetEnds.End;

/** An incoming straight may end inside the arc of a pre-existing L. Recover
 * the intersection from the two straight tangents beyond the user's cursor. */
record BendJoin(End end,int shift,int center,int side,int radius,int walk,Settings road){
    private record Section(int axis,int r){}
    private static Section section(StreetJoin q,End row,int seed){
        if(!q.road(row,seed,0))return null;
        int left=q.edge(row,seed,-1),right=q.edge(row,seed,1);
        int r=(right-left)/2,axis=left+r;
        if(left+2*r!=right||r<4||!StreetJoin.validRadius(r))return null;
        for(int j=0;j<=2;j++)for(int k:new int[]{-1,1}){
            int edge=axis+k*r;
            if(!RoadCut.paint(q.get(row,edge,j))||q.road(row,edge+k,j)
                ||!RoadCut.asphalt(q.get(row,edge-k,j)))return null;
        }
        return new Section(axis,r);
    }

    static BendJoin find(StreetJoin q,Settings s,End e){
        if(s.mode!=1||s.bend!=0||s.special()||s.edits.length!=0)return null;
        // Don't infer a turn from an isolated stripe, a rounded cap or an existing T.
        for(int j=1;j<=30;j++){
            End row=new End(e.x(0,j),e.z(0,j),e.r());
            var main=section(q,row,q.road(row,0,0)?0:1);
            if(main==null)continue;
            int shift=main.axis,r=main.r;
            if(Math.abs(shift)>StreetJoin.tolerance(s)||StreetJoin.radius(s)>r)return null;
            for(int side:new int[]{-1,1})for(int d=r+3;d<=r+18;d++){
                // Positive transverse direction of this row must point along the new road.
                int off=shift+side*d;
                End cross=new End(e.x(off,0),e.z(off,0),(e.r()+1)&3);
                var other=section(q,cross,q.road(cross,0,0)?0:q.road(cross,-r,0)?-r:r);
                if(other==null||other.r!=r)continue;
                int c=other.axis;
                if(Math.abs(c)>r+6||j-c<r-2||j-c>r+18||s.length-1+c<r+14)continue;
                if(q.road(e,shift,c-r)||q.road(e,shift-side*r,c))continue;
                if(!q.road(e,shift+side*(r/2),c+r/2)||!q.road(e,shift+side*r,c)||!q.road(e,shift,c+r))continue;
                int w=0;
                for(int k=1;k<=s.walk;k++){
                    if(!RoadCut.walk(q.get(row,shift-side*(r+k),0)))break;
                    w++;
                }
                var old=s.copy();
                old.lanes=r/2;old.walk=w;old.grass=0;old.variant=0;old.divider=0;old.marking=0;
                if(r%2!=0)old.divider=q.get(row,shift,0).equals("moss_block")?2:1;
                if(q.get(row,shift+(r%2!=0?1:old.lanes%2*2),0).equals("yellow_concrete"))old.marking=1;
                old.materials[13]=q.get(row,shift+r-1,0);
                old.materials[15]=q.get(row,shift+r,0);
                return new BendJoin(e,shift,c,side,r,w,old);
            }
            return null;
        }
        return null;
    }

    // When the old street was built over a bend, the road under its cap is
    // hidden. Read the original surface from the journal, without rolling the
    // world back. Only the local, still exposed street can be repaired.
    static RoadLinks.Patch repair(CityLog log,BlockPos aim){
        int x0=aim.getX(),z0=aim.getZ();
        for(var item:log.list(0)){
            if(!item.road()||item.imported()||BlockPos.unpackLongY(item.site())!=aim.getY()
                ||!item.overlaps(x0-3,z0-3,x0+3,z0+3))continue;
            var b=log.load(item);
            var s=b.street.copy();
            if(s.mode!=1||s.bend!=0||s.special()||s.edits.length!=0)continue;
            for(var e:StreetEnds.ends(s)){
                var tip=AutoWalk.at(b.site,b.turn,e.x(),e.z());
                if(!aim.isWithinDistance(tip,Math.max(10,StreetJoin.radius(s)+4)))continue;
                var prior=new java.util.HashMap<Long,String>();
                for(int i=0;i<b.steps;i++)if(BlockPos.unpackLongY(b.pos[i])==b.y0)
                    prior.put(b.pos[i],RoadLinks.name(b.before[i]));
                var joint=find(new StreetJoin(log.world,b.site,b.turn,prior),s,e);
                if(joint==null)continue;
                var local=new Plan();
                joint.apply(local,s);
                var later=log.later(b);
                var patch=new Plan();
                boolean[] blocked={false};
                local.forEach((x,y,z,tile)->{
                    if(y!=0)return;
                    var pos=AutoWalk.at(b.site,b.turn,x,z);
                    if(!log.world.isChunkLoaded(pos)||later.contains(pos.withY(0).asLong()))return;
                    String actual=RoadLinks.name(log.world.getBlockState(pos));
                    if(!RoadCut.surface(actual)&&!actual.equals("grass_block")&&!actual.equals("dirt"))return;
                    if(RoadCut.road(tile)&&!RoadCut.road(actual))blocked[0]=true;
                    patch.set(pos.getX()-x0,0,pos.getZ()-z0,tile);
                });
                if(!blocked[0])throw new IllegalArgumentException("Проезд на повороте уже открыт.");
                s.speed=3;s.paveGap=0;s.machines=false;
                return new RoadLinks.Patch(s,null,0,patch);
            }
        }
        return null;
    }

    void apply(Plan p,Settings s){
        int near=StreetJoin.radius(s),r=radius,reach=r+5;
        int taper=Math.max(6,Math.min(10,r-near+Math.abs(shift)+1));
        // Erase just the new tip and its furniture. Keep the street by the houses on its original axis.
        for(int j=center-r-taper;j<=0;j++)for(int x=-near-s.walk;x<=near+s.walk;x++){
            int u=end.x(x,j),v=end.z(x,j);
            for(int y=0;y<=11;y++)if(!p.get(u,y,v).equals("air"))p.set(u,y,v,"air");
        }
        var joint=new Plan();
        Streets.cross(joint,road,road,0,1);
        var painter=new Streets(p,road);
        var m=Buildings.palette(road);
        for(int j=-r-taper;j<=reach;j++){
            int delta=-r-j;
            if(delta>0){
                // Interpolate the two boundaries independently so neither can
                // step backwards when the carriageway widens off-centre.
                float t=(float)(taper-delta)/taper;
                int left=-near+Math.round(t*(shift-r+near));
                int right=near+Math.round(t*(shift+r-near));
                for(int u=left-s.walk;u<=right+s.walk;u++){
                    int v=center+j,edge=Math.max(left-u,u-right);
                    boolean stripe=edge==0&&delta>1&&s.marking!=2;
                    if(s.crosswalk&&delta>=2&&delta<=4){
                        int lo=-near+Math.round((float)(taper-4)*(shift-r+near)/taper);
                        int hi=near+Math.round((float)(taper-4)*(shift+r-near)/taper);
                        stripe=u>lo&&u<hi&&(u-lo)%2==1;
                    }
                    if(s.crosswalk&&delta==5&&u>(left+right)/2&&edge<=0)stripe=true;
                    String tile=edge>0?m[edge==1?14:12]:m[stripe?15:13];
                    p.set(end.x(u,v),0,end.z(u,v),tile);
                }
                continue;
            }
            for(int k=-r-walk;k<=reach;k++){
                int u=shift+side*k,v=center+j;
                String tile=joint.get(j,0,-k);
                if(k< -r)tile=painter.material(k,j,false);
                if(tile.equals("air"))continue;
                p.set(end.x(u,v),0,end.z(u,v),tile);
            }
        }
        p.note("Перекрёсток на повороте");
    }
}
