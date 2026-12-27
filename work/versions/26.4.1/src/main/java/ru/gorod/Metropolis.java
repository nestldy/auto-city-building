package ru.gorod;

import java.util.Random;

/** Public buildings with variable parcels. The northern edge, z=0, faces the street. */
class Metropolis {
    private static final String[] STYLES={
        "smooth_quartz white_concrete gray_stained_glass smooth_stone polished_deepslate light_blue_concrete",
        "light_gray_concrete white_concrete light_blue_stained_glass smooth_quartz polished_deepslate cyan_concrete",
        "light_gray_concrete smooth_quartz gray_stained_glass polished_andesite gray_concrete yellow_concrete",
        "polished_deepslate smooth_stone gray_stained_glass smooth_stone black_concrete red_concrete",
        "white_concrete smooth_quartz gray_stained_glass gray_concrete polished_deepslate yellow_concrete",
        "smooth_sandstone smooth_quartz light_blue_stained_glass smooth_stone polished_deepslate red_concrete",
        "gray_concrete white_concrete black_stained_glass smooth_stone polished_deepslate light_gray_concrete",
        "smooth_stone smooth_quartz gray_stained_glass white_concrete gray_concrete orange_concrete",
        "smooth_sandstone white_concrete cyan_stained_glass smooth_stone polished_deepslate dark_prismarine",
        "white_concrete smooth_quartz black_stained_glass gray_concrete black_concrete waxed_cut_copper",
        "smooth_sandstone smooth_quartz gray_stained_glass dark_prismarine stone_bricks stripped_dark_oak_wood",
        "polished_deepslate white_concrete light_gray_stained_glass smooth_stone black_concrete gray_concrete",
        "white_concrete smooth_quartz gray_stained_glass smooth_quartz polished_andesite black_concrete",
        "white_concrete smooth_quartz light_blue_stained_glass gray_concrete polished_deepslate blue_concrete",
        "white_concrete smooth_quartz light_gray_stained_glass gray_concrete polished_andesite red_concrete",
        "black_concrete polished_andesite gray_stained_glass polished_deepslate black_concrete waxed_cut_copper",
        "polished_andesite white_concrete light_blue_stained_glass smooth_quartz polished_deepslate blue_concrete",
        "white_terracotta white_concrete gray_stained_glass light_gray_concrete gray_concrete orange_concrete",
        "light_gray_concrete smooth_quartz light_gray_stained_glass smooth_stone gray_concrete blue_concrete",
        "white_concrete smooth_stone gray_stained_glass gray_concrete polished_deepslate blue_concrete",
        "light_gray_concrete white_concrete light_blue_stained_glass smooth_quartz gray_concrete blue_concrete",
        "stripped_dark_oak_wood cut_sandstone gray_stained_glass dark_prismarine mud_bricks orange_terracotta",
        "smooth_quartz white_concrete gray_stained_glass gray_concrete black_concrete red_concrete",
        "smooth_quartz white_concrete glass smooth_stone black_concrete orange_concrete"
    };
    static int limit(int id){
        return switch(id){
            case 42,43,44,58->4;
            case 45,53,54,55,56,63,64,65->6;
            case 60,61->9;
            case 62->1;
            case 51,59->26;
            default->16;
        };
    }
    static String[] palette(int id){return STYLES[id-42].split(" ");}
    final Plan p;
    final Settings s;
    final int id,w,d,m,n,top;
    final String wall,trim,glass,roof,base,accent,glow,paving,asphalt,paint;
    static final String BAR="iron_bars[east=true,west=true]",PANE="light_blue_stained_glass_pane[east=true,west=true]";
    static final String[] COLORS={"red_concrete","orange_concrete","yellow_concrete","lime_concrete","cyan_concrete","blue_concrete","purple_concrete"};
    final Random rng;
    int front=5,back,lo=2,hi;
    Metropolis(Plan p,Settings s){
        this.p=p;this.s=s;id=s.service;w=s.width;d=s.depth;m=w/2;n=s.floors;top=4*n;
        back=d-2;hi=w-3;rng=new Random(s.seed);
        var a=Buildings.palette(s);p.palette(a);
        wall=a[0];trim=a[1];glass=a[2];roof=a[3];base=a[4];accent=a[5];paving=a[12];asphalt=a[13];paint=a[15];
        glow=s.lights?"sea_lantern":trim;
    }
    void at(int x,int y,int z,String block){p.set(x,y,z,block);}
    void box(int x,int y,int z,int a,int b,int c,String block){p.fill(x,y,z,a,b,c,block);}
    void build(){
        p.note(Catalog.label(s));
        box(0,0,0,w-1,0,d-1,paving);
        if(id<=44||id==58){new Terminal(p,s).build();return;}
        if(id>=60&&id<=62){new Garage(p,s).build();return;}
        if(id==54&&d>=25&&w>=31)front=9;
        if(id==53||id==45||id==46)front=d>=23?6:4;
        shell();
        if(id==45)cinema();
        else{
            vertical();
            if(s.interior)interior();
        }
        entrance(m,face(m,0),0);
        finish();
        plaza();
    }
    void plaza(){
        for(int x=1;x<w-1;x++)if(Math.abs(x-m)>3&&x%6==0){
            at(x,0,0,glow);at(x,0,1,"polished_andesite");
        }
        if(s.trees&&w>=25&&id!=63&&id!=64)for(int x:new int[]{2,w-3}){
            Plan tree=new Plan();
            Garden.tree(tree,x,2,s.tree==0?1+rng.nextInt(4):s.tree,4);
            tree.forEach((tx,ty,tz,b)->{
                if(tx>=0&&tx<w&&tz>=0&&tz<d&&(ty==0||p.get(tx,ty,tz).equals("air")))at(tx,ty,tz,b);
            });
            p.note("Деревья");
        }
        if(s.benches&&w>=27&&id!=63&&id!=64)for(int x:new int[]{6,w-7})Garden.bench(p,x,1,2);
    }
    void entrance(int x,int z,int y){
        box(x-1,y+1,z-2,x+1,y+2,z+1,"air");
        box(x-2,y+1,z,x+2,y+3,z,glass);
        for(int i=-1;i<=0;i++)for(int k=1;k<=2;k++)
            at(x+i,y+k,z,"dark_oak_door[facing=north,hinge="+(i==-1?"right":"left")+",half="+(k==1?"lower":"upper")+"]");
        for(int u:new int[]{-3,3})box(x+u,y+1,z-1,x+u,y+3,z-1,trim);
        if(s.canopy){
            box(x-3,y+3,z-3,x+3,y+3,z-1,trim);
            box(x-3,y+3,z-3,x+3,y+3,z-3,accent);
            at(x,y+3,z-1,glow);
        }
        p.note("Входная группа");
    }
    void sign(String text,int x,int y,int z,String bg,String fg){
        if(!s.signs)return;
        int half=text.length()*2;
        if(x-half<0||x+half>=w)return;
        box(x-half,y,z,x+half,y+6,z,bg);
        for(int i=0;i<text.length();i++){
            var glyph=Civic.glyph(text.charAt(i));
            for(int j=0;j<15;j++)if(glyph.charAt(j)=='1')at(x+half-1-4*i-j%3,y+5-j/3,z,fg);
        }
    }
    private int face(int x,int f){
        int u=Math.abs(x-m);
        if(id==52)return front+(int)Math.round(Math.min(5,d/7.)*(1-Math.pow((double)u/m,2)));
        if(id==54&&front==9)return f==0?13:9;
        if(id==48&&f==0)return front+2;
        if(id==50&&d>=25)return front+Math.min(f/2,4);
        if(s.layout==2&&u<w/5&&d>=21)return front+2;
        if(s.layout==3&&f>0)return front+Math.min(3,f/2);
        if(s.layout==0&&(id==47||id==49)&&f>0)return front+Math.min(4,4*f/n);
        return front;
    }
    private int inset(int f){
        if(id==54)return f==0&&front==9?3:0;
        if(id==48&&f==0)return 2;
        if(id==47&&f==n-1&&n>=3)return 2;
        return s.layout==3&&w>=31?Math.min(3,f/3):0;
    }
    private boolean atrium(int x,int z){
        return (id==46||id==47||id==53)&&w>=33&&d>=27&&Math.abs(x-m)<=Math.min(5,w/8)&&Math.abs(z-d/2)<=d/8;
    }
    private void shell(){
        int pitch=s.windows==1?2:s.windows==2?5:s.windows==3?7:4;
        for(int f=0;f<n;f++){
            int y=f*4,l=lo+inset(f),r=hi-inset(f);
            for(int x=l;x<=r;x++){
                int z0=face(x,f),t=Math.min(x-l,r-x),u=Math.abs(x-m);
                boolean end=t==0;
                int next=f==n-1?z0:Math.min(z0,face(x,f+1));
                for(int z=next;z<=back;z++){
                    boolean hole=atrium(x,z);
                    String floor=f==n-1?roof:"smooth_stone";
                    if(hole)floor=f==n-1?(x%5==0?trim:glass):"air";
                    else if(s.lights&&x%6==3&&z%6==0)floor=glow;
                    at(x,y+4,z,floor);
                    if(f>0&&p.get(x,y,z).equals("air")&&!hole)at(x,y,z,trim);
                    if(f>0&&hole&&z==d/2-d/8)at(x,y+1,z-1,PANE);
                    if(z<z0)continue;
                    if(end||z==back){
                        boolean pillar=end?(z-z0)%pitch==0||z==back:t%pitch==0;
                        String material=pillar?wall:id==45||id==53?base:glass;
                        box(x,y+1,z,x,y+3,z,material);
                        at(x,y+4,z,id==57?wall:trim);
                        if(end&&z%pitch==0&&id!=45&&id!=49&&id!=51&&id!=59){
                            box(x+(x==l?-1:1),y+1,z,x+(x==l?-1:1),y+4,z,id==48?trim:wall);
                        }
                    }
                }
                boolean column=t%pitch==0||end;
                if((x>l&&z0>face(x-1,f))||(x<r&&z0>face(x+1,f)))box(x,y+1,z0-1,x,y+3,z0,trim);
                box(x,y+1,z0,x,y+3,z0,column?wall:glass);
                at(x,y+4,z0,trim);
                facade(x,y,z0,t,u,f,column);
            }
        }
        for(int z=front;z<=back;z++)for(int x:new int[]{lo,hi})
            if(!p.get(x,top,z).equals("air"))at(x,top+1,z,trim);
    }
    private void facade(int x,int y,int z,int t,int u,int f,boolean column){
        switch(id){
            case 45->{
                if(f>0){
                    box(x,y+1,z,x,y+4,z,wall);
                    if(t%6==0)box(x,y+1,z-1,x,y+4,z-1,base);
                }
                at(x,top,z-1,accent);
            }
            case 46,47->{
                if(column&&f>0)box(x,y+1,z-1,x,y+3,z-1,id==46?base:trim);
                box(x,y+4,z-1,x,y+4,z,id==46&&f%2==0?base:trim);
                if(id==46&&u<w/6)box(x,y+1,z-1,x,y+4,z-1,u%5==0?trim:glass);
                if(f>0&&id==47&&t%7<5&&u>4){
                    box(x,y+1,z-1,x,y+3,z-1,COLORS[(t/7+f)%7]);
                    if(t%7==2)at(x,y+2,z-1,glow);
                }
            }
            case 48,49,57->{
                if(f>0||id!=48)box(x,y+1,z-1,x,y+4,z-1,t%2==0?
                    (id==49?COLORS[t/2%7]:id==57?accent:trim):glass);
                if(id==48&&f==1)at(x,y,z-1,base);
                if(id==49&&f==n-1)at(x,y+4,z-1,trim);
            }
            case 52,56,59->{
                if(t%4==0)box(x,y+1,z-1,x,y+4,z-1,trim);
                if(f>0){
                    box(x,y+1,z,x,y+1,z,id==56?wall:base);
                    if(id==52&&t%4!=0){at(x,y,-1+z,trim);at(x,y+1,z-1,PANE);}
                }
            }
            case 50->{
                int band=(f/2+t/7)%3;
                if(t%7==0)box(x,y+1,z-1,x,y+4,z-1,trim);
                box(x,y+4,z-2,x,y+4,z,band==1?accent:trim);
                if(f>0&&f%2==0&&t%7!=0){
                    at(x,y+1,z-2,band==2?"azalea_leaves[persistent=true]":PANE);
                    if(t%7==3)at(x,y+1,z-1,"potted_bamboo");
                }
            }
            case 51->{
                for(int k=1;k<=4;k++){
                    int line=Math.floorMod(x+(y+k)/2,11);
                    if(line<=1||Math.floorMod(x-(y+k)/2,11)==0)at(x,y+k,z-1,accent);
                    if(t<=1)at(x,y+k,z-1,trim);
                }
            }
            case 53->{
                if(f>0)box(x,y+1,z,x,y+4,z,base);
                if(t%4==0||t==1)box(x,y+1,z-1,x,y+4,z-1,wall);
                if(u<=2)for(int i=1;i<=4;i++)at(x,y+i,z-1,(x+y+i)%2==0?trim:glass);
            }
            case 54->{
                if(f>0)for(int i=1;i<=4;i++)at(x,y+i,z-1,(x+3*f)%7<4&&i==2?base:trim);
            }
            case 55,65->{
                if(t%5==0)box(x,y+1,z-1,x,y+4,z-1,trim);
                if(u==4)box(x,y+1,z-2,x,y+4,z-2,base);
                if(u<=4&&f==n-1)at(x,top,z-2,base);
            }
            case 63,64->{
                if(t%4==0)box(x,y+1,z-1,x,y+4,z-1,id==63?wall:accent);
                if(f==0&&t%4==2)at(x,y+3,z-1,glow);
                if(f==n-1)box(x,top,z-1,x,top,z,trim);
            }
        }
    }
    private void vertical(){
        if(n==1)return;
        int shaft=hi-2;
        for(int f=0;f<n;f++)shaft=Math.min(shaft,hi-inset(f)-2);
        if(!Stairwell.build(p,s,shaft-2,back-4,n)){
            box(shaft,1,back,shaft,top-1,back,wall);
            box(shaft,1,back-1,shaft,top-1,back-1,"ladder[facing=north]");
            p.note("Лестница");
        }
    }
    private void interior(){
        for(int f=0;f<n;f++){
            int y=4*f;
            int first=Math.max(face(m,f),face(m/2,f))+2;
            if(id==52||id==59||id==56){
                if(f==0){counter(lo+3,y,first+1);seats(m+2,y,first+1,3);continue;}
                for(int x=lo+inset(f)+1;x+5<=hi-inset(f);x+=6){
                    int len=Math.min(6,back-first-3);
                    if(len<3||x>=hi-11&&first+len>back-10)continue;
                    if(!p.get(x+3,y+1,first+len).equals("air"))continue;
                    box(x,y+1,first-1,x,y+3,first+len,wall);
                    box(x,y+1,first+len,x+5,y+3,first+len,wall);
                    box(x+3,y+1,first+len,x+3,y+2,first+len,"air");
                    box(x+1,y+1,first,x+2,y+1,first+2,id==56?"light_blue_wool":"white_wool");
                    box(x+1,y+1,first,x+2,y+1,first,"white_wool");
                    at(x+4,y+1,first,accent);at(x+4,y+2,first,"potted_fern");
                    at(x+1,y+1,first+len-1,"spruce_planks");
                    at(x+1,y+2,first+len-1,"black_concrete");
                    if(len>=5)at(x+4,y+1,first+len-2,"dark_oak_stairs[facing=east]");
                    if(s.lights)at(x+3,y+4,first+len/2,glow);
                    p.note(id==56?"Палаты":"Номера");
                }
            }else if(id==53||id==54||id==49){
                for(int x=lo+4;x<hi-2;x+=7)for(int z=first+2;z<back-1;z+=7){
                    if(!free(x,y,z,2))continue;
                    int c=rng.nextInt(COLORS.length);
                    box(x-1,y+1,z-1,x+1,y+1,z+1,trim);
                    at(x,y+2,z,COLORS[c]);at(x+1,y+2,z,COLORS[(c+1)%7]);at(x,y+3,z,COLORS[(c+2)%7]);
                    at(x,y+4,z,glow);p.note("Экспонаты");
                }
                for(int z=first;z+3<back;z+=5)box(lo+inset(f)+1,y+2,z,lo+inset(f)+1,y+3,z+2,COLORS[rng.nextInt(7)]);
            }else if(id==63||id==64){
                if(f==0)counter(lo+3,y,first+1);
                for(int z=first+1;z<back-1;z+=5)for(int x=lo+3;x<=hi-2;x+=5){
                    if(!free(x,y,z,1))continue;
                    at(x,y+1,z,"stripped_oak_wood");
                    at(x,y+2,z,"spruce_pressure_plate");
                    at(x-1,y+1,z,"dark_oak_stairs[facing=west]");
                    at(x+1,y+1,z,"dark_oak_stairs[facing=east]");p.note("Столики");
                }
            }else if(id==46||id==47||id==65){
                for(int x=lo+3;x<hi-1;x+=5)for(int z=first+1;z<back-1;z+=6){
                    if(!free(x,y,z,2))continue;
                    box(x,y+1,z-1,x,y+1,z+1,"stripped_spruce_wood");
                    for(int i=-1;i<=1;i++)at(x,y+2,z+i,COLORS[rng.nextInt(7)]);
                    p.note("Витрины");
                }
                if(f==0)counter(lo+3,0,back-2);
            }else{
                if(f==0)counter(lo+4,0,first+1);
                for(int z=first+1;z<back-1;z+=5)for(int x=lo+4;x<hi-2;x+=6){
                    if(!free(x,y,z,1))continue;
                    box(x-1,y+1,z,x+1,y+1,z,"stripped_oak_wood");
                    at(x,y+2,z,"black_stained_glass_pane[east=true,west=true]");
                    at(x,y+1,z+1,"polished_blackstone_stairs[facing=south]");
                    at(x+1,y+2,z,rng.nextBoolean()?"potted_bamboo":"stone_pressure_plate");
                    p.note("Рабочие места");
                }
                if(f>0&&back-first>9)for(int x=lo+2;x<m-2;x+=2)box(x,y+1,back-1,x,y+2,back-1,"bookshelf");
            }
        }
        if(id==46||id==47||id==53)for(int x=2;x<w-2;x++)for(int z=1;z<back;z++){
            if(!atrium(x,z))continue;
            for(int j=4;j<top;j+=4){
                if(!atrium(x-1,z))at(x-1,j+1,z,"glass_pane[north=true,south=true]");
                if(!atrium(x+1,z))at(x+1,j+1,z,"glass_pane[north=true,south=true]");
                if(!atrium(x,z+1))at(x,j+1,z+1,PANE);
            }
        }
    }
    private boolean free(int x,int y,int z,int r){
        if(Math.abs(x-m)<3+r||x-r<=lo+inset(y/4)||x+r>=hi-inset(y/4)||z+r>=back||
           z-r<=face(x,y/4)||n>1&&x+r>=hi-8&&z+r>=back-10)return false;
        for(int i=x-r;i<=x+r;i++)for(int j=z-r;j<=z+r;j++)
            if(atrium(i,j)||!p.get(i,y+1,j).equals("air")||p.get(i,y,j).equals("air"))return false;
        return true;
    }
    void counter(int x,int y,int z){
        box(x-2,y+1,z,x+2,y+1,z,accent);at(x-1,y+2,z,"black_stained_glass_pane[east=true,west=true]");
        at(x+1,y+2,z,"potted_fern");at(x,y+1,z+1,"spruce_stairs[facing=south]");p.note("Стойка обслуживания");
    }
    void seats(int x,int y,int z,int length){
        if(length<=0)return;
        box(x,y+1,z,x+length-1,y+1,z,"polished_blackstone_stairs[facing=south]");
        p.note("Места ожидания",length);
    }
    private void cinema(){
        int start=front+5;
        box(lo+1,1,start-1,hi-1,top-1,back-1,"air");
        box(lo+1,1,start-1,hi-1,top-1,start-1,base);
        for(int x:new int[]{lo+2,hi-3})box(x,1,start-1,x+1,2,start-1,"air");
        box(lo+2,1,back-1,hi-2,Math.max(3,top-2),back-1,"white_concrete");
        p.note("Киноэкран");
        if(s.interior){
            counter(lo+3,0,front+2);
            for(int z=start+1;z<back-3;z+=2){
                int up=Math.clamp((back-z-4)/4,0,Math.max(0,top-4));
                if(up>0)box(lo+4,1,z-1,hi-4,up,z,base);
                for(int x=lo+4;x<=hi-4;x++){
                    if(Math.abs(x-m)<2)continue;
                    at(x,up+1,z,"crimson_stairs[facing=north]");p.note("Кресла");
                }
                at(lo+1,1,z,glow);at(hi-1,1,z,glow);
            }
        }
        if(s.signs)for(int x=lo+3;x<hi-2;x+=6)if(Math.abs(x-m)>7){
            box(x-2,2,front-1,x+2,7,front-1,base);
            box(x-1,3,front-2,x+1,6,front-2,COLORS[rng.nextInt(7)]);at(x,5,front-2,glow);
        }
        for(int x=lo+2;x<hi;x+=5)box(x,top+1,start,x+2,top+1,back-2,"blue_stained_glass");
    }

