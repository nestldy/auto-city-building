package ru.gorod;

import ru.gorod.StreetEnds.End;

/** Fit an existing junction from straight sections outside the zebras. Each
 * approach keeps its own profile, including a median present on just one arm. */
final class StreetHub {
    record Arm(int centre,Settings street,int start) {
        int radius(){return StreetJoin.radius(street);}
    }
    private final StreetJoin scan;
    private final Arm[] arms;
    final int x,z;
    private final int rx,rz;
    private StreetHub(StreetJoin q,int x,int z,Arm[] a){
        scan=q;this.x=x;this.z=z;arms=a;
        int halfX=Math.max(radius(a[0]),radius(a[2]));
        int halfZ=Math.max(radius(a[1]),radius(a[3]));
        rx=halfX==0?halfZ:halfX;
        rz=halfZ==0?halfX:halfZ;
    }
    private static int radius(Arm arm){return arm==null?0:arm.radius();}
    private static int across(int dir,int x,int z){return (dir&1)==0?x:z;}
    private static int along(int dir,int x,int z){return (dir&1)==0?z:-x;}
    private static StreetJoin.Axis row(StreetJoin q,int dir,int cross,int at){
        var a=q.section(cross,at,dir&1);
        return a!=null?a:q.section(cross+1,at,dir&1);
    }
    private static Arm look(StreetJoin q,int x,int z,int dir,int first,int last,int range){
        int mid=across(dir,x,z),base=along(dir,x,z),step=dir<2?1:-1;
        for(int d=first;d<=last;d++){
            int t=base+step*d;
            for(int offset=0;offset<=range;offset=offset>0?-offset:4-offset){
                var a=row(q,dir,mid+offset,t);
                if(a==null||Math.abs(a.centre()-mid)>range)continue;
                int r=StreetJoin.radius(a.street());
                // Inside a closed arm a pair of white lines can look exactly
                // like a road. Require a real median and continuing lanes.
                var face=new End(Plan.rx(a.centre(),t,dir&1),Plan.rz(a.centre(),t,dir&1),dir);
                if((r&1)!=0&&!RoadCut.divider(q.get(face,0,0)))break;
                boolean clear=true;
                for(int j=3;j<=7;j++){
                    if(!q.road(face,1,j)&&!q.road(face,-1,j)){clear=false;break;}
                }
                if(!clear)break;
                var b=row(q,dir,a.centre(),t+step);
                if(b==null||a.centre()!=b.centre()||r!=StreetJoin.radius(b.street()))break;
                var c=row(q,dir,a.centre(),t+2*step);
                if(c!=null&&a.centre()==c.centre()&&r==StreetJoin.radius(c.street()))
                    return new Arm(a.centre(),a.street(),d);
                break;
            }
        }
        return null;
    }
    // A divided six-lane avenue is one block wider on each side than an
    // undivided six-lane street. Their centre lines can still coincide.
    private static boolean pair(Arm a,Arm b){
        return a!=null&&b!=null&&a.centre==b.centre&&Math.abs(a.radius()-b.radius())<=1;
    }
    private static int locate(StreetJoin q,int x,int z,int dir,int ignore,int range){
        if(dir==ignore)dir+=2;
        var a=look(q,x,z,dir,7,34,range);
        if(a==null&&ignore<0)a=look(q,x,z,dir^2,7,34,range);
        return a==null?Integer.MIN_VALUE:a.centre;
    }
    static StreetHub find(StreetJoin q,int guessX,int guessZ,int range,End incoming,Settings source){
        int ignore=incoming==null?-1:incoming.r()^2;
        boolean stamp=incoming==null&&source!=null;
        int x=locate(q,guessX,guessZ,0,ignore,range);
        if(x==Integer.MIN_VALUE&&incoming!=null&&(ignore&1)==0)x=incoming.x();
        if(x==Integer.MIN_VALUE&&!stamp)return null;
        if(x==Integer.MIN_VALUE)x=guessX;
        int z=locate(q,x,guessZ,1,ignore,range);
        if(z==Integer.MIN_VALUE&&incoming!=null&&(ignore&1)!=0)z=incoming.z();
        if(z==Integer.MIN_VALUE&&!stamp)return null;
        if(z==Integer.MIN_VALUE)z=guessZ;
        var a=new Arm[4];
        for(int i=0;i<4;i++){
            int mid=across(i,x,z);
            if(i==ignore){
                int shift=mid-across(i,incoming.x(),incoming.z());
                int distance=(along(i,incoming.x(),incoming.z())-along(i,x,z))*(i<2?1:-1);
                if(Math.abs(shift)>StreetJoin.tolerance(source)||distance< -StreetJoin.radius(source)||distance>StreetJoin.radius(source)+14)return null;
                a[i]=new Arm(mid,source,distance+1);
            }else{
                a[i]=look(q,x,z,i,7,32,1);
                if(a[i]==null){
                    if(!stamp&&(incoming==null||i!=incoming.r()))return null;
                }else if(a[i].centre!=mid)return null;
            }
        }
        boolean vertical=pair(a[0],a[2]),horizontal=pair(a[1],a[3]);
        if(!vertical&&!horizontal)return null;
        if(incoming!=null&&((ignore&1)==0?!horizontal:!vertical))return null;
        if(!vertical&&a[0]!=null&&a[2]!=null||!horizontal&&a[1]!=null&&a[3]!=null)return null;
        var node=new StreetHub(q,x,z,a);
        // Reject unrelated parallel roads, a courtyard, or a gap across water.
        var centre=new End(x,z,0);
        if(!RoadCut.surface(q.get(centre,0,0)))return null;
        if(stamp&&!q.road(centre,1,0)&&!q.road(centre,0,1))return null;
        for(int i=0;i<4;i++){
            if(a[i]==null)continue;
            var e=new End(x,z,i);
            int edge=node.edge(i);
            if(i!=ignore&&a[i].start<=edge){
                if(!stamp&&incoming==null)return null;
                var beyond=look(q,x,z,i,edge+1,32,1);
                if(!pair(a[i],beyond))return null;
                a[i]=beyond;
            }
            for(int j=1;j<=Math.max(edge+1,a[i].start-1);j++)for(int u=-1;u<=1;u++){
                String b=q.get(e,u,j);
                if(!RoadCut.surface(b)&&!(i==ignore&&(b.equals("grass_block")||b.equals("dirt"))))return null;
            }
        }
        return node;
    }
    static StreetHub stamp(StreetJoin q,Settings s){
        if(s.mode!=1||s.bend!=3||s.special()||s.edits.length!=0)return null;
        int mid=Streets.length(s)/2,range=Math.max(7,StreetJoin.radius(s));
        var hub=find(q,0,mid,range,null,s);
        if(hub!=null&&hub.openCount()==4||!RoadCut.surface(q.get(new End(0,0,0),0,0)))return hub;
        // A click directly in a crossing can also specify its centre.
        var direct=find(q,0,0,range,null,null);
        return direct!=null?direct:hub;
    }
    static StreetHub incoming(StreetJoin q,Settings s,End e){
        if(s.mode!=1||s.special()||s.edits.length>0||s.bend!=0&&s.bend!=4||s.closed())return null;
        int r=StreetJoin.radius(s);
        int d=r+2;
        var hub=find(q,e.x(0,d),e.z(0,d),Math.max(8,r),e,s);
        if(hub==null)return null;
        int edge=hub.edge(e.r());
        int distance=hub.arms[e.r()^2].start-1;
        // A short overlap is normal when the cursor is already on the
        // main carriageway. Never close a live opposite arm for a T.
        if(distance< -edge+1||distance>edge+s.walk+7)return null;
        if(hub.arms[e.r()]==null){
            var ahead=new End(hub.x,hub.z,e.r());
            for(int j=edge+1;j<=edge+7;j++)if(q.road(ahead,1,j)&&q.road(ahead,-1,j))return null;
        }
        return hub;
    }
    int openCount(){int n=0;for(var a:arms)if(a!=null)n++;return n;}
    Settings profile(){for(var arm:arms)if(arm!=null)return arm.street;throw new IllegalStateException();}
    private int edge(int dir){return (dir&1)==0?rz:rx;}

