package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import static ru.gorod.Transport.Point;

/** Three-block gauge with two raised runners on five-block sleepers. */
final class Railway {
    static final String STEEL="polished_andesite_slab";
    static boolean steel(int offset){return Math.abs(Math.floorMod(offset+3,6)-3)==1;}
    static String bed(int offset,int t,String ballast){
        int from=Math.abs(Math.floorMod(offset+3,6)-3);
        if(from==3||t%2!=0)return ballast;
        return from==1?"polished_deepslate":"dark_oak_planks";
    }
    final Plan p;final Settings s;
    final int edge,half,id,mid;
    final boolean station,crossing,tram;
    final Streets street;
    final String pavement,ballast,kerb,stripe;
    Railway(Plan p,Settings s){
        this.p=p;this.s=s;edge=(s.tracks-1)*3;half=Transport.width(s)/2;mid=s.length/2;id=s.variant;
        station=s.network==2;crossing=station&&id==3;tram=!station&&id==3;
        var road=s.copy();road.network=0;road.variant=s.bridgeStyle;
        street=crossing?new Streets(p,road):null;
        String[] m=Buildings.palette(s);p.palette(m);pavement=m[12];kerb=m[14];stripe=m[15];
        ballast=s.materials[13].isEmpty()?tram?"smooth_stone":id==2?"cobbled_deepslate":"gravel":m[13];
    }
    void cell(int x,int z,int d,int t){
        int u=Math.abs(d),v=Math.abs(t-mid);
        if(crossing&&v<=s.crossingHalf()){
            String tile=street.material(t-mid,x,false);
            if(u==edge+2&&v<s.crossingRadius()&&!tile.equals(stripe))tile="polished_basalt";
            if(u<=edge+1&&v<=1&&s.divider!=0&&s.lanes%2==0)tile=Buildings.palette(s)[13];
            p.set(x,0,z,tile);
        }else if(u>edge+2){
            p.set(x,0,z,station||tram?pavement:u==half?kerb:"grass_block");
        }else{
            int from=Math.abs(Math.floorMod(d+edge+3,6)-3);
            p.set(x,0,z,tram?(from==2?kerb:ballast):bed(d+edge,t,ballast));
        }
    }
    private static Point step(Point a,Point b){
        return Math.abs(a.x()-b.x())>Math.abs(a.z()-b.z())?new Point(a.x()+Integer.signum(b.x()-a.x()),a.z()):
            new Point(a.x(),a.z()+Integer.signum(b.z()-a.z()));
    }
    private static ArrayList<Point> line(List<Transport.Frame> samples,int offset){
        var result=new ArrayList<Point>();var index=new HashMap<Point,Integer>();
        for(var f:samples){
            var goal=f.at(offset);
            if(result.isEmpty()){result.add(goal);index.put(goal,0);continue;}
            while(!result.getLast().equals(goal)){
                var q=step(result.getLast(),goal);
                Integer i=index.get(q);
                if(i!=null){
                    while(result.size()>i+1)index.remove(result.removeLast());
                }else{index.put(q,result.size());result.add(q);}
            }
        }
        return result;
    }
    void finish(List<Transport.Frame> samples){
        if(samples.isEmpty())return;
        for(int track=-edge;track<=edge;track+=6){
            for(int side:new int[]{-1,1})for(var b:line(samples,track+side)){
                int x=b.x(),z=b.z();
                boolean flush=tram||crossing&&Math.abs(z-mid)<=s.crossingHalf();
                if(p.get(x,0,z).equals("air"))p.set(x,0,z,"stone_bricks");
                p.set(x,flush?0:1,z,flush?crossing?"netherite_block":"iron_block":STEEL);
            }
            if(!station&&s.canopy){
                var nodes=line(samples,track);
                String[] dir={"south","west","north","east"};
                for(int i=0;i<nodes.size();i++){
                    var a=nodes.get(Math.max(0,i-1));var b=nodes.get(i);var c=nodes.get(Math.min(nodes.size()-1,i+1));
                    var links=new java.util.StringJoiner(",","iron_bars[","]");
                    for(int k=0;k<4;k++){
                        int x=b.x()+Plan.rx(0,1,k),z=b.z()+Plan.rz(0,1,k);
                        if(a.x()==x&&a.z()==z||c.x()==x&&c.z()==z)links.add(dir[k]+"=true");
                    }
                    if(nodes.size()>1)p.set(b.x(),6,b.z(),links.toString());
                }
            }
        }
        p.note("Рельсовые пути",s.tracks);
        if(crossing){crossing();return;}
        if(station){platforms();return;}
        if(s.bufferStops&&!tram)for(var f:List.of(samples.getFirst(),samples.getLast())){
            for(int track=-edge;track<=edge;track+=6){
                Point a=f.at(track);
                int dx=Math.abs(f.nx())>=Math.abs(f.nz())?(int)Math.signum(f.nx()):0,dz=dx==0?(int)Math.signum(f.nz()):0;
                buffer(p,a.x(),a.z(),dx,dz,true);
            }
        }
        double next=4;int n=0;
        for(var f:samples){
            if(f.distance()<next||f.distance()>samples.getLast().distance()-3)continue;
            next+=s.spacing;
            for(int side:new int[]{-1,1}){
                var a=f.at(side*(edge+2));
                int x=a.x(),z=a.z();
                if(p.get(x,0,z).equals("air")||!p.get(x,1,z).equals("air"))continue;
                if(s.canopy){
                    p.fill(x,1,z,x,7,z,"andesite_wall");
                    var b=f.at(side*edge);
                    var t=a;
                    while(true){
                        p.set(t.x(),7,t.z(),"polished_andesite");
                        if(t.equals(b))break;
                        t=step(t,b);
                    }
                    p.set(x,8,z,s.fixtures?"sea_lantern":"smooth_stone_slab");
                    p.note("Контактная сеть");
                }else if(s.fixtures&&side>0)Garden.light(p,x,z,1);
                if(s.signs&&(n+side+1)%3==0){
                    var h=f.at(side*(edge+2));
                    int dx=(int)Math.round(f.nz()*2),dz=-(int)Math.round(f.nx()*2);
                    signal(h.x()+dx,h.z()+dz,side==1);
                }
                if(s.trees&&s.walk>=3){
                    var g=f.at(side*(half-1));var tree=new Plan();Streets.streetTree(tree,"birch",4);
                    StreetLights.tree(p,g.x(),g.z(),tree);
                }
            }
            n++;
        }
    }
    static void buffer(Plan p,int x,int z,int dx,int dz,boolean add){
        p.set(x,1,z,add?"polished_blackstone":"air");
        for(int i=-1;i<=1;i++)p.set(x+i*dx,2,z,add?i==0?"white_concrete":"red_concrete":"air");
        p.set(x,3,z,add?"redstone_block":"air");
        if(add)p.note("Путевые упоры");
    }
    void signal(int x,int z,boolean go){
        if(!p.get(x,1,z).equals("air")||p.get(x,0,z).equals("air"))return;
        p.fill(x,1,z,x,3,z,"polished_blackstone_wall");
        p.set(x,4,z,go?"lime_concrete":"red_concrete");p.set(x,5,z,"polished_blackstone_slab");
        p.note("Семафоры");
    }
    void crossing(){
        for(int side:new int[]{-1,1}){
            int x=side*(edge+4),z=mid+side*(s.crossingRadius()+(s.bridgeStyle==5&&s.walk>=4?3:1));
            p.fill(x,1,z,x,2,z,"polished_blackstone");
            for(int j=0;j<=5;j++)p.set(x,3+j,z,j%2==0?"white_concrete":"red_concrete");
            p.fill(x,3,z-1,x,3,z+1,"black_concrete");
            for(int j:new int[]{-1,1}){
                p.set(x+side,3,z+j,"red_concrete");p.set(x,4,z+j,"polished_blackstone_slab");
                p.set(x,5+j,z+j,"white_concrete");p.set(x,5-j,z+j,"white_concrete");
            }
            int u=side*(edge+6);
            int skip=s.divider!=0&&s.lanes%2==0?2:1;
            p.fill(u,0,mid-side*skip,u,0,mid-side*(s.crossingRadius()-1),stripe);
            if(s.fixtures)Garden.light(p,side*(half-1),mid-side*(s.crossingHalf()+1),1);
        }
        p.note("Шлагбаумы",2);
    }
    void platforms(){
        int len=s.length;
        String roof=switch(id){case 0->"spruce_planks";case 2->"oxidized_copper";case 4->"red_terracotta";default->"dark_prismarine";};
        for(int dir:new int[]{-1,1}){
            int x=dir*(edge+2),back=dir*(half-1);
            for(int z=2;z<len-2;z++){
                p.fill(x,1,z,back,1,z,pavement);
                p.set(x+dir,1,z,z%4==0?kerb:pavement);
                p.set(x,1,z,"yellow_concrete");
                if(z%6==2&&s.fixtures)p.set(back,1,z,"sea_lantern");
                if(s.canopy&&z>=5&&z<len-5){
                    p.fill(x,6,z,back,6,z,roof);
                    if(z%5!=0)p.fill(x+dir,6,z,back-dir,6,z,"light_blue_stained_glass");
                    if(z%7==5){
                        p.fill(back,2,z,back,5,z,"polished_andesite");
                        p.fill(back,5,z,x,5,z,"smooth_stone_slab[type=top]");
                        if(s.fixtures)p.set(x,5,z,"sea_lantern");
                    }
                    if(id==0||id==4)p.fill(back,2,z,back,4,z,z%5==0?"stone_bricks":"light_blue_stained_glass");
                }
                if(s.benches&&z%12>=6&&z%12<=8&&Math.abs(z-mid)>4)
                    p.set(back-dir,2,z,"spruce_stairs[facing="+(dir>0?"east":"west")+"]");
            }
            if(s.signs){
                p.fill(back,2,3,back,4,3,"polished_blackstone_wall");
                p.fill(back,4,3,back-dir*2,4,3,"blue_concrete");
                p.set(back-dir,4,3,"white_concrete");
            }
            if(id==1||id==2){
                int stair=back-2*dir;
                for(int i=0;i<6;i++)for(int k=0;k<2;k++){
                    int z=mid-7+i,a=stair+dir*k;
                    p.fill(a,2,z,a,7,z,"air");
                    p.fill(a,2,z,a,2+i,z,kerb);
                    p.set(a,2+i,z,"stone_brick_stairs[facing=south]");
                }
            }
            if(id==2){
                for(int z=4;z<len-4;z++){
                    int wall=dir*half;
                    if(Math.abs(z-mid)>1)p.fill(wall,1,z,wall,5,z,z%4==0?"bricks":"light_blue_stained_glass");
                    p.set(wall,6,z,"quartz_block");
                    if(z%4==0)p.set(wall,7,z,"stone_brick_slab");
                }
            }
            p.note("Платформы");
        }
        if(id==1||id==2){
            p.fill(1-half,7,mid-1,half-1,7,mid+1,pavement);
            p.fill(1-half,11,mid-1,half-1,11,mid+1,roof);
            for(int x=1-half;x<half;x++){
                for(int z:new int[]{mid-1,mid+1}){
                    boolean stair=z==mid-1&&Math.abs(x)>=half-3&&Math.abs(x)<=half-2;
                    if(!stair)p.fill(x,8,z,x,10,z,x%4==0?kerb:"light_blue_stained_glass");
                }
                if(x%4==0&&s.fixtures)p.set(x,11,mid,"sea_lantern");
            }
            p.note("Надземный переход");
        }
        if((id==4||id==5)&&s.canopy){
            for(int x=-edge-2;x<=edge+2;x++){
                int y=7+(edge+2-Math.abs(x))/3;
                for(int z=5;z<len-5;z++){
                    p.set(x,y,z,z%5==0||id==4?roof:"light_blue_stained_glass");
                    if(z%5==0)p.set(x,6,z,kerb);
                }
            }
            p.note("Крытый зал");
        }
    }
}
