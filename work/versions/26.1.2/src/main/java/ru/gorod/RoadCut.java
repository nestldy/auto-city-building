package ru.gorod;

import java.util.*;

/** Recognise the actual, possibly joined, street surface instead of assuming
 * the shape is still that of the last road tool used in this world. */
final class RoadCut {
    interface Read { String get(int x,int z); }
    interface Foot { boolean has(int x,int z); }
    record Cell(int x,int z){}
    record Change(String tile,boolean clear){}
    private record Axis(int r,int center,int radius){
        int x(int u,int v){return Plan.rx(center+u,v,r);}
        int z(int u,int v){return Plan.rz(center+u,v,r);}
    }
    private record End(int station,boolean hub,int span){}
    private final Read read;
    private final Foot footprint;
    private final Map<Cell,Change> out=new LinkedHashMap<>();
    private final Set<Cell> visited=new HashSet<>();
    private final Map<Axis,TreeSet<Integer>> touched=new LinkedHashMap<>();
    private RoadCut(Read read,Foot footprint){this.read=read;this.footprint=footprint;}
    static boolean asphalt(String b){return b.equals("gray_concrete")||b.equals("deepslate_tiles");}
    static boolean paint(String b){return b.equals("polished_diorite")||b.equals("white_concrete")||b.equals("yellow_concrete");}
    static boolean road(String b){return asphalt(b)||paint(b);}
    static boolean divider(String b){return b.equals("polished_andesite")||b.equals("moss_block");}
    static boolean walk(String b){return divider(b)||b.equals("smooth_stone")||b.equals("stone_bricks")||b.equals("bricks")||b.equals("polished_granite")||b.equals("red_terracotta");}
    static boolean surface(String b){return walk(b)||road(b);}
    private String at(Axis a,int u,int v){return read.get(a.x(u,v),a.z(u,v));}
    private boolean lane(Axis a,int u,int v){
        String b=at(a,u,v);
        return road(b)||divider(b)&&road(at(a,u-1,v))&&road(at(a,u+1,v));
    }
    private void seed(int x,int z,int r){
        int k=Plan.rx(x,z,-r),v=Plan.rz(x,z,-r);
        if(!visited.add(new Cell(k,v)))return;
        Axis probe=new Axis(r,k,0);
        int l=0,h=0;
        while(l> -27&&lane(probe,l-1,v))l--;
        while(h<27&&lane(probe,h+1,v))h++;
        for(int i=l;i<=h;i++)visited.add(new Cell(k+i,v));
        int span=h-l+1,rad=span/2;
        if(span<5||span>27||(span&1)==0||rad%2==1&&(rad-1)%4!=0)return;
        var a=new Axis(r,k+(h+l)/2,rad);
        touched.computeIfAbsent(a,key->new TreeSet<>()).add(v);
    }
    private boolean row(Axis a,int v){
        return lane(a,0,v)&&road(at(a,1-a.radius,v))&&road(at(a,a.radius-1,v))
                &&road(at(a,-a.radius,v))&&road(at(a,a.radius,v));
    }
    private End end(Axis a,int v,int dir){
        for(int distance=0;distance<322;distance++){
            int next=v+dir;
            if(!row(a,next))return new End(v,false,0);
            if(road(at(a,-a.radius-3,next))||road(at(a,a.radius+3,next))){
                for(int sign:new int[]{1,-1}){
                    int side=sign*(a.radius+4);
                    if(!road(at(a,side,next)))continue;
                    int width=1;
                    while(width<=27&&road(at(a,side,next+dir*width)))width++;
                    if(width>1&&width<=13&&divider(at(a,side,next+dir*width))&&road(at(a,side,next+dir*(width+1)))){
                        width++;while(width<=27&&road(at(a,side,next+dir*width)))width++;
                    }
                    if(width>=5&&width<=27&&(width&1)==1)return new End(v,true,width);
                }
                return new End(v,false,0);
            }
            v=next;
        }
        return new End(v,false,0);
    }
    private void set(Axis a,int u,int v,String id,boolean clear){
        if(!surface(at(a,u,v)))return;
        Cell cell=new Cell(a.x(u,v),a.z(u,v));
        var old=out.get(cell);
        out.put(cell,new Change(id,clear||old!=null&&old.clear));
    }
    private boolean covered(Axis a,int v){
        for(int i=-a.radius;i<=a.radius;i++)if(footprint.has(a.x(i,v),a.z(i,v)))return true;
        return false;
    }
    private void close(Axis a,End e,int dir){
        int edge=e.station+dir;
        boolean opposite=row(a,edge+dir*(e.span+2));
        for(int u=-a.radius-2;u<=a.radius+2;u++){
            set(a,u,edge,"white_concrete",false);
            set(a,u,edge-dir,"polished_andesite",true);
            if(!opposite){
                // T to straight. Continue both edge lines, median and lane dashes.
                int side=u<0?-1:1;
                for(int j=1;j<e.span-1;j++){
                    int v=edge+j*dir;
                    String sample=at(a,side*(a.radius+6),v);
                    int d=Math.min(j,e.span-1-j);
                    boolean median=e.span%4==3;
                    String b="gray_concrete";
                    if(j==e.span/2&&median)b=divider(sample)?sample:"moss_block";
                    else if(sample.equals("yellow_concrete")||median&&Math.abs(j-e.span/2)==1)b=sample.equals("yellow_concrete")?sample:"white_concrete";
                    else if(d%4==0&&Math.floorMod(u+a.center,6)<3)b="white_concrete";
                    set(a,u,v,b,false);
                }
            }
        }
        if(!opposite)for(int side:new int[]{-1,1})for(int k=3;k<=5;k++){
            int u=side*(a.radius+k);
            for(int j=0;j<e.span;j++){String sample=at(a,side*(6+a.radius),edge+dir*j);if(surface(sample))set(a,u,edge+dir*j,sample,false);}
        }
    }
    private void segment(Axis a,int v){
        var lo=end(a,v,-1);var hi=end(a,v,1);
        int start=lo.station,stop=hi.station;
        var hits=touched.get(a);hits.subSet(start,true,stop,true).clear();
        if(stop-start<1)return;
        int marked=0,grey=0,left=Integer.MAX_VALUE,right=Integer.MIN_VALUE;
        for(int k=start;k<=stop;k++){
            if(covered(a,k)){left=Math.min(left,k);right=Math.max(right,k);}
            for(int u=-a.radius;u<=a.radius;u++){
                String b=at(a,u,k);if(paint(b))marked++;else if(asphalt(b))grey++;
            }
        }
        if(marked<3||grey<3||left>right)return;
        boolean capLow=!lo.hub&&left-start>12,capHigh=!hi.hub&&stop-right>12;
        if(capLow)start=left-3;
        if(capHigh)stop=right+3;
        for(int k=start;k<=stop;k++){
            for(int u=-a.radius;u<=a.radius;u++){
                String b=(capLow&&k==start||capHigh&&k==stop)?"white_concrete":
                        (capLow&&k==start+1||capHigh&&k==stop-1)?"polished_andesite":"smooth_stone";
                set(a,u,k,b,true);
            }
            for(int side:new int[]{1,-1})for(int j=1;j<=6;j++){
                int u=side*(a.radius+j);if(!walk(at(a,u,k))&&!(j<=2&&road(at(a,u,k))))break;
                set(a,u,k,"smooth_stone",true);
            }
        }
        if(lo.hub)close(a,lo,-1);
        if(hi.hub)close(a,hi,1);
    }
    /** Rebuild streets inside the same plan when a lot moves across a road. */
    static void inPlan(Plan p,int l,int t,int r,int b){
        var cuts=find((x,z)->p.get(x,0,z),(x,z)->x>=l&&x<=r&&z>=t&&z<=b,l,t,r,b);
        for(var e:cuts.entrySet()){
            int x=e.getKey().x,z=e.getKey().z;
            p.set(x,0,z,e.getValue().tile);
            if(e.getValue().clear)for(int y=1;y<=11;y++){
                String name=p.get(x,y,z);
                if(furniture(name.split("\\[",2)[0]))p.set(x,y,z,"air");
            }
        }
        StreetLights.prune(p);
    }
    static boolean furniture(String n){
        return n.endsWith("_leaves")||n.endsWith("_log")||switch(n){
            case "andesite_wall","polished_blackstone_wall","polished_andesite","polished_blackstone","iron_trapdoor","iron_bars",
                "sea_lantern","ochre_froglight","smooth_stone_slab","polished_blackstone_slab","light_gray_concrete",
                "black_concrete","lime_concrete","yellow_concrete","red_concrete"->true;
            default->false;
        };
    }
    static Map<Cell,Change> find(Read read,Foot foot,int x0,int z0,int x1,int z1){
        RoadCut c=new RoadCut(read,foot);
        for(int r=0;r<2;r++){
            c.visited.clear();
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
                if(foot.has(x,z)&&road(read.get(x,z)))c.seed(x,z,r);
        }
        for(var e:c.touched.entrySet()){
            var set=e.getValue();
            while(!set.isEmpty())c.segment(e.getKey(),set.first());
        }
        return c.out;
    }
}