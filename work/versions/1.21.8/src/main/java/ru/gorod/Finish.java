package ru.gorod;

/** Exterior layers sit on the actual outline of each floor, including setbacks. */
final class Finish {
    static void civic(Civic c,Settings s){
        int w=c.w,d=c.d,h=c.top,m=c.m,k=s.service;
        Plan p=c.p;
        if(s.detail>0)for(int f=0;f<c.n;f++){
            int y=f*4,left=c.inset(f)+1,right=w-1-left;
            for(int x=left;x<=right;x++){
                int z=c.front(x,f)-1,t=Math.min(x-left,right-x);
                if(Math.abs(x-m)<4&&y<8)continue;
                if(c.classic()){
                    if(t%4==0){
                        free(p,x,y+1,z,c.trim);free(p,x,y+3,z,"chiseled_quartz_block");
                        free(p,x,y+2,z,"quartz_pillar");
                    }else{
                        free(p,x,y+1,z,"smooth_sandstone_slab[type=top]");
                        if(t%4==2)free(p,x,y+3,z,"smooth_quartz_slab[type=top]");
                    }
                    if(s.cornice!=1)free(p,x,y+4,z-1,t%2==0?c.trim:"smooth_quartz_slab[type=top]");
                    free(p,x,y+4,z,c.trim);
                }else if(c.id==9||c.id==10||c.id==6||c.id==7){
                    if(f==0&&s.canopy){
                        free(p,x,3,z,c.accent);free(p,x,3,z-1,t%2==0?c.accent:c.trim);
                    }else if(f!=0){
                        free(p,x,y+1,z,"dark_oak_slab[type=top]");
                        if(t%4==1)free(p,x,y+2,z,Garden.FLOWER);
                    }
                }else{
                    boolean fin=t%5==0||k==39&&t%4==0;
                    if(fin&&s.frame!=1){
                        for(int j=1;j<=4;j++)free(p,x,y+j,z,j==3&&s.detail==2&&f%3==1?c.light:f==0?c.base:c.trim);
                    }else if(s.cornice!=1){
                        free(p,x,y+4,z,f%3==1?c.accent:"smooth_stone_slab[type=top]");
                        if(f>0&&s.detail==2&&t%5==1)free(p,x,y+3,z,c.accent);
                    }
                    if(c.id==11&&s.balconies&&f>0){
                        free(p,x,y,z,c.trim);free(p,x,y,z-1,c.trim);
                        free(p,x,y+1,z-1,t%5==1?Garden.FLOWER:"light_blue_stained_glass_pane");
                    }
                }
                if(s.detail==2&&t%4!=0){
                    int b=c.back(f)+1;
                    free(p,x,y+4,b,c.classic()?c.trim:"smooth_stone_slab[type=top]");
                    if(f>0&&t%4==2)free(p,x,y+1,b,c.classic()?"smooth_quartz_slab[type=top]":c.accent);
                }
            }
        }
        if(k==36){
            for(int sign:new int[]{-1,1}){
                int center=m+sign*(w/3);
                for(int x=center-2;x<=center+2;x++){
                    int z=c.front(x,0)-1;
                    p.fill(x,4,z,x,h+2,z,c.wall);
                    p.fill(x,1,z-1,x,3,z-1,Math.abs(x-center)==2?c.accent:c.glass);
                    p.set(x,4,z-1,c.accent);
                    if(s.signs&&Math.abs(x-center)<2)p.fill(x,h,z-1,x,h+1,z-1,c.accent);
                }
            }
            p.fill(m-4,4,1,m+4,4,c.front(m,0)-1,c.accent);
            for(int x:new int[]{m-4,m+4})p.fill(x,1,1,x,4,1,c.accent);
            if(s.interior)for(int x=4;x<w-3;x+=7)for(int z=10;z<d-4;z+=6){
                p.fill(x-1,1,z,x+1,1,z,"spruce_stairs[facing=south]");
                p.fill(x-1,1,z-2,x+1,1,z-2,"birch_slab");
            }
        }else if(k==37){
            int z=d/2;
            for(int i=0;i<3;i++){
                int r=5-i;
                p.fill(m-r,h+1+i*3,z-2,m+r,h+2+i*3,z+2,c.glass);
                p.fill(m-r,h+3+i*3,z-2,m+r,h+3+i*3,z+2,c.accent);
                for(int x:new int[]{m-r,m+r})p.fill(x,h+1+i*3,z-2,x,h+3+i*3,z+2,c.trim);
            }
            p.fill(m,h+10,z,m,h+14,z,"iron_bars");p.set(m,h+15,z,c.light);
        }else if(k==38||k==41){
            int z0=c.front(m,0)-2;
            int range=Math.min(11,m-2);
            for(int x=-range;x<=range;x++){
                if(Math.abs(x)>=3&&(Math.abs(x)-3)%3==0){
                    p.fill(m+x,1,z0,m+x,h,z0,"quartz_pillar");
                    p.set(m+x,1,z0,c.base);p.set(m+x,h-1,z0,"chiseled_quartz_block");
                }
                int rise=(range-Math.abs(x))/2;
                p.fill(m+x,h,z0-1,m+x,h+rise,z0+1,c.trim);
                p.set(m+x,h+rise+1,z0-1,c.accent);
                if(rise>1)p.set(m+x,h+1,z0-2,"chiseled_sandstone");
            }
            int z=Math.min(d-6,d/2+2);
            if(k==38){
                p.fill(m-3,h+1,z-3,m+3,h+10,z+3,c.wall);
                for(int t:new int[]{-3,3})for(int u:new int[]{-3,3})p.fill(m+t,h+1,z+u,m+t,h+10,z+u,c.trim);
                p.fill(m-2,h+5,z-4,m+2,h+9,z-4,c.trim);
                p.fill(m,h+7,z-5,m,h+9,z-5,c.base);p.fill(m,h+7,z-5,m+1,h+7,z-5,c.base);
                for(int i=0;i<=4;i++)p.fill(m-4+i,h+11+2*i,z-4+i,m+4-i,h+12+2*i,z+4-i,c.roof);
                p.set(m,h+21,z,"gold_block");
            }else{
                int r=Math.min(9,Math.min(m-2,d-2-z));
                for(int x=-r;x<=r;x++)for(int u=-r;u<=r;u++){
                    int delta=r*r-x*x-u*u;if(delta<0)continue;
                    int y=h+5+(int)Math.sqrt(delta);
                    p.fill(m+x,h+1,z+u,m+x,y-1,z+u,c.roof);
                    p.set(m+x,y,z+u,x==0||u==0||Math.abs(x)==Math.abs(u)?c.accent:"oxidized_copper");
                }
                p.fill(m,h+6+r,z,m,h+8+r,z,c.accent);
            }
        }else if(k==39||k==40){
            int x=k==39?m:m+Math.min(8,m-4);
            for(int i=-3;i<=3;i++){
                p.fill(x+i,5,2,x+i,h+6,3,Math.abs(i)==3?c.trim:k==39?c.glass:c.accent);
                p.fill(x+i,h+1,1,x+i,h+6,1,k==39?c.trim:c.accent);
            }
            p.fill(x-3,4,1,x+3,4,c.front(x,0)-1,c.trim);
            p.fill(x-3,5,4,x+3,h+5,c.front(x,c.n-1),c.glass);
            if(s.signs&&k==39){
                p.fill(x-2,h+3,0,x+2,h+3,0,c.accent);p.fill(x,h+1,0,x,h+5,0,c.accent);
            }else if(s.signs){
                p.fill(x-2,h+1,0,x-2,h+5,0,c.light);
                p.fill(x-2,h+5,0,x+1,h+5,0,c.light);
                p.fill(x-2,h+3,0,x+1,h+3,0,c.light);p.set(x+1,h+4,0,c.light);
                if(w>=29)for(int u=2;u<=8;u++)p.fill(u,1,c.front(u,0)-1,u,3,c.front(u,0)-1,u==2||u==8||u==5?c.base:"iron_block");
            }
        }
    }
    private static void free(Plan p,int x,int y,int z,String id){if(p.get(x,y,z).equals("air"))p.set(x,y,z,id);}
    static void grounds(Spaces c){
        if(c.s.detail==0||c.id==20)return;
        // Repeat the entrance marker in the border, leaving paths and playing surfaces untouched.
        for(int x=0;x<c.w;x++)for(int z:new int[]{0,c.d-1}){
            int t=Math.abs(x-c.m);
            if(!c.p.get(x,1,z).equals("air"))continue;
            if(t<=1)c.at(x,0,z,c.tile);
            else if(t%6==3&&c.s.fixtures)c.at(x,0,z,"sea_lantern");
            else if(c.s.edge&&t%6==0)c.at(x,0,z,c.dark);
        }
        if(c.s.detail==2&&c.w>=19&&c.d>=19&&!c.s.arena()&&c.s.beds&&c.id!=43){
            for(int x:new int[]{3,c.w-4})for(int z:new int[]{1,c.d-2}){
                if(!c.clear(x,z,1))continue;
                c.at(x,1,z,"polished_andesite");c.at(x,2,z,Garden.FLOWER);
                for(int t:new int[]{-1,1})c.at(x+t,1,z,"smooth_stone_slab");
                c.p.note("Вазоны");
            }
        }
    }
}