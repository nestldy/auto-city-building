package ru.gorod;

import java.util.Arrays;

/** Walkable public buildings. Facades face local north, with a paved setback inside the plot. */
class Civic {
    static final String[] WALLS=("white_concrete smooth_quartz bricks white_concrete smooth_sandstone mud_bricks white_terracotta smooth_quartz white_concrete bricks smooth_sandstone bone_block cyan_terracotta quartz_block smooth_sandstone bricks light_gray_concrete bone_block black_concrete white_concrete stone_bricks bricks light_gray_concrete white_concrete smooth_quartz smooth_sandstone light_gray_concrete white_concrete bricks smooth_sandstone mud_bricks pink_terracotta smooth_quartz blue_terracotta smooth_quartz white_concrete").split(" ");
    static final String[] ACCENTS=("cyan_concrete light_blue_concrete yellow_concrete orange_concrete dark_prismarine stripped_spruce_wood red_concrete green_concrete orange_concrete red_terracotta green_concrete waxed_cut_copper blue_concrete emerald_block dark_prismarine red_concrete blue_concrete oxidized_copper red_concrete blue_concrete dark_prismarine orange_terracotta yellow_concrete lime_concrete oxidized_copper gold_block blue_concrete orange_concrete blue_concrete dark_prismarine red_terracotta pink_concrete red_concrete cyan_concrete green_terracotta yellow_concrete").split(" ");
    static final String[] TITLES={"","","","","","","SHOP","MARKET","MALL","CAFE","FOOD","HOTEL","","BANK","","","","","KINO","SPORT","","","",""};
    static int type(int id){return id<36?id:new int[]{8,11,14,0,16,32}[id-36];}
    static String[] palette(int id){
        if(id>=42)return Metropolis.palette(id);
        if(id>=36)return new String[]{
            "blue_concrete yellow_concrete light_blue_stained_glass smooth_stone polished_deepslate yellow_concrete",
            "white_terracotta smooth_quartz gray_stained_glass dark_prismarine polished_blackstone waxed_cut_copper",
            "bricks smooth_sandstone light_gray_stained_glass dark_prismarine stone_bricks oxidized_copper",
            "white_concrete smooth_quartz light_blue_stained_glass smooth_stone polished_andesite red_concrete",
            "white_concrete smooth_quartz cyan_stained_glass gray_concrete polished_deepslate blue_concrete",
            "smooth_sandstone smooth_quartz gray_stained_glass dark_prismarine polished_andesite gold_block"
        }[id-36].split(" ");
        boolean classic=id==4||id==13||id==14||id==17||id==24||id==25||id==29||id==31||id==32;
        String trim=classic?"quartz_pillar":id==21||id==22?"polished_andesite":id==9||id==10?"stripped_dark_oak_wood":"smooth_quartz";
        String windows=switch(id){case 0,1,8,12,16,19,26,27,34,35->"light_blue_stained_glass";case 6,9,23->"glass";default->"gray_stained_glass";};
        String cap=classic?"dark_prismarine":id==12||id==8?"smooth_quartz":"polished_andesite";
        return new String[]{WALLS[id],trim,windows,cap,"polished_deepslate",ACCENTS[id]};
    }
    final Plan p;private final Settings s;
    final int w,d,m,n,id,top;
    final String wall,trim,glass,roof,base,accent,light,marble,paving;
    final java.util.Random rng;
    Civic(Plan p,Settings s){
        this.p=p;this.s=s;w=s.width;d=s.depth;m=w/2;n=s.floors;top=n*4;id=type(s.service);
        var a=Buildings.palette(s);p.palette(a);
        wall=a[0];trim=a[1];glass=a[2];roof=a[3];base=a[4];accent=a[5];marble="smooth_quartz";paving=a[12];
        light=s.lights?"sea_lantern":trim;
        rng=new java.util.Random(s.seed);
    }
    static void create(Plan p,Settings s){if(s.service>=42)new Metropolis(p,s).build();else if(type(s.service)>=24)new Institutions(p,s).build();else new Civic(p,s).build();}
    void at(int x,int y,int z,String block){p.set(x,y,z,block);}
    void box(int x,int y,int z,int a,int b,int c,String block){p.fill(x,y,z,a,b,c,block);}
    boolean classic(){return id==4||id==13||id==14||id==17||id==24||id==25||id==29||id==31||id==32;}
    int layout(){
        if(s.layout!=0)return s.layout;
        return switch(id){case 0,2,3,4,8,14,16,20,24,29,30,31,32->2;case 1,11,12,26,33->3;default->1;};
    }
    int inset(int f){
        if(layout()==3&&f>0)return Math.min((w-15)/2,3+(f-1)*3/n);
        if(id==0&&s.layout==0&&f>1&&f>n*.65)return Math.max(0,(w-21)/2);
        return 0;
    }
    int front(int x,int f){
        int z=4;
        if(layout()==2&&Math.abs(x-m)<Math.max(5,w/4))z+=3;
        if(layout()==3&&f>0)z+=2;
        return z;
    }
    int back(int f){return d-2-(id==20&&d>=23?6:0)-(layout()==3&&f>0?1:0);}
    void build(){
        for(int x=0;x<w;x++)for(int z=0;z<d;z++){
            at(x,0,z,z<4&&x%5==1?"polished_andesite":paving);
        }
        for(int f=0;f<n;f++)floor(f);
        int start=front(m,0);
        entrance(start);
        roofline();
        if(s.signs)identity(start);
        if(s.detail>0)finishing();
        Finish.civic(this,s);
        if(s.trees&&w>=25){
            for(int x:new int[]{2,w-3})Garden.tree(p,x,1,s.tree==0?rng.nextInt(4)+1:s.tree,4);
        }
        if(s.benches&&w>=27&&id!=15&&id!=22)for(int x:new int[]{5,w-6})Garden.bench(p,x,1,2);
        if(s.lights)for(int x:new int[]{m-4,m+4}){at(x,1,1,base);at(x,2,1,light);}
        if(id==9||id==10)for(int x:new int[]{m-6,m+6})Garden.table(p,x,2,null);
        if(id==20&&d>=23)platform();
        boolean hall=s.interior&&(id==24||id==32);
        if(hall)new Halls(this,s).build();
        if(n>1){
            int x=hall?2+inset(n-1):m+3,z=hall?front(m,n-1)+2:back(n-1)-3;
            box(x,1,z+1,x,top-1,z+1,"polished_andesite");
            box(x,1,z,x,top-1,z,"ladder[facing=north]");
            for(int f=0;f<n;f++){
                box(x,f*4+1,z-1,x,f*4+2,z-1,"air");
                at(x,f*4,z-1,"polished_andesite");
            }
        }
        // Keep a clear path from the edge of the site through the front door.
        for(int z=0;z<start;z++)box(m-1,1,z,m+1,2,z,"air");
    }
    void finishing(){
        int h=Math.min(top,12);
        if(w>=29){
            for(int x:new int[]{m-9,m+9}){
                if(id==15||id==16||id==22||id==9||id==10)continue;
                if(p.get(x,1,2).equals("air")){
                    at(x,1,2,"polished_andesite");at(x,2,2,Garden.FLOWER);
                    p.note("Цветочницы");
                }
            }
        }
        if(w>=33&&s.detail>0&&id!=34){
            for(int x=3;x<w-3;x+=7)for(int y=1;y<top;y+=4){
                if(y>h&&s.detail<2)break;
                int f=y/4,z=front(x,f)-1;
                if(x<=inset(f)+1||x>=w-2-inset(f)||Math.abs(m-x)<8)continue;
                if(p.get(x,y,z).equals("air")&&!p.get(x,y,z+1).equals("air")){
                    at(x,y,z,"smooth_stone_slab");
                    if(y>1&&s.detail==2)at(x,y+1,z,Garden.FLOWER);
                }
            }
        }
        if(s.interior&&d>=23){
            int z=front(m,0)+3;
            for(int sign:new int[]{-1,1}){
                int x=m+sign*3;
                if(p.get(x,1,z).equals("air")&&p.get(x,2,z).equals("air")){
                    at(x,1,z,"stripped_spruce_log");at(x,2,z,Garden.BUSH);
                    if(s.detail>1)at(x,3,z,Garden.FLOWER);
                }
            }
            if(id==11||id==23){
                box(m-2,1,z+2,m+1,1,z+2,trim);at(m-2,2,z+2,"black_stained_glass_pane[east=true,west=true]");
                p.note("Стойка регистрации");
            }
        }
        if(w>=39&&d>=27&&s.interior&&id<24){
            for(int y=0;y<top;y+=4){
                for(int sign:new int[]{-1,1}){
                    int x=m+sign*4,z=back(y/4)-4;
                    if(!p.get(x,y+1,z).equals("air"))continue;
                    at(x,y+1,z,(id==2||id==4||id==5)?"bookshelf":"spruce_stairs[facing=south]");
                    if(p.get(x,y+1,z+1).equals("air")){at(x,y+1,z+1,"oak_fence");at(x,y+2,z+1,light);}
                }
            }
        }
    }
    private void floor(int f){
        int y=f*4,l=inset(f)+1,r=w-2-inset(f),b=back(f);
        for(int x=l;x<=r;x++){
            int z0=front(x,f);
            int next=front(x,f+1),off=inset(f+1)+1;
            for(int z=z0;z<=b;z++){
                boolean front=z==z0;
                boolean rim=front||x==l||x==r||z==b||z<front(x-1,f)||z<front(x+1,f);
                boolean terrace=f==n-1||x<off||x>=w-off||z<next||z>back(f+1);
                boolean atrium=(id==8||id==19||id==18)&&n>1&&Math.abs(x-m)<=2&&z>=z0+2&&z<=b-3;
                if(!atrium||f==0)at(x,y,z,rim?(f==0?base:trim):"smooth_stone");
                if(!atrium||terrace){
                    String cap=terrace?roof:"smooth_stone";
                    if(s.lights&&x%5==2&&z%5==2&&!rim)cap=light;
                    if(atrium&&terrace&&id!=18)cap=glass;
                    at(x,y+4,z,cap);
                    if(terrace&&rim)at(x,y+5,z,trim);
                }else if(Math.abs(x-m)==2)at(x,y+4,z,trim);
                if(!rim)continue;
                int u=front||z==b?x:z;
                boolean corner=(x==l||x==r)&&(z==z0||z==b);
                boolean pattern=Math.floorMod(u-1,4)==0;
                boolean tall=s.windows==3||s.windows==0&&(id==8||id==12||id==6||id==9||id==23||id==19);
                boolean glazed=!corner&&switch(s.windows){
                    case 1->u%4==2;case 2->!pattern;case 3->true;
                    default->id==18||id==22?false:id==21?u%5<3:!pattern;
                };
                String col=corner?trim:wall;
                if(id==3)col=new String[]{"yellow_concrete","lime_concrete","red_concrete","light_blue_concrete"}[(u/4+f)%4];
                if(id==12||id==8||id==11)col=pattern?trim:wall;
                if(id==16||id==2||id==0)col=f%2==0?accent:wall;
                for(int j=1;j<=3;j++)at(x,y+j,z,glazed&&(tall||j>1)?glass:col);
                if(front){
                    if(classic()&&x%4==1||id==21&&x%6==1||id==12&&pattern)
                        box(x,y+1,z-1,x,y+4,z-1,trim);
                    if(id==8||id==1||id==3||id==19||id==0||id==11||id==12||id==22){
                        at(x,y+4,z-1,(id==12?f%4==0:x%7==0||f==0)?accent:trim);
                    }
                    if(id==11&&f>0&&x%4==2)at(x,y+1,z-1,"iron_trapdoor");
                }
            }
        }
        if(s.interior){
            if(id!=24&&id!=32&&!PublicRooms.build(this,s,f,l,r,b))rooms(f,l,r,b);
            p.note("Этажи с обстановкой");
        }
    }
    void rooms(int f,int l,int r,int b){
        int y=f*4,front=front(m,f);
        for(int side:new int[]{-1,1}){
            int x0=side<0?l+2:m+4,x1=side<0?m-4:r-2;
            if(x0>x1)continue;
            int k=(x0+x1)/2;
            switch(id){
                case 0,1,11->{
                    for(int z=front+1;z<=b-2;z+=4){
                        box(x0,y+1,z,x1,y+3,z,wall);
                        box(k,y+1,z,k,y+2,z,"air");
                        for(int x=x0;x<x1;x+=3){
                            at(x,y+1,z+1,"white_wool");at(x,y+1,z+2,id==11?"brown_wool":"light_blue_wool");
                            at(x+1,y+1,z+1,"oak_planks");at(x+1,y+2,z+1,light);
                        }
                    }
                }
                case 2,3,4,12,14,16->{
                    box(x0,y+2,b-1,x1,y+3,b-1,id==2||id==4?"green_terracotta":accent);
                    for(int x=x0;x<=x1;x+=3)for(int z=front+2;z<b-2;z+=3){
                        at(x,y+1,z,"spruce_stairs[facing=north]");
                        at(x,y+1,z+1,id==3?accent:"oak_slab[type=top]");
                        if(id==12)at(x,y+2,z+1,"black_stained_glass_pane[east=true,west=true]");
                    }
                }
                case 5,6,7,8,22,23->{
                    for(int x=x0;x<=x1;x+=3)for(int z=front+3;z<b-1;z++){
                        if((z-front)%6==0)continue;
                        String a=id==5?"bookshelf":id==22?"oak_planks":
                            new String[]{"red_terracotta","yellow_terracotta","bookshelf","melon","lime_terracotta"}[rng.nextInt(5)];
                        at(x,y+1,z,a);at(x,y+2,z,id==5||id==22?a:"smooth_stone_slab");
                    }
                    box(x0,y+1,front+1,x1,y+1,front+1,trim);at(k,y+2,front+1,base);
                }
                case 9,10->{for(int x=x0+1;x<x1;x+=4)for(int z=front+2;z<=b-2;z+=3){
                    at(x,y+1,z,"spruce_planks");at(x-1,y+1,z,"oak_stairs[facing=west]");at(x+1,y+1,z,"oak_stairs[facing=east]");
                }}
                case 17->{for(int z=front+2;z<b-1;z+=4){
                    at(k,y+1,z,trim);at(k,y+2,z,rng.nextBoolean()?"amethyst_block":"gold_block");
                    at(k,y+3,z,light);
                }}
                case 18->{
                    box(l+2,y+1,b-1,r-2,y+3,b-1,"white_concrete");
                    for(int x=x0;x<=x1;x+=2)for(int z=front+1;z<b-2;z+=2)at(x,y+1,z,"crimson_stairs[facing=north]");
                }
                case 19->{
                    if(f==0){
                        for(int x=x0;x<=x1;x++)for(int z=front+1;z<b;z++)at(x,y,z,z==(front+b)/2?marble:"orange_terracotta");
                        box(k,y+1,b-2,k,y+3,b-2,base);at(k,y+3,b-3,"red_concrete");
                    }else for(int z=front+2;z<b-1;z++)at(k,y+1,z,"smooth_quartz_stairs[facing="+(side<0?"west":"east")+"]");
                }
                case 21->{for(int z=front+2;z<b;z+=4){
                    box(x0,y+1,z,x1,y+1,z,base);at(k,y+2,z,"iron_block");at(k,y+3,z,"iron_bars");
                }}
                default->{box(x0,y+1,front+2,x1,y+1,front+2,trim);at(k,y+2,front+2,glass);
                    for(int z=front+4;z<b;z+=3)at(k,y+1,z,"spruce_stairs[facing=south]");}
            }
        }
    }
    void entrance(int z){
        for(int i=-3;i<=3;i++){
            int x=m+i;
            box(x,1,z-1,x,3,z-1,"air");
            box(x,1,z,x,3,z,Math.abs(i)==3?accent:glass);
            if(s.canopy){
                for(int q=1;q<=3;q++)at(x,3,z-q,q==3?accent:trim);
                if(Math.abs(i)==3)box(x,1,z-2,x,2,z-2,trim);
                if(i==0&&s.lights)at(x,3,z-1,light);
            }
        }
        for(int i=-1;i<=0;i++){
            String hinge=i<0?"right":"left";
            for(int j=1;j<=2;j++)at(m+i,j,z,"dark_oak_door[facing=north,hinge="+hinge+",half="+(j==1?"lower":"upper")+"]");
        }
        if(id==6||id==9||id==10||id==23){
            for(int x=2;x<w-2;x++)if(Math.abs(x-m)>3){
                int f=front(x,0);
                box(x,1,f,x,3,f,glass);
                if(s.canopy)box(x,3,f-2,x,3,f-1,x%2==0?accent:"white_wool");
            }
        }
        if(id==15||id==16||id==22){
            for(int x:new int[]{m-7,m+7}){
                if(x<3||x>w-4)continue;
                int f=front(x,0);
                box(x-2,1,f-1,x+2,3,f-1,"air");
                for(int j=1;j<=3;j++)box(x-2,j,f,x+2,j,f,j==2?glass:"iron_block");
                box(x-2,4,f-1,x+2,4,f-1,accent);
                for(int a:new int[]{x-2,x+2})box(a,0,0,a,0,f-1,"yellow_concrete");
            }
        }
        if(classic()){
            int high=Math.min(12,top);
            for(int i:new int[]{-6,-4,4,6}){
                box(m+i,1,1,m+i,high,1,"quartz_pillar");
                at(m+i,1,1,base);at(m+i,high,1,trim);
            }
            box(m-7,high,1,m+7,high,z,trim);
            for(int j=0;j<4;j++)box(m-7+2*j,high+1+j,1,m+7-2*j,high+1+j,2,j==0?accent:marble);
        }
    }
    void roofline(){
        int h=top,back=back(n-1);
        int front=front(m,n-1),z=(back+front)/2;
        if(id==0){
            int r=Math.min(6,(back-front-1)/2);
            if(r>=3){
                box(m-r,h+1,z-r,m+r,h+1,z+r,base);
                for(int i=-r+1;i<r;i++)for(int j=-r+1;j<r;j++){
                    if(Math.round(Math.hypot(i,j))==r-1)at(m+i,h+1,z+j,"yellow_concrete");
                    if(Math.abs(j)<=r-2&&(Math.abs(i)==(r>=5?2:1)||j==0&&Math.abs(i)<2))at(m+i,h+1,z+j,marble);
                }
                for(int a:new int[]{-r,r})for(int b:new int[]{-r,r})at(m+a,h+1,z+b,light);
            }
        }else if(id==8||id==20||id==19||id==5){
            int half=Math.min(6,(w-5)/2);
            for(int i=-half;i<=half;i++){
                int level=1+(half-Math.abs(i))/2;
                box(m+i,h+1,front+1,m+i,h+level,back-1,glass);
                for(int j=front+1;j<=back-1;j+=5)at(m+i,h+level,j,trim);
            }
        }else if(id==21||id==22){
            for(int x=4;x<w-3;x+=7)for(int j=0;j<4;j++)box(x-2+j,h+1,front+1,x-2+j,h+j+1,back-1,j==3?glass:roof);
            if(id==21)for(int x:new int[]{m-5,m+5})for(int j=1;j<12;j++)
                box(x,h+j,back-3,x+1,h+j,back-2,j%4==0?marble:"bricks");
        }else if(id==15){
            int x=w-6;
            for(int j=0;j<11;j++)box(x-2,h+j,back-5,x+2,h+j,back-1,j==8?glass:j==10?accent:wall);
            box(x,h+11,back-3,x,h+15,back-3,"iron_bars");
        }else if(id==14||id==4||id==17){
            for(int j=0;j<6;j++){
                int r=(int)Math.sqrt(25-j*j);
                for(int a=-r;a<=r;a++)for(int b=-r;b<=r;b++)if(a*a+b*b<=r*r)
                    at(m+a,h+j+1,z+b,j==0?trim:roof);
            }
            box(m,h+7,z,m,h+9,z,"gold_block");
        }else{
            int count=Math.min(3,(w-6)/6);
            for(int i=0;i<count;i++){
                int x=m-3*(count-1)+6*i;
                box(x-1,h+1,z-1,x+1,h+1,z+1,base);
                box(x-1,h+2,z-1,x+1,h+2,z+1,"iron_trapdoor");
            }
            if(id==12||id==16){
                box(m-2,h+1,z-2,m+2,h+3,z+2,wall);box(m,h+4,z,m,h+10,z,"iron_bars");at(m,h+11,z,light);
            }
        }
    }
    void platform(){
        int b=back(0);
        for(int x=0;x<w;x++){
            box(x,0,b+2,x,0,b+3,paving);
            for(int z=b+3;z<=b+7;z++){
                at(x,0,z,Railway.bed(z-b-5,x,"gravel"));
                if(Railway.steel(z-b-5))at(x,1,z,Railway.STEEL);
            }
            at(x,1,b+2,"yellow_concrete");
            if(x%6==2)box(x,1,b+1,x,4,b+1,trim);
            box(x,5,b+1,x,5,b+3,x%4==0?trim:glass);
        }
        box(m-1,1,b,m+1,3,b,"air");
    }
    static String glyph(char c){
        return switch(c){
            case 'A'->"010101111101101";case 'B'->"110101110101110";
            case 'C'->"111100100100111";case 'D'->"110101101101110";
            case 'E'->"111100110100111";case 'F'->"111100110100100";
            case 'H'->"101101111101101";case 'I'->"111010010010111";
            case 'K'->"101101110101101";case 'L'->"100100100100111";
            case 'M'->"101111111101101";case 'N'->"101111111111101";
            case 'O'->"111101101101111";case 'P'->"111101111100100";
            case 'R'->"110101110101101";case 'S'->"111100111001111";
            case 'T'->"111010010010010";case 'U'->"101101101101111";
            default->"010111111010010";
        };
    }
    void identity(int z){
        String title=TITLES[id];
        
        if(!title.isEmpty()){
            int count=Math.min(title.length(),(w-3)/4),span=count*2;
            if(count<title.length()){title=title.substring(0,1);count=1;span=2;}
            int q=layout()==2?2:z-2;
            int baseY=4;
            if(n>=3)baseY=5;
            if(id==13)baseY=Math.min(12,top)+1;
            box(m-span,baseY,q,m+span,baseY+6,q,accent);
            for(int i=0;i<count;i++){
                String bits=glyph(title.charAt(i));
                for(int bit=0;bit<15;bit++)if(bits.charAt(bit)=='1')
                    at(m+span-1-4*i-bit%3,baseY+5-bit/3,q,s.lights?"sea_lantern":marble);
            }
            for(int i:new int[]{-span+1,span-1})box(m+i,baseY,q+1,m+i,baseY,front(m+i,0),base);
            if(id==18)for(int j=-span;j<=span;j+=2){
                at(m+j,baseY,q-1,light);at(m+j,baseY+6,q-1,light);
            }
            return;
        }
        if(id==0||id==1||id==23){
            int q=z-2;
            box(m-3,4,q,m+3,10,q,accent);box(m-3,4,q+1,m+3,4,z,trim);
            box(m,5,q,m,9,q,light);box(m-2,7,q,m+2,7,q,light);
        }else if(id==2||id==14||id==20){
            int q=Math.max(2,z-2);
            box(m-3,4,q,m+3,top+5,z+1,accent);
            box(m-2,top,q-1,m+2,top+4,q-1,marble);
            box(m,top+2,q-1,m,top+4,q-1,base);at(m-1,top+2,q-1,base);
            box(m-4,top+6,q-1,m+4,top+6,z+2,roof);
            box(m,top+7,q+1,m,top+10,q+1,"iron_bars");box(m+1,top+9,q+1,m+3,top+10,q+1,accent);
        }else if(id==3){
            for(int i=-4;i<=4;i++)box(m+i,4,z-1,m+i,4+(4-Math.abs(i))/2,z,i%2==0?accent:"yellow_concrete");
        }else if(id==15||id==16||id==22){
            for(int i=-2;i<=2;i++)box(m+i,4,z-1,m+i,6-Math.abs(i),z,accent);
            at(m,5,z-2,light);
        }
    }
}