    private void finish(){
        int z=face(m,n-1)-2;
        // Roof plant and fan banks sit inside the parapet, clear of the skylight.
        if(w>=29&&d>=23)for(int x=lo+inset(n-1)+2;x+2<m-1;x+=5){
            box(x,top+1,back-4,x+2,top+1,back-2,base);
            box(x,top+2,back-4,x+2,top+2,back-2,"smooth_stone_slab");
            at(x+1,top+2,back-3,"daylight_detector");
            at(x+3,top+1,back-3,"polished_andesite_slab");
        }
        switch(id){
            case 45,46,47,49,59,63,64,65->{
                String title=switch(id){
                    case 45->"KINO";case 46->"MALL";case 47->"SHOP";case 49->"HALL";
                    case 59->"HOTEL";case 63->"CAFE";case 64->"FOOD";default->"SPORT";
                };
                int b=Math.max(4,top-5);
                sign(title,m,b,(id==64||id==65)?0:z,accent,glow);
                if(s.signs)for(int x:new int[]{m-4,m+4})box(x,b,(id==64||id==65)?1:z+1,x,Math.max(b,top),z+2,base);
                if(id==64||id==65){
                    for(int i:new int[]{-1,1})box(m+i*6,1,1,m+i*7,b+5,2,accent);
                    box(m-7,b+5,1,m+7,b+6,2,accent);
                }
                if(id==63||id==64){
                    for(int i:new int[]{-1,1}){
                        int x=m+i*(m-3);
                        if(s.benches){
                            at(x,1,2,"stripped_oak_wood");
                            at(x-1,1,2,"spruce_stairs[facing=west]");
                            at(x+1,1,2,"spruce_stairs[facing=east]");
                        }
                        if(s.canopy){
                            box(x,1,3,x,3,3,"dark_oak_fence");
                            for(int t=-2;t<=2;t++)box(x+t,4,1,x+t,4,4,t%2==0?accent:trim);
                        }
                    }
                }
            }
            case 48,57->{
                for(int i=0;i<3;i++){
                    int x=lo+2+i*3;
                    box(x,1,2,x,9,2,"end_rod");box(x+1,7,2,x+2,9,2,i==0?accent:i==1?trim:base);
                }
                if(id==48)box(lo,top,front-2,hi,top+1,front,trim);
            }
            case 50->{
                for(int x=lo+3;x<hi-4;x+=7)for(int a=face(m,n-1)+3;a<back-6;a+=7){
                    box(x-1,top+1,a-1,x+2,top+1,a+2,"moss_block");
                    box(x,top+2,a,x+1,top+2,a+1,"flowering_azalea_leaves[persistent=true]");
                    at(x,top+3,a,"azalea_leaves[persistent=true]");
                    at(x+1,top+1,a-2,"oak_stairs[facing=north]");
                }
            }
            case 51,55->{
                int x=id==55?hi-4:m;
                box(x-2,top+1,back-6,x+2,top+4,back-2,base);
                box(x-1,top+5,back-5,x+1,top+6,back-3,trim);
                box(x,top+7,back-4,x,top+12,back-4,"iron_bars");
                if(s.lights)at(x,top+13,back-4,"redstone_torch");
                if(id==55)sign(w>=25?"POLICE":"P",m,Math.max(4,top-5),z,accent,glow);
            }
            case 52->{
                for(int x=lo+2;x<=hi-2;x+=4)if(Math.abs(x-m)>3){
                    int a=face(x,0)-2;
                    box(x,1,a,x,4,a,trim);at(x,1,a,base);at(x,3,a-1,glow);
                }
                for(int x=lo;x<=hi;x++)box(x,4,face(x,0)-2,x,4,face(x,0),trim);
            }
            case 53->{
                for(int k=0;k<4;k++){
                    int half=Math.max(1,w/6-k);
                    box(m-half,top+1+k,d/2-half,m+half,top+1+k,d/2+half,glass);
                    box(m,top+1+k,d/2-half,m,top+1+k,d/2+half,trim);
                }
            }
            case 54->{
                if(front==9&&n>1){
                    int x=m-8;
                    for(int k=0;k<4;k++){
                        box(x-2,1,3+k,x+2,k+1,3+k,trim);
                        box(x-2,k+1,3+k,x+2,k+1,3+k,"quartz_stairs[facing=south]");
                        for(int i:new int[]{-3,3})box(x+i,1,3+k,x+i,k+2,3+k,base);
                    }
                    box(x-3,4,7,x+3,4,9,trim);
                    entrance(x,9,4);
                }
            }
            case 56->{
                if(s.signs){
                    int y=Math.max(4,top-5);
                    box(m-3,y,z,m+3,y+6,z,trim);
                    box(m-2,y+2,z,m+2,y+4,z,accent);box(m-1,y+1,z,m+1,y+5,z,accent);
                }
            }
        }
    }
}
