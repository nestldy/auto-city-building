package ru.gorod;

/** The main room has a clear central aisle. Upper floors are accessed from the side lobby. */
final class Halls {
    final Civic c;
    final Settings s;
    final Plan p;
    final int m,front,back;
    Halls(Civic c,Settings s){
        this.c=c;this.s=s;p=c.p;m=c.m;front=c.front(m,0);back=c.back(0);
    }
    void build(){
        boolean theatre=c.id==32;
        boolean gallery=c.n>=(theatre?2:3)&&back-front>=12;
        if(theatre)opera(gallery);else chamber(gallery);
        for(int f=gallery?2:1;f<c.n;f++)offices(f,theatre);
    }
    void opera(boolean gallery){
        int high=gallery?7:3;
        int pad=gallery?c.inset(1):0,half=Math.max(3,m-pad-5);
        int start=Math.max(front+3,gallery?c.front(m,1)+2:0);
        int stage=back-Math.clamp((back-start)/4,2,7);
        int width=Math.max(2,half*3/4);
        if(gallery){
            p.fill(m-half,4,start,m+half,4,back-2,"air");
            for(int side:new int[]{-1,1}){
                int edge=m+side*(half+1);
                p.fill(edge,4,start,edge,4,back-2,"stripped_dark_oak_wood");
                p.fill(edge,5,start,edge,5,back-2,"red_stained_glass_pane[north=true,south=true]");
                for(int z=start+1;z<stage-1;z+=3){
                    p.set(edge+side,5,z,"crimson_stairs[facing="+(side<0?"west":"east")+"]");
                    p.set(edge,4,z,"gold_block");
                    if(s.lights)p.set(edge,3,z,"ochre_froglight");
                }
            }
            p.fill(m-half-1,5,start-1,m+half+1,5,start-1,"red_stained_glass_pane[east=true,west=true]");
            p.note("Бельэтаж");
        }
        p.fill(m-width,1,stage,m+width,1,back-1,"dark_oak_planks");
        p.fill(m-width,2,back-1,m+width,high,back-1,"red_wool");
        for(int i=-width;i<=width;i++){
            if(gallery&&i%3==0)p.fill(m+i,2,back-2,m+i,high-1,back-2,"red_concrete");
            if(gallery&&s.lights&&i%3==0)p.set(m+i,high,stage-1,"ochre_froglight");
            if(gallery)p.set(m+i,high-1,stage,Math.abs(i)%3==1?"red_wool":"red_concrete");
        }
        for(int side:new int[]{-1,1}){
            int x=m+side*width;
            p.fill(x,1,stage,x,high,stage,"quartz_pillar");
            p.fill(x-side,2,stage,x-side,high,stage,"red_wool");
            if(gallery&&width>=5){
                p.fill(x-2*side,2,stage+1,x-2*side,high-1,stage+1,"red_concrete");
                p.set(x-side,3,stage,"gold_block");
            }
            p.set(x,high,stage,"gold_block");
            p.set(x-side,1,stage-1,"dark_oak_stairs[facing=south]");
        }
        p.fill(m-width+1,high,stage,m+width-1,high,stage,"gilded_blackstone");
        p.note("Сцена и кулисы");
        int rows=Math.max(0,(stage-start-1)/2);
        int rise=gallery?Math.min(3,rows/2):0;
        for(int z=start;z<stage-1;z++){
            int y=Math.min(rise,Math.min(z-start,Math.max(0,(stage-z-2)/4)));
            int prev=Math.min(rise,Math.min(z-start-1,Math.max(0,(stage-z-1)/4)));
            int next=Math.min(rise,Math.min(z-start+1,Math.max(0,(stage-z-3)/4)));
            for(int u=-half+1;u<half;u++){
                boolean aisle=Math.abs(u)<=1||Math.abs(u)==half*2/3&&half>10;
                if(y>0)p.fill(m+u,1,z,m+u,y,z,"dark_oak_planks");
                if(aisle)p.set(m+u,y,z,y>0&&prev<y?"dark_oak_stairs[facing=south]":y>0&&next<y?"dark_oak_stairs[facing=north]":"red_concrete");
                else if(z>start&&((stage-z)&1)==1){
                    p.set(m+u,y+1,z,"crimson_stairs[facing=north]");p.note("Кресла партера");
                }
            }
        }
        if(gallery&&s.lights)for(int z=start+2;z<stage-1;z+=6)for(int i=-half+2;i<=half-2;i+=5)
            p.set(m+i,8,z,"ochre_froglight");
    }
    void chamber(boolean gallery){
        int rear=back-2;
        int width=Math.min(8,m-5);
        int half=m-(gallery?c.inset(1):0)-5;
        int start=front+3;
        if(gallery){
            p.fill(m-half,4,start,m+half,4,rear,"air");
            for(int side:new int[]{-1,1}){
                int edge=m+side*(half+1);
                p.fill(edge,4,start,edge,4,rear,"dark_oak_planks");
                p.fill(edge,5,start,edge,5,rear,"light_gray_stained_glass_pane[north=true,south=true]");
                for(int z=start+1;z<rear;z+=3){
                    p.set(edge+side,5,z,"crimson_stairs[facing="+(side<0?"west":"east")+"]");
                    if(s.lights)p.set(edge,3,z,"ochre_froglight");
                }
            }
            for(int z:new int[]{start-1,rear+1})
                p.fill(m-half-1,5,z,m+half+1,5,z,"light_gray_stained_glass_pane[east=true,west=true]");
            p.note("Галерея для гостей");
        }
        if(s.lights){
            for(int z=start;z<=rear;z+=5)for(int dx=0;dx<half;dx+=5)
                for(int side:new int[]{-1,1})p.set(m+dx*side,gallery?8:4,z,"ochre_froglight");
            for(int dx=-width+1;dx<width;dx+=4)p.set(m+dx,4,back-1,"ochre_froglight");
        }
        p.fill(m-width,1,rear,m+width,1,back-1,"dark_oak_planks");
        p.fill(m-1,1,rear-1,m+1,1,rear-1,"dark_oak_stairs[facing=south]");
        for(int i=-width+1;i<width;i+=2){
            p.set(m+i,2,back-1,"crimson_stairs[facing=south]");
            p.set(m+i,2,rear,"dark_oak_slab[type=top]");
        }
        p.fill(m-1,1,rear-2,m+1,1,rear-2,"stripped_dark_oak_wood");
        p.set(m,2,rear-2,"lectern[facing=south]");
        p.set(m,2,back-1,"chiseled_quartz_block");p.set(m,3,back-1,"gold_block");
        p.note("Президиум и трибуна");
        int max=Math.min(m-4,rear-front-3);
        for(int rad=4;rad<=max;rad+=3){
            for(int u=-rad;u<=rad;u++){
                if(Math.abs(u)<=1||Math.abs(u)>rad-1||rad>10&&Math.abs(u)==rad*2/3)continue;
                int dz=(int)Math.round(Math.sqrt(rad*rad-u*u)),z=rear-1-dz;
                String dir=Math.abs(u)>dz?(u>0?"east":"west"):"north";
                p.set(m+u,1,z,"crimson_stairs[facing="+dir+"]");
                p.set(m+u,1,z+1,"dark_oak_slab[type=top]");
                p.note("Места делегатов");
            }
        }
        p.fill(m-1,0,front+1,m+1,0,rear-3,"red_concrete");
        for(int side:new int[]{-1,1}){
            int x=m+side*(m-4);
            for(int z=front+4;z<back-2;z+=5){
                p.set(x,1,z,"stripped_spruce_wood");p.set(x,2,z,Garden.BUSH);
            }
            p.fill(m+side*(width+1),1,rear,m+side*(width+1),3,rear,"quartz_pillar");
        }
    }
    void offices(int f,boolean theatre){
        int y=f*4,start=c.front(m,f)+4,end=c.back(f)-1;
        int extent=m-c.inset(f)-2;
        if(end-start<3||extent<5)return;
        int n=Math.max(1,(end-start)/8);
        for(int j=0;j<n;j++)for(int side:new int[]{-1,1}){
            int z=start+(end-start)*j/n,k=start+(end-start)*(j+1)/n;
            int wall=m+side*2,mid=(z+k)/2;
            p.fill(wall,y+1,z,m+side*extent,y+3,z,"smooth_quartz");
            p.fill(wall,y+1,z,wall,y+3,k,"smooth_quartz");
            for(int i=z+1;i<k;i++)if(i!=mid)p.set(wall,y+2,i,"gray_stained_glass");
            for(int h=1;h<=2;h++)p.set(wall,y+h,mid,"dark_oak_door[facing="+(side<0?"east":"west")+",half="+(h==1?"lower":"upper")+"]");
            int desk=m+side*((extent+3)/2);
            boolean meeting=(j+f+(side>0?1:0))%2==0&&extent>=9&&k-z>=6;
            if(meeting){
                p.fill(desk,y+1,z+2,desk,y+1,k-2,"stripped_spruce_wood");
                for(int i=z+2;i<=k-2;i+=2)for(int dx:new int[]{-1,1})p.set(desk+dx,y+1,i,"dark_oak_stairs[facing="+(dx<0?"west":"east")+"]");
                p.note(theatre?"Репетиционные":"Переговорные");
            }else{
                p.fill(desk,y+1,z+1,m+side*(extent-1),y+1,z+1,"spruce_planks");
                p.set(desk,y+1,z+2,"dark_oak_stairs[facing=south]");
                p.set(desk,y+2,z+1,theatre?"note_block":"black_stained_glass_pane[east=true,west=true]");
                p.note(theatre?"Гримёрные":"Кабинеты");
            }
            p.fill(m+side*extent,y+1,k-1,m+side*extent,y+2,k-1,"bookshelf");
            if(s.lights)p.set(desk,y+4,mid,"ochre_froglight");
        }
    }
}