    private void put(Plan p,End e,int u,int v,String id){
        int X=e.x(u,v),Z=e.z(u,v);
        if(Math.abs(X)>510||Math.abs(Z)>510)return;
        String old=scan.get(e,u,v);
        if(p.get(X,0,Z).equals("air")&&!RoadCut.surface(old)&&!old.equals("grass_block")&&!old.equals("dirt"))return;
        p.set(X,0,Z,id);
        for(int y=1;y<=11;y++)if(!p.get(X,y,Z).equals("air"))p.set(X,y,Z,"air");
    }
    void draw(Plan p,boolean zebra,End incoming){
        int ignore=incoming==null?-1:incoming.r()^2;
        var middle=new End(x,z,0);
        var base=Buildings.palette(profile());
        String asphalt=base[13];
        for(int u=-rx;u<=rx;u++)for(int v=-rz;v<=rz;v++)
            put(p,middle,u,v,asphalt);
        for(int i=0;i<4;i++){
            var e=new End(x,z,i);
            var arm=arms[i];
            if(arm==null){
                // Keep the kerb on a closed side. Do not pave the vacant plot.
                for(int u=-edge(i^1);u<=edge(i^1);u++)put(p,e,u,edge(i),base[15]);
                continue;
            }
            var s=arm.street;
            var m=Buildings.palette(s);
            var paint=new Streets(p,s);
            int r=arm.radius(),edge=edge(i);
            int reach=Math.max(edge+5,arm.start-1);
            int offset=0,station=0;
            if(i==ignore){
                offset=Plan.rx(incoming.x()-x,incoming.z()-z,-i);
                station=StreetEnds.atEnd(s,incoming,p);
                if(offset!=0)reach=Math.max(edge+6,arm.start-1+StreetEnds.depth(s,incoming));
            }
            int phase=arm.start;
            // Keep the first intact dash outside the stop line in its old phase.
            if(i!=ignore&&r>=4){
                for(int j=arm.start;j<arm.start+7;j++){
                    if(RoadCut.paint(scan.get(e,r-4,j))&&!RoadCut.paint(scan.get(e,r-4,j-1))){phase=j;break;}
                }
            }
            for(int v=edge+1;v<=reach;v++){
                int delta=v-edge;
                int along=i==ignore?station+(arm.start-1-v)*NetworkFit.sign(incoming):v-phase;
                int shift=offset==0?0:Math.round((float)offset*Math.max(0,delta-5)/(reach-edge-5));
                int span=r+1+Math.abs(offset);
                for(int lateral=-span;lateral<=span;lateral++){
                    int u=lateral-shift,d=Math.abs(u);
                    String tile=paint.material(u,along,false);
                    if(d>r){
                        String proposed=p.get(e.x(lateral,v),0,e.z(lateral,v));
                        if(d>r+1&&!RoadCut.road(proposed))continue;
                        if(s.walk==0||!RoadCut.surface(scan.get(e,lateral,v))&&proposed.equals("air"))continue;
                    }else if(delta<=1)tile=m[13];
                    else if(zebra&&delta<=4)tile=d<r&&d%2==1?m[15]:m[13];
                    else if(zebra&&delta==5)tile=u>0||d==r?m[15]:m[13];
                    put(p,e,lateral,v,tile);
                }
            }
        }
        p.note("Перекрёсток");
    }
}
