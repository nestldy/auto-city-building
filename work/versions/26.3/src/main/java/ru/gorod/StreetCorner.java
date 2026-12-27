package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import ru.gorod.StreetEnds.End;

/** Two adjacent arms with a common centre. Local u and v run AWAY from
 * the crossing of the axes, along the existing and new street respectively. */
record StreetCorner(int x,int z,int side,int inward) {
    private End origin(){return new End(x,z,0);}
    private static int extent(Settings s){return StreetJoin.radius(s)+Math.max(3,s.walk);}
    boolean owns(End tip){return inward==(tip.r()==2?1:-1);}
    boolean covers(int row,Settings s){return Math.abs(row-z)<=StreetJoin.radius(s);}

    // A cross-section taken at the tip itself is unreliable: a previous
    // placement can already have replaced it with a rounded cap or a kerb.
    private boolean reaches(StreetJoin scan,Settings s,boolean both){
        var at=origin();
        int h=Streets.width(s)/2,limit=extent(s);
        for(int i=-1;i<=1;i++){
            if((i!=0||(StreetJoin.radius(s)&1)==0)&&
               (!scan.road(at,side*(h+1),i)||both&&!scan.road(at,i,inward*(h+1))))return false;
            for(int d=limit+1;d<=limit+2;d++){
                // Preserve a continuing carriageway (a T or X) on either axis.
                if(scan.road(at,-side*d,i)||scan.road(at,i,-inward*d))return false;
            }
        }
        return true;
    }

    static List<StreetCorner> find(StreetJoin scan,Settings main){
        if(main.mode!=1||main.bend!=0||main.special()||main.edits.length!=0)return List.of();
        int h=Streets.width(main)/2,r=StreetJoin.radius(main),limit=extent(main);
        if(main.length<2*h+5)return List.of();
        var result=new ArrayList<StreetCorner>(2);
        for(int inward:new int[]{1,-1}){
            int tip=inward==1?0:main.length-1;
            StreetCorner best=null;
            for(int side:new int[]{-1,1}){
                // Read the two edge lines on several rows outside the overlap.
                // The old end may lie on the FAR side of the new centre line.
                for(int offset=-2;offset<=limit+1;offset+=4){
                    int seed=tip+inward*offset;
                    var a=scan.section(seed,-side*(h+3),1);
                    if(a==null&&(r&1)!=0)a=scan.section(seed+1,-side*(h+3),1);
                    if(a==null||StreetJoin.radius(a.street())!=r)continue;
                    int centre=a.centre(),tail=(centre-tip)*inward;
                    if(tail< -3||tail>limit||main.length-1-tail<h+5)continue;
                    var candidate=new StreetCorner(0,centre,side,inward);
                    if(!candidate.reaches(scan,main,false))continue;
                    int good=0;
                    for(int i=2;i<=6;i++){
                        var row=scan.section(centre+1,-side*(h+i),1);
                        if(row!=null&&row.centre()==centre&&StreetJoin.radius(row.street())==r)good++;
                    }
                    if(good<3)continue;
                    if(best==null||Math.abs(tail)<Math.abs(best.z-tip))best=candidate;
                    break;
                }
            }
            if(best!=null)result.add(best);
        }
        if(result.size()==2&&result.getLast().z-result.getFirst().z<2*(h+2))return List.of();
        return result;
    }

    static RoadLinks.Patch repair(StreetJoin scan,StreetJoin.Axis vertical,StreetJoin.Axis horizontal,
                                  int side,int inward){
        if(vertical==null||horizontal==null)return null;
        var s=vertical.street().copy();
        if(StreetJoin.radius(s)!=StreetJoin.radius(horizontal.street()))return null;
        s.walk=Math.min(s.walk,horizontal.street().walk);
        var c=new StreetCorner(vertical.centre(),horizontal.centre(),side,inward);
        if(!c.reaches(scan,s,true)||!RoadCut.surface(scan.get(c.origin(),0,0)))return null;
        Plan p=new Plan();
        c.draw(scan,p,s,true);
        return p.size()==0?null:new RoadLinks.Patch(s,null,0,p);
    }

    void draw(StreetJoin scan,Plan p,Settings s,boolean repair){
        int h=Streets.width(s)/2,r=StreetJoin.radius(s),curve=h+2,outer=extent(s);
        var at=origin();
        var painter=new Streets(p,s);
        var palette=Buildings.palette(s);
        // Include both previous caps, not just the pixels inside the annulus.
        // Old paint outside the new outer kerb becomes ordinary pavement.
        for(int v=-outer;v<=curve;v++)for(int u=-outer;u<=curve;u++){
            int X=x+side*u,Z=z+inward*v;
            int d=(int)Math.round(Math.hypot(curve-u,curve-v)-curve);
            boolean inside=Math.abs(d)<=h;
            String before=scan.get(at,side*u,inward*v);
            boolean planned=!p.get(X,0,Z).equals("air");
            if(!inside&&!planned){
                if(Math.abs(u)>r+1&&Math.abs(v)>r+1)continue;
                if(!RoadCut.road(before)&&!before.equals(palette[14])&&!before.equals("moss_block"))continue;
            }
            if(!planned&&!RoadCut.surface(before)&&!before.equals("grass_block")&&!before.equals("dirt"))continue;
            double angle=Math.atan2(curve-v,curve-u);
            // Count a diagonal only once along its dominant grid axis.
            // Quantise the transverse coordinate independently to keep
            // painted dashes one block thick through the diagonal.
            int station=z+inward*(curve-(int)Math.round((curve+d)*angle));
            String tile=inside?painter.material(d,station,false):palette[12];
            if(inside&&Math.abs(d)<r&&tile.equals(palette[15])&&
                painter.material(d,station+3,false).equals(palette[13])){
                int a=curve-Math.min(u,v),b=curve-Math.max(u,v);
                if(a!=Math.round(Math.sqrt(Math.max(0,(curve+d)*(curve+d)-b*b))))tile=palette[13];
            }
            if(repair&&tile.equals(before))continue;
            if(!repair)for(int y=1;y<=11;y++)if(!p.get(X,y,Z).equals("air"))p.set(X,y,Z,"air");
            p.set(X,0,Z,tile);
            if(s.divider==3&&d==0&&tile.equals("moss_block"))p.set(X,1,Z,"azalea_leaves[persistent=true]");
        }
        p.note("Угловое примыкание");
    }
}
