package ru.gorod;

/** Purpose-specific public halls, entrances, roof structures and emblems. */
final class Institutions extends Civic {
    static final String GOLD="gold_block",PILLAR="quartz_pillar", COPPER="waxed_cut_copper",MARBLE="chiseled_quartz_block";
    Institutions(Plan p,Settings s){super(p,s);}
    @Override void entrance(int z){
        super.entrance(z);
        if(id==26||id==27||id==28||id==30||id==35){
            for(int x=2;x<w-2;x++){
                int f=front(x,0);
                if(Math.abs(x-m)<4)continue;
                if(id==28||id==27)box(x,3,f-1,x,4,f-1,accent);
                if(id==26||id==30||id==35){
                    int stride=id==26?4:id==30?3:6;
                    if(x%stride==2){
                        for(int j=0;j<n;j++){
                            if(x<=inset(j)||x>=w-1-inset(j))continue;
                            box(x,4*j+1,front(x,j)-1,x,4*j+4,front(x,j)-1,j%3==0?accent:trim);
                        }
                    }
                }
            }
        }
        if(id==32||id==31){
            for(int x=-3;x<=3;x++)for(int j=0;j<z;j++)at(m+x,0,j,Math.abs(x)==3?GOLD:id==32?"red_wool":"pink_wool");
        }
        if(id==34){
            for(int x=2;x<w-2;x++)if(Math.abs(x-m)>3){
                int f=front(x,0);
                box(x,1,f,x,3,f,x%5==1?accent:glass);
                if(x%3==1)at(x,1,f-1,Garden.FLOWER);
            }
        }
    }
    void dome(int radius,int z,String material){
        for(int i=0;i<=radius;i++){
            int rr=(int)Math.round(Math.sqrt(radius*radius-i*i));
            for(int u=-rr;u<=rr;u++)for(int v=-rr;v<=rr;v++){
                int dist=(int)Math.round(Math.hypot(u,v));
                if(dist>rr)continue;
                boolean seam=u==0||v==0||Math.abs(u)==Math.abs(v);
                if(i==0||dist>=rr-1||i==radius||u*u+v*v+(i+1)*(i+1)>radius*radius)
                    at(m+u,top+1+i,z+v,i==0?trim:seam?accent:material);
            }
        }
        p.note("Купол");
    }
    @Override void roofline(){
        int front=front(m,n-1),b=back(n-1),z=(b+front)/2,r=Math.min(Math.min(m-inset(n-1)-2,(b-front)/2),13);
        switch(id){
            case 24,33->{
                dome(r,z,id==24?"oxidized_copper":"blue_stained_glass");
                if(id==24){
                    box(m-1,top+r+2,z-1,m+1,top+r+3,z+1,PILLAR);box(m,top+r+4,z,m,top+r+7,z,GOLD);
                    if(w>=41)for(int side:new int[]{-1,1}){
                        int x=m+side*(m-6);
                        box(x-3,top+1,z-3,x+3,top+3,z+3,trim);box(x-2,top+4,z-2,x+2,top+5,z+2,accent);
                        p.note("Боковые павильоны");
                    }
                }else{
                    for(int i=-2;i<=2;i++)box(m+i,top+r+1,z,m+i,top+r+1,z+2,darkPane());
                    box(m,top+r+2,z-4,m,top+r+2,z+2,trim);at(m,top+r+2,z-5,light);
                    p.note("Телескоп");
                }
            }
            case 25,29,30,31,32->{
                int half=Math.max(4,m-inset(n-1)-2);
                for(int i=0;i<=Math.min(4,(b-front)/2);i++){
                    int k=half-i;
                    box(m-k,top+1+i,front+i,m+k,top+1+i,b-i,id==31?"red_terracotta":roof);
                }
                if(id==32){
                    box(m-5,top+5,z-3,m+5,top+8,z+3,wall);box(m-6,top+9,z-4,m+6,top+9,z+4,accent);
                    p.note("Сценическая башня");
                }
                if(id==30)for(int i=-1;i<=1;i++)box(m+i*3-1,top+6,z-1,m+i*3+1,top+6,z+1,glass);
            }
            case 26->{
                for(int i=0;i<4;i++)box(m-5+i,top+1+i,z-3,m+5-i,top+1+i,z+3,i%2==0?accent:wall);
                box(m,top+5,z,m,top+15,z,"iron_bars");at(m,top+16,z,light);p.note("Шпиль");
            }
            case 34,35->{
                for(int x=1+inset(n-1);x<w-inset(n-1)-1;x++){
                    int u=Math.floorMod(x-inset(n-1)-1,8);
                    int rise=id==34?1+(int)Math.round(Math.sqrt(16-(u-4)*(u-4))):1+u/2;
                    for(int j=front;j<=b;j++){
                        String a=u==0||j%6==0?trim:id==34?glass:u%2==0?accent:roof;
                        at(x,top+rise,j,a);
                        if(id==34)at(x,top,j,j%6==0?trim:glass);
                        if(j==front||j==b||id==35&&u==7)box(x,top+1,j,x,top+rise,j,glass);
                    }
                    if(u==4)p.note("Световые пролёты");
                }
            }
            default->super.roofline();
        }
    }
    String darkPane(){return "black_stained_glass";}
    @Override void identity(int z){
        if(id==24||id==26||id==29){
            int count=w>=33?2:1;
            for(int side:new int[]{-1,1})for(int i=0;i<count;i++){
                int x=m+side*(7+i*4),h=8+i*2;
                box(x,1,1,x,h,1,"iron_bars");
                for(int j=0;j<3;j++)box(x-side,h-j,1,x-side*3,h-j,1,j==0?white():j==1?accent:GOLD);
                at(x,h+1,1,GOLD);p.note("Флагштоки");
            }
            if(id==26){box(m-3,4,z-2,m+3,4,z-1,trim);for(int i=-3;i<=3;i++)box(m+i,5,z-2,m+i,7-Math.abs(i)/2,z-2,accent);}
            return;
        }
        if(id==25){
            int y=Math.min(top,12)+4;box(m-3,y-2,0,m+3,y-2,2,trim);
            box(m,y-1,0,m,y+6,0,GOLD);box(m-4,y+4,0,m+4,y+4,0,GOLD);
            for(int u:new int[]{-3,3}){
                box(m+u,y+1,0,m+u,y+3,0,"iron_bars");
                box(m+u-1,y,0,m+u+1,y,0,GOLD);
            }
            p.note("Весы правосудия");return;
        }
        if(id==28||id==27){
            int q=z-2;
            box(m-5,4,q,m+5,10,q,accent);box(m-4,5,q,m+4,9,q,white());
            if(id==28){
                for(int i=-4;i<=4;i++)at(m+i,6+Math.abs(i)*3/4,q-1,accent);
            }else{
                for(int i=-3;i<=3;i+=3)box(m+i,5,q-1,m+i,8,q-1,accent);
                box(m-3,9,q-1,m+3,9,q-1,accent);
            }
            box(m-4,4,q+1,m+4,4,z,trim);p.note("Вывеска");return;
        }
        if(id==31||id==32){
            int j=Math.min(top,12)+2;
            for(int x:new int[]{-2,2})for(int a=-3;a<=3;a++)for(int b=-3;b<=3;b++)
                if(Math.round(Math.hypot(a,b))==3)at(m+x+a,j+2+b,0,id==31?GOLD:light);
            box(m-5,j-2,0,m+5,j-2,1,accent);p.note(id==31?"Обручальные кольца":"Эмблема театра");return;
        }
        for(int i=-4;i<=4;i++){
            int y=5+(int)Math.round(Math.sqrt(16-i*i));
            box(m+i,4,z-1,m+i,y,z-1,accent);
            at(m+i,y,z-2,light);
        }
        p.note("Портал");
    }
    String white(){return "smooth_quartz";}
    @Override void rooms(int f,int l,int r,int b){
        int y=f*4,z0=front(m,f)+2;
        for(int side:new int[]{-1,1}){
            int start=side<0?l+2:m+4,end=side<0?m-4:r-2;
            if(start>end)continue;
            switch(id){
                case 24,25,29,31,32,33->{
                    int seats=0;
                    for(int x=start;x<=end;x+=2)for(int z=z0;z<b-3;z+=3){
                        at(x,y+1,z,(id==31?"birch":id==32||id==24?"crimson":"dark_oak")+"_stairs[facing=north]");seats++;
                        if(id==24||id==25||id==29)at(x,y+1,z+1,"oak_slab[type=top]");
                    }
                    if(id==32){
                        box(start,y+1,b-2,end,y+3,b-1,"red_wool");
                        for(int x=start;x<=end;x+=2)at(x,y+3,b-3,light);
                    }else if(id==31){
                        box(start,y+1,b-2,end,y+1,b-2,trim);box(start,y+2,b-2,end,y+2,b-2,Garden.FLOWER);
                    }else if(id==33){
                        at(start,y+1,b-2,base);at(start,y+2,b-2,"amethyst_block");at(start,y+3,b-2,light);
                    }else box(start,y+1,b-2,end,y+1,b-2,"dark_oak_planks");
                    p.note("Места в зале",seats);
                }
                case 26,27,28->{
                    for(int z=z0;z<b-1;z+=5)for(int x=start;x<=end;x+=3){
                        at(x,y+1,z,"spruce_stairs[facing=north]");
                        box(x,y+1,z+1,x+1,y+1,z+1,trim);
                        at(x,y+2,z+1,id==28?"oak_planks":"black_stained_glass_pane[east=true,west=true]");
                        at(x+1,y+2,z+1,glass);p.note(id==27?"Окна приёма":id==28?"Стойки выдачи":"Рабочие места");
                    }
                }
                case 30->{
                    for(int x=start;x<=end;x+=3){
                        for(int z=z0;z<b-1;z++)if((z-z0)%7!=6)box(x,y+1,z,x,y+3,z,"bookshelf");
                        p.note("Ряды стеллажей");
                    }
                }
                case 34->{
                    for(int x=start;x<=end;x+=4)for(int z=z0;z<b-2;z+=4){
                        box(x,y+1,z,x+1,y+1,z+1,"moss_block");
                        at(x,y+2,z,"oak_log");box(x,y+3,z,x+1,y+3,z+1,Garden.BUSH);at(x+1,y+2,z+1,Garden.FLOWER);p.note("Клумбы");
                    }
                }
                case 35->{
                    for(int x=start;x<=end;x+=5)for(int z=z0;z<b-2;z+=4){
                        box(x,y+1,z,x+2,y+1,z+1,white());
                        at(x+1,y+2,z,Yard.COLOR[rng.nextInt(7)]);at(x+1,y+3,z,light);p.note("Стенды");
                    }
                }
            }
        }
    }
}