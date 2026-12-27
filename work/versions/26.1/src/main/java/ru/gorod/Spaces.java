package ru.gorod;

import java.util.Random;

/** Plazas use a rectangular site. Walks start at the middle of the near edge. */
class Spaces {
    static final String[] PAVERS={"smooth_stone","stone_bricks","bricks","polished_andesite","sandstone","spruce_planks","polished_deepslate"};
    static String[] palette(){return "smooth_quartz stone_bricks light_blue_stained_glass dark_prismarine polished_deepslate orange_concrete".split(" ");}
    final Plan p;final Settings s;
    final int w,d,m,n,id;final Random rng;
    final String tile,edge,white,accent,dark,glass,roof,paint,asphalt;
    static final String MOSS="moss_block",BUSH=Garden.BUSH,FLOWER=Garden.FLOWER;
    static final String POOL="light_blue_stained_glass";
    Spaces(Plan p,Settings s){
        this.p=p;this.s=s;w=s.width;d=s.depth;m=w/2;n=d/2;id=s.space;rng=new Random(s.seed);
        var a=Buildings.palette(s);p.palette(a);
        white=a[0];glass=a[2];roof=a[3];dark=a[4];accent=a[5];tile=a[12];edge=a[14];paint=a[15];asphalt=a[13];
    }
    static void create(Plan p,Settings s){
        Spaces a=new Spaces(p,s);
        if(s.ribbon()){
            if(s.curves){Streets.walkway(p,s,a);return;}
            for(int z=0;z<a.d;z++)for(int x=-a.m;x<=a.m;x++)a.surface(x,z,x,z);
            for(int z=0;z<a.d;z++)for(int x=-a.m;x<=a.m;x++)a.streetDetail(x,z,x,z,0);
        }else {a.lot();Finish.grounds(a);}
    }
    void at(int x,int y,int z,String block){p.set(x,y,z,block);}
    void box(int x,int y,int z,int x1,int y1,int z1,String block){p.fill(x,y,z,x1,y1,z1,block);}
    String paving(int x,int z){
        int pattern=s.pattern;
        if(pattern==0)pattern=(id==12||id==14)?3:id==1||id==2?2:1;
        boolean detail=switch(pattern){
            case 2->Math.abs(x)%5==3;
            case 3->Math.floorMod(x,6)==0||Math.floorMod(z,6)==0;
            case 4->Math.floorMod((x+180)/2+(z+180)/2,2)==0;
            default->false;
        };
        return detail?edge:tile;
    }
    int species(int x,int z){
        if(id==9&&s.tree==1)return 4;
        return s.tree==0?1+Math.floorMod(13*x+71*z+s.seed,4):s.tree;
    }
    void surface(int x,int z,int side,int t){
        int u=Math.abs(side),lip=m-u;
        String material=paving(side,t);
        if(s.edge&&lip==0&&m>0)material=edge;
        if(id==2&&u<=Math.min(m-2,s.pathWidth/2+1)&&Math.floorMod(t,18)>3)material=MOSS;
        if(id==3&&u<=Math.min(3,m-1))material=u==Math.min(3,m-1)||u==0&&t%6<3?paint:"red_terracotta";
        if(id==4&&side<=-m+Math.max(1,m/3))material="cyan_terracotta";
        if(id==5&&u>Math.min(m-2,s.pathWidth/2))material=MOSS;
        at(x,0,z,material);
        if(id==4&&side==-m+Math.max(1,m/3)+1)at(x,1,z,"iron_bars[north=true,south=true,east=true,west=true]");
        if(id==4&&side<=-m+Math.max(1,m/3))at(x,1,z,glass);
        if(id==2&&u==0&&material==MOSS&&t%9!=0&&s.beds)at(x,1,z,t%5==1?FLOWER:BUSH);
    }
    void streetDetail(int x,int z,int side,int t,int face){
        if(m<2||Math.abs(side)!=m-1||t<2||!s.curves&&t>d-3||id==4&&side<0)return;
        if(!p.get(x,1,z).equals("air"))return;
        if(s.curves){
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)if(!p.get(x+i,1,z+j).equals("air"))return;
        }
        int gap=Math.max(6,s.planting);
        if(s.detail>0&&m>=7&&id!=0&&id!=3&&id!=4&&!s.curves&&t>3&&t<d-4&&t%33==12&&clear(x+(side>0?-2:2),z,2)){
            if(side>0&&m>=9&&t+5<d){Garden.kiosk(p,x-2,z,accent,white,true);p.note("Киоск на аллее");return;}
            if(side<0&&s.benches){Garden.table(p,x+2,z,accent);p.note("Стол с зонтом");return;}
        }
        if(s.fixtures&&Math.floorMod(t-3,s.spacing)==0)Garden.light(p,x,z,s.lamp);
        else if(s.trees&&Math.floorMod(t-6,gap)==0&&(!s.fixtures||Math.abs(Math.IEEEremainder(t-3,s.spacing))>2))
            Garden.tree(p,x,z,species(x,z),4+Math.floorMod(s.seed+t,2));
        else if(s.benches&&m>=4&&t%18==10)Garden.bench(p,x,z,s.curves?face:side<0?3:1);
        else if(s.beds&&t%9==8&&m>=4)at(x,1,z,FLOWER);
    }
    void lot(){
        boolean park=id>=6&&id<=11;
        for(int x=0;x<w;x++)for(int z=0;z<d;z++){
            int u=x-m,v=z-n,dist=Math.min(m-Math.abs(u),n-Math.abs(v));
            boolean perimeter=dist==0;
            String material=paving(u,v);
            if(park){
                int dx=Math.abs(u),dz=Math.abs(v),r=s.pathWidth/2;
                double wave=Math.sin((z+(s.seed%21))*.21)*m*.38;
                boolean path=id==11?Math.abs(u-Math.round(wave))<=r:
                    dx<=r||dz<=r||id!=9&&dist>=2&&dist<=2+Math.min(2,r);
                if((id==6||id==8)&&(dx+dz<=Math.min(m,n)/2+1))path=true;
                if(id==8&&Math.abs(dx*n-dz*m)<=r*Math.max(m,n))path=true;
                if(!path)material=MOSS;
            }
            if(perimeter&&s.edge)material=edge;
            at(x,0,z,material);
        }
        var extra=new DistrictExtras(p,s);
        if(park||id==12||id==13)extra.gardens();
        switch(id){
            case 6,8,12,13->{
                int feature=s.amenity==0?(id==12?2:id==8?3:1):s.amenity;
                if(feature==1){fountain();p.note("Фонтан");}
                if(feature==2){monument();p.note("Монумент");}
                if(feature==3){flowerbed();p.note("Клумба");}
            }
            case 7,9->{pond();p.note("Пруд и мостик");if(id==9)p.note("Садовые ворота");}
            case 10->{gazebo();p.note("Беседка");}
            case 11->{}
            case 14,15,19,23,36,38->new Yard(p,s).activity(0,0,w-1,d-1,id);
            case 16,17,18->extra.sports();
            case 20->new Parking(p,s).build();
            case 21,39->new Transit(p,s).stopSite();
            case 22->new Transit(p,s).fuelSite();
            case 24,25,26,27,44->new Arena(p,s).build();
            case 28,29,30,31,32,33,34,35->new Sights(p,s).build();
            case 37->new Sights(p,s).amusement();
            case 40->new Sights(p,s).pools();
            case 41->new Sights(p,s).wind();
            case 42->new Yard(p,s).chess();
            case 43->new Yard(p,s).maze();
        }
        if(park||id==12||id==13)gardens();
        if(id==12||id==13||id>=16&&id<=18||id==21||id>=27&&id<=35||id==42)new SiteDecor(p,s).dress();
        if(s.fixtures&&!s.arena()&&id!=20){
            for(int x:new int[]{1,w-2})for(int z:new int[]{1,d-2})
                if(clear(x,z,1))Garden.light(p,x,z,s.lamp);
            if(d>22)for(int z=1+s.spacing;z<d-5;z+=s.spacing)for(int x:new int[]{1,w-2})
                if(clear(x,z,1)&&Math.abs(z-n)>2&&!p.get(x,0,z).equals(asphalt)&&id!=22)Garden.light(p,x,z,s.lamp);
        }
    }
    boolean clear(int x,int z,int r){
        for(int i=x-r;i<=x+r;i++)for(int j=z-r;j<=z+r;j++)
            for(int y=1;y<=6;y++)if(!p.get(i,y,j).equals("air"))return false;
        return true;
    }
    void gardens(){
        if(s.trees&&id!=13){
            int step=Math.max(5,(s.planting+1)*2/(s.density+2));
            if(id==11)step=Math.max(5,step-2);
            for(int z=3;z<d-2;z+=step)for(int x=3;x<w-2;x+=step){
                int a=Math.clamp(x+rng.nextInt(3)-1,2,w-3),b=Math.clamp(z+rng.nextInt(3)-1,2,d-3);
                if((id==7||id==9)&&Math.abs(a-m)<m*.62+1&&Math.abs(b-n)<n*.55+1)continue;
                if(id!=11&&(Math.abs(a-m)<=3||Math.abs(b-n)<=3||Math.abs(a-m)+Math.abs(b-n)<9))continue;
                if(id==12&&Math.min(Math.min(a,w-1-a),Math.min(b,d-1-b))>4)continue;
                if(clear(a,b,2)&&(id==12||p.get(a,0,b).equals(MOSS)))Garden.tree(p,a,b,species(a,b),4+rng.nextInt(3));
            }
            if(id!=11&&Math.min(m,n)>8)for(int a:new int[]{4,w-5})for(int b:new int[]{4,d-5})
                if(clear(a,b,2)&&rng.nextInt(8)>0)Garden.tree(p,a,b,species(a,b),5);
        }
        if(s.beds&&id!=13){
            for(int i=0;i<w*d*(s.density+1)/50;i++){
                int x=1+rng.nextInt(w-2),z=1+rng.nextInt(d-2);
                if(p.get(x,0,z).equals(MOSS)&&p.get(x,1,z).equals("air")&&(Math.abs(x-m)>3||Math.abs(z-n)>3))
                    at(x,1,z,rng.nextInt(3)>0?BUSH:FLOWER);
            }
        }
        if(s.benches&&d>=15&&id!=11)for(int x:new int[]{m-3,m+3})for(int z:new int[]{3,d-4})
            if(clear(x,z,1))Garden.bench(p,x,z,z<n?0:2);
    }
    void pond(){
        int a=Math.max(3,(int)(m*.57)),b=Math.max(3,n/2);
        for(int i=-a-1;i<=a+1;i++)for(int j=-b-1;j<=b+1;j++){
            double r=i*i/(double)(a*a)+j*j/(double)(b*b);
            if(r>1.3)continue;
            int x=m+i,z=n+j;
            at(x,1,z,"air");
            at(x,0,z,r>1?"andesite":r>.68?"light_blue_concrete":"cyan_concrete");
            if(r<=1){
                at(x,1,z,glass);
                if(r>.77&&s.beds&&rng.nextInt(8)==0)at(x,2,z,"green_carpet");
            }else if(rng.nextInt(3)==0)at(x,1,z,"cobblestone_slab");
        }
        int radius=Math.clamp(s.pathWidth/2,1,2);
        for(int j=-b-2;j<=b+2;j++)for(int i=-radius;i<=radius;i++){
            int x=m+i,z=n+j;
            String block=Math.abs(j)==b+2?"spruce_slab":"spruce_planks";
            at(x,1,z,block);
            if(Math.abs(i)==radius&&Math.abs(j)<=b)at(x,2,z,"spruce_fence[north=true,south=true]");
        }
        if(id==9){
            int z=Math.max(1,n-b-2);
            for(int i:new int[]{m-2,m+2})box(i,1,z,i,5,z,"red_concrete");
            box(m-3,4,z,m+3,4,z,"red_concrete");box(m-4,6,z,m+4,6,z,dark);
            box(m-3,5,z,m+3,5,z,"red_concrete");
        }
    }
    void fountain(){
        int r=Math.clamp(Math.min(m,n)/2,3,7);
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(x*x+z*z<=(r+.35)*(r+.35)){
            int a=m+x,b=n+z;
            at(a,0,b,s.fixtures&&(x+z)%3==0?"sea_lantern":"cyan_concrete");
            at(a,1,b,Math.hypot(x,z)>r-1?white:glass);
            if(Math.hypot(x,z)<2)at(a,2,b,glass);
        }
        box(m,1,n,m,4,n,white);
        box(m-1,4,n-1,m+1,4,n+1,white);
        for(int i:new int[]{-1,1}){
            box(m+2*i,1,n,m+2*i,4,n,glass);
            box(m,1,n+2*i,m,4,n+2*i,glass);
            at(m+i,5,n,glass);at(m,5,n+i,glass);
        }
        box(m,5,n,m,7,n,glass);
    }
    void flowerbed(){
        box(m-3,1,n-3,m+3,1,n+3,white);box(m-2,1,n-2,m+2,1,n+2,MOSS);
        for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)if(Math.abs(i)+Math.abs(j)>=2)
            at(m+i,2,n+j,(i+j)%2==0?FLOWER:BUSH);
        box(m,2,n,m,4,n,"cherry_log");box(m-2,5,n-2,m+2,5,n+2,"cherry_leaves[persistent=true]");
        box(m-1,6,n-1,m+1,6,n+1,"cherry_leaves[persistent=true]");
    }
    void monument(){
        for(int i=0;i<3;i++)box(m-3+i,i+1,n-3+i,m+3-i,i+1,n+3-i,i==1?white:dark);
        box(m,4,n,m,10,n,"quartz_pillar");
        for(int i=0;i<5;i++){
            at(m+i-2,7+i,n,"oxidized_copper");at(m+2-i,8+i,n+1,"cut_copper");
        }
        at(m,11,n,"gold_block");
    }
    void gazebo(){
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            if(Math.abs(x)+Math.abs(z)>6)continue;
            int a=m+x,b=n+z;
            at(a,1,b,"spruce_slab");
            if(Math.abs(x)==3&&Math.abs(z)==3)box(a,1,b,a,5,b,"stripped_spruce_log");
            at(a,5+(4-Math.max(Math.abs(x),Math.abs(z)))/2,b,roof);
        }
        if(s.fixtures)at(m,5,n,"ochre_froglight");
    }
    void court(){
        int a=m-2,b=n-2;
        String floor=id==16?"green_concrete":id==17?"orange_terracotta":"cyan_terracotta";
        for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
            int u=Math.abs(x),v=Math.abs(z);
            boolean line=u==a||v==b||z==0;
            String material=floor;
            if(id==16){
                if((z+100)/4%2==0)material="green_terracotta";
                int k=Math.min(a-1,Math.max(3,a/2)),r=Math.min(6,b/2);
                line|=(u==k&&v>=b-r)||(u<=k&&v==b-r)||Math.round(Math.hypot(u,v))==Math.min(4,b/3);
            }else if(id==17){
                if(Math.hypot(u,b-v)<Math.min(7,a))material="blue_terracotta";
                line|=Math.round(Math.hypot(u,v))==Math.min(3,b/3)||Math.round(Math.hypot(u,b-v))==Math.min(7,a);
            }else line|=u==a-2||u==0&&v<=b/2||u<=a-2&&v==b/2;
            at(x+m,0,z+n,line?paint:material);
        }
        if(id==18){
            box(2,1,n,w-3,1,n,"iron_bars[east=true,west=true]");
            box(2,2,n,w-3,2,n,"smooth_quartz_slab");
        }
        for(int sign:new int[]{1,-1}){
            int z=n+sign*b;
            if(id==16){
                for(int x:new int[]{m-3,m+3})box(x,1,z,x,3,z,white);
                box(m-3,4,z,m+3,4,z,white);
                box(m-3,1,z+sign,m+3,3,z+sign,"iron_bars[east=true,west=true]");
            }else if(id==17){
                box(m,1,z+sign,m,5,z+sign,dark);box(m-1,4,z,m+1,5,z,white);at(m,4,z-sign,"red_concrete");
            }
        }
        if(s.benches)for(int x:new int[]{1,w-2})for(int z=4;z<d-3;z+=6)Garden.bench(p,x,z,x==1?3:1);
    }
}
