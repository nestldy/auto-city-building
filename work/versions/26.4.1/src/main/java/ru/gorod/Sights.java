package ru.gorod;

final class Sights extends Spaces {
    final String light,copper="waxed_cut_copper",gold="gold_block",stone="smooth_sandstone",green="oxidized_copper";
    int size;
    Sights(Plan p,Settings s){super(p,s);size=Math.min(m,n);light=s.fixtures?"sea_lantern":white;}
    void disc(int x,int y,int z,int r,String fill,String rim){
        for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
            int k=(int)Math.round(Math.hypot(i,j));
            if(k<=r&&fill!=null||k==r)at(x+i,y,z+j,k==r?rim:fill);
        }
    }
    void build(){
        p.note(Catalog.SPACES[id].name());
        int used=switch(id){
            case 28->clock();case 29->tower();case 30->arch();case 31->wheel(m,n,m-3);
            case 32->beacon();case 33->memorial();case 34->pyramid();default->pagoda();
        };
        if(id!=31&&id!=34&&id!=30)forecourt(used);
        else if(id!=34&&n>=12){
            for(int sign:new int[]{-1,1})for(int v:new int[]{-1,1}){
                int x=m+sign*(m-4),z=n+v*(n-4);
                if(s.trees)Garden.tree(p,x,z,2,4);
                if(s.benches)Garden.bench(p,x-sign*4,z,v>0?2:0);
            }
        }
        if(s.detail>0&&n>=used+11&&id!=34){
            for(int side:new int[]{-1,1}){
                int x=m+side*(m-5);
                Garden.kiosk(p,x,5,accent,"white_wool",true);p.note("Сувенирные киоски");
            }
        }
    }
    void forecourt(int used){
        for(int u:new int[]{-1,1})for(int v:new int[]{-1,1}){
            int x=m+u*(m-4),z=n+v*(n-4);
            if(Math.min(m,n)-4>used){
                if(s.beds)for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++){
                    at(x+a,0,z+b,MOSS);
                    if(Math.abs(a)+Math.abs(b)==3)at(x+a,1,z+b,FLOWER);
                }
                if(s.trees&&!(s.detail>0&&v<0&&n>=used+11))Garden.tree(p,x,z,id==35?4:species(x,z),5);
                if(s.benches)Garden.bench(p,x-4*u,z,v==1?2:0);
            }
            if(m>=used+11&&s.detail>0){
                int X=m+u*(m-5),Z=n+v*5;
                disc(X,0,Z,3,"cyan_concrete",white);disc(X,1,Z,2,glass,glass);box(X,1,Z,X,3,Z,glass);
                p.note("Малые фонтаны");
            }
        }
    }
    int clock(){
        int r=Math.clamp(size/4,3,7),h=19+size;
        for(int y=1;y<=h;y++){
            int a=r+(y<4||y%8==0?1:0);
            for(int u=-a;u<=a;u++)for(int v=-a;v<=a;v++){
                if(Math.max(Math.abs(u),Math.abs(v))!=a)continue;
                int t=Math.min(Math.abs(u),Math.abs(v));
                at(m+u,y,n+v,a>r?stone:t==r?"quartz_pillar":t%3==0&&y%8>=2&&y%8<=6?glass:"bricks");
            }
        }
        box(m-1,1,n-r-1,m+1,4,n-r,"air");box(m,1,n+r-1,m,h-1,n+r-1,"ladder[facing=north]");
        for(int k=0;k<4;k++){
            for(int u=-r;u<=r;u++)for(int v=-r;v<=r;v++){
                int dist=(int)Math.round(Math.hypot(u,v));
                String b=dist>r?"bricks":dist==r?gold:u==0&&v>=0||v==0&&u>=0&&u<r-1?dark:light;
                at(m+Plan.rx(u,r,k),h+v+r,n+Plan.rz(u,r,k),b);
            }
        }
        int base=h+2*r+1;
        for(int i=0;i<2*(r+2);i++){
            int a=r+1-i/2;
            box(m-a,base+i,n-a,m+a,base+i,n+a,i==0?stone:green);
        }
        box(m,base+r*2+4,n,m,base+r*2+7,n,gold);
        p.note("Часы",4);return r+1;
    }
    int tower(){
        int h=Math.min(90,22+size*2),r=Math.min(11,size-4);
        for(int i=1;i<=h;i++){
            int a=Math.max(2,r-2-i*(r-3)/h);
            disc(m,i,n,a,bw(),i%8==0?white:bw());
        }
        int levels=s.detail==0?1:size>=20?3:2;
        for(int j=0;j<levels;j++){
            int k=h+j*6,a=r-j*2;
            for(int y=0;y<=5;y++)disc(m,k+y,n,a-(y==0?1:0),dark,y==0||y==5?white:y==1?light:glass);
        }
        int top=h+levels*6;
        for(int j=0;j<24;j++)disc(m,top+j,n,j<5?2:j<13?1:0,j%6<3?white:"red_concrete",j%6<3?white:"red_concrete");
        at(m,top+24,n,light);p.note("Смотровые галереи",levels);return r;
    }
    String bw(){return "light_gray_concrete";}
    int arch(){
        int r=Math.min(10,Math.max(4,m/3)),a=Math.min(m-2,r+Math.max(4,m/3)),h=2*r+3;
        for(int x=-a;x<=a;x++)for(int y=1;y<=h+r+2;y++){
            int u=Math.abs(x);
            double distance=Math.hypot(u,Math.max(0,y-h));
            if(distance<r)continue;
            String b=distance<r+1||y<3||y%7==0?white:stone;
            box(m+x,y,n-3,m+x,y,n+3,b);
            for(int v:new int[]{-1,1})if(u==a-1||u==r+1||distance<r+1)
                at(m+x,y,n+4*v,distance<r+1?white:"quartz_pillar");
        }
        for(int j=0;j<5;j++)box(m-a-1,h+r+3+j,n-4,m+a+1,h+r+3+j,n+4,j%3==0?white:j==2?gold:stone);
        if(s.detail>0)for(int side:new int[]{-1,1})for(int u=-a;u<=a;u+=3)
            at(m+u,h+r+8,n+side*4,"chiseled_quartz_block");
        p.note("Колонны",4);return 5;
    }
    int wheel(int X,int Z,int rad){
        int r=Math.min(35,rad),y=r+5;
        int pods=r<13?8:r<20?12:r<28?16:24;
        box(X-r,1,Z-3,X+r,1,Z+3,edge);box(X-2,1,Z-4,X+2,1,Z+4,white);
        for(int v:new int[]{-2,2})for(int a:new int[]{-1,1})for(int j=2;j<=y;j++){
            int x=X+a*(y-j)*r/(2*y);
            box(x-1,j,Z+v,x+1,j,Z+v,"blue_concrete");
        }
        int samples=r*12;
        for(int k=0;k<samples;k++){
            double angle=2*Math.PI*k/samples;
            int x=X+(int)Math.round(Math.cos(angle)*r),h=y+(int)Math.round(Math.sin(angle)*r);
            for(int v:new int[]{-1,1})at(x,h,Z+v,k%9==0?light:white);
        }
        for(int k=0;k<pods;k++){
            double angle=2*Math.PI*k/pods;
            for(int j=0;j<=2*r;j++){
                int x=X+(int)Math.round(Math.cos(angle)*j*.5),h=y+(int)Math.round(Math.sin(angle)*j*.5);
                at(x,h,Z,j%6==0?light:"iron_block");
            }
            int x=X+(int)Math.round(Math.cos(angle)*r),h=y+(int)Math.round(Math.sin(angle)*r);
            String c=Yard.COLOR[Math.floorMod(k+s.seed,Yard.COLOR.length)];
            box(x-1,h,Z-1,x+1,h,Z+1,c);
            box(x-1,h-2,Z-1,x+1,h-1,Z+1,glass);
            box(x-1,h-3,Z-1,x+1,h-3,Z+1,c);
        }
        box(X-1,y-1,Z-3,X+1,y+1,Z+3,accent);at(X,y,Z-4,light);at(X,y,Z+4,light);
        p.note("Кабинки",pods);return 5;
    }
    int beacon(){
        int h=15+size,r=Math.max(4,size/3);
        for(int j=1;j<=h;j++){
            int k=Math.max(3,r-j*(r-2)/h);
            disc(m,j,n,k,null,j%9<5?"red_concrete":white);
            if(j%6==0)at(m,j,n-k,glass);
        }
        disc(m,h+1,n,5,dark,dark);disc(m,h+2,n,5,null,"iron_bars[north=true,south=true,east=true,west=true]");
        for(int j=2;j<=6;j++)disc(m,h+j,n,3,light,glass);
        for(int j=0;j<=4;j++)disc(m,h+7+j,n,4-j,dark,dark);
        box(m,1,n-r-1,m,3,n-r+1,"air");p.note("Фонарь");return r;
    }
    int memorial(){
        int r=Math.min(9,size/2);
        for(int i=1;i<=4;i++)box(m-r+i-1,i,n-r+i-1,m+r-i+1,i,n+r-i+1,i==4?dark:edge);
        int height=13+size;
        for(int y=5;y<height;y++){
            int k=(height-y)*3/height;
            box(m-k,y,n-k,m+k,y,n+k,y%7==0?gold:stone);
        }
        at(m,height,n,gold);box(m-1,5,n-4,m+1,5,n-3,"red_concrete");at(m,6,n-3,"shroomlight");
        for(int a:new int[]{-1,1})for(int j=-r;j<=r;j+=3){
            at(m+a*(r+1),1,n+j,FLOWER);at(m+a*(r+1),1,n+j+1,BUSH);
        }
        p.note("Вечный огонь");return r+1;
    }
    int pyramid(){
        int r=Math.min(23,size-5);
        for(int j=0;j<r;j++){
            int a=r-j;
            for(int u=-a;u<=a;u++)for(int v:new int[]{a,-a}){
                String b=Math.abs(u)==a||Math.floorMod(u+j,6)==0?white:glass;
                at(m+u,j+1,n+v,b);at(m+v,j+1,n+u,b);
            }
        }
        at(m,r+1,n,light);box(m-1,1,n-r,m+1,3,n-r+3,"air");
        for(int a:new int[]{-1,1}){
            box(m+a*(r+2),0,n-r,m+a*(m-1),0,n+r,"cyan_terracotta");
            box(m+a*(r+2),1,n-r,m+a*(m-1),1,n+r,glass);
        }
        p.note("Зеркальные бассейны",2);return r;
    }
    int pagoda(){
        int r=Math.min(13,size-3),levels=Math.clamp(size/4+1,3,7);
        for(int j=0;j<levels;j++){
            int a=r-j,y=j*8+1,k=Math.max(2,a-3);
            box(m-k,y,n-k,m+k,y,n+k,"dark_oak_planks");
            for(int u=-k;u<=k;u++)for(int v:new int[]{-k,k}){
                String b=u%3==0||Math.abs(u)==k?"red_concrete":stone;
                box(m+u,y+1,n+v,m+u,y+4,n+v,b);box(m+v,y+1,n+u,m+v,y+4,n+u,b);
            }
            for(int u=-a;u<=a;u++)for(int v=-a;v<=a;v++){
                int e=Math.max(Math.abs(u),Math.abs(v)),height=y+5+(a-e)*3/a+(Math.abs(u*v)>=(a-1)*a?1:0);
                at(m+u,height,n+v,e==a?green:roof);
                if(Math.abs(u*v)==a*a)at(m+u,height-1,n+v,light);
            }
        }
        box(m,8*levels+2,n,m,8*levels+7,n,gold);
        box(m-1,2,n-r+3,m+1,4,n-r+3,"air");p.note("Ярусы",levels);return r;
    }
    void amusement(){
        int a=Math.min(19,m-3);
        wheel(m,d-7,a);
        new Yard(p,s).activity(1,1,w-2,d-14,37);
        box(m-4,1,1,m-4,6,1,"red_concrete");box(m+4,1,1,m+4,6,1,"red_concrete");
        for(int i=-4;i<=4;i++)at(m+i,8-Math.abs(i)/2,1,i%2==0?light:accent);
        p.note("Входная арка");
    }
    void pools(){
        int gap=s.gx()==0?3:s.gx(),gz=s.gz()==0?3:s.gz();
        int a=w>=55&&w>=46+gap?2:1,b=d>=57&&d>=46+gz?2:1;
        int W=(w-(a-1)*gap)/a,D=(d-(b-1)*gz)/b;
        W-=1-W%2;D-=1-D%2;
        for(int i=0;i<a;i++)for(int j=0;j<b;j++){
            Settings q=s.copy();q.width=W;q.depth=D;
            Plan child=new Plan();new Sights(child,q).pool();
            p.paste(child,(w-W*a-gap*(a-1))/2+i*(W+gap),0,(d-D*b-gz*(b-1))/2+j*(D+gz),0);
            p.note("Чаши бассейна");
        }
    }
    void pool(){
        int r=Math.max(4,m-6),a=Math.max(5,n-6);
        box(m-r-1,0,n-a-1,m+r+1,0,n+a+1,white);
        box(m-r,0,n-a,m+r,0,n+a,"cyan_concrete");
        box(m-r,1,n-a,m+r,1,n+a,glass);
        for(int i=-r+2;i<r;i+=4){
            for(int j=-a;j<=a;j++){
                at(m+i,0,n+j,"blue_concrete");
                if(i+2<r)at(m+i+2,1,n+j,j%3==0?"red_concrete":white);
            }
            at(m+i,1,n-a-1,white);at(m+i,2,n-a-1,"blue_concrete");p.note("Дорожки бассейна");
        }
        if(d>=31){
            box(m-1,1,n+a+2,m+1,6,n+a+3,white);
            for(int i:new int[]{3,6})box(m-1,i,n+a-2,m+1,i,n+a+1,accent);
            box(m,1,n+a+4,m,6,n+a+4,"ladder[facing=south]");p.note("Вышка для прыжков");
        }
        if(s.benches)for(int side:new int[]{-1,1})for(int j=4;j<d-4;j+=s.gx()==0?6:5+s.gx()){
            int x=m+side*(r+4);
            box(x,1,j-1,x,1,j+1,"smooth_quartz_slab");at(x,1,j+1,"smooth_quartz_stairs[facing=south]");p.note("Лежаки");
            if(s.detail>0&&j+3<d-2)Garden.table(p,x,j+3,Yard.COLOR[(j/3)%7]);
        }
    }
    void wind(){
        int dx=s.gx()==0?21:19+s.gx(),dz=s.gz()==0?19:10+s.gz();
        int countX=s.gx()==0?w/21:Math.max(1,(w+dx-19)/dx),countZ=s.gz()==0?d/19:Math.max(1,(d+dz-10)/dz);
        for(int i=0;i<countX;i++)for(int j=0;j<countZ;j++){
            int x=s.gx()==0?(2*i+1)*w/(2*countX):(w-1-(countX-1)*dx)/2+i*dx;
            int z=s.gz()==0?(2*j+1)*d/(2*countZ):(d-10-(countZ-1)*dz)/2+3+j*dz,h=19+(i+j)%3*3;
            box(x-1,1,z-1,x+1,4,z+1,white);box(x,4,z,x,h,z,white);
            box(x-1,h-1,z-2,x+1,h+1,z+2,white);
            at(x,h,z-3,accent);
            for(int k=0;k<3;k++){
                double angle=(i*2+j+s.seed%17)*.2+2*k*Math.PI/3;
                for(int l=1;l<19;l++){
                    int u=x+(int)Math.round(Math.cos(angle)*l/2),y=h+(int)Math.round(Math.sin(angle)*l/2);
                    at(u,y,z-3,l>=16?"red_concrete":white);
                    if(l<11)at(u,y,z-2,white);
                }
            }
            p.note("Ветрогенераторы");
            if(s.detail>0)for(int u:new int[]{-5,5}){
                for(int k=0;k<5;k++){
                    box(x+u-3,1+k/2,z+2+k,x+u+3,1+k/2,z+2+k,"blue_stained_glass");
                    at(x+u,1,z+k+2,dark);
                }
                p.note("Солнечные батареи");
            }
        }
    }
}
