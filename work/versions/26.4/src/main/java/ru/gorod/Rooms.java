package ru.gorod;

import java.util.*;

/** Fit room-sized groups of furniture to the usable floor. Doorways and ladder
 * landings are joined by a reserved path before any partitions are placed. */
final class Rooms {
    final Plan p;final Settings s;final int w,d,y;
    final boolean[] free,route;
    final Random rng;
    final String wood,colour;
    static final String[] fabric={"cyan","red","blue","brown","green","orange","light_gray","purple"};
    static void home(Plan p,Settings s){
        if(!s.interior)return;
        for(int floor=0;floor<s.floors;floor++)new Rooms(p,s,floor).layout();
    }
    Rooms(Plan p,Settings s,int f){
        this.p=p;this.s=s;w=s.width;d=s.depth;y=f*4;
        rng=new Random(0x9E3779B97F4A7C15L*(s.seed+31L*s.roomSeed+137L*f+1711L*s.style));
        wood=new String[]{"oak","dark_oak","birch","spruce","mangrove"}[rng.nextInt(5)];
        colour=fabric[rng.nextInt(fabric.length)];
        free=new boolean[w*d];route=new boolean[w*d];
        for(int z=1;z<d-1;z++)for(int x=1;x<w-1;x++){
            String floor=p.get(x,y,z),ceiling=p.get(x,y+4,z);
            if(floor.equals("air")||floor.startsWith("ladder")||ceiling.equals("air")||ceiling.startsWith("ladder")||
               !p.get(x,y+1,z).equals("air")||!p.get(x,y+2,z).equals("air"))continue;
            free[x+w*z]=true;
        }
        paths();
        for(var a:p.landings)if(a.y()==y){
            for(int i=-3;i<=3;i++)for(int j=-5;j<=3;j++)route[a.x()+i+w*(a.z()+j)]=true;
            for(int z=Math.min(a.z()-2,d/2);z<=Math.max(a.z()-2,d/2);z++)route[a.x()+w*z]=true;
            for(int x=Math.min(a.x(),w/2);x<=Math.max(a.x(),w/2);x++)route[x+w*(d/2)]=true;
        }
    }
    void paths(){
        // Grow a shortest-path tree in each connected part of the floor.
        var parent=new int[w*d];Arrays.fill(parent,-1);
        int[] queue=new int[w*d];int[] step={w,-w,1,-1};
        int centre=w/2+w*(d/2);
        for(int k=-1;k<w*d;k++){
            int start=k<0?centre:k;
            if(!free[start]||parent[start]!=-1)continue;
            int n=1;queue[0]=start;parent[start]=start;
            for(int i=0;i<n;i++){
                int cell=queue[i];
                for(int offset:step){
                    int j=cell+offset;
                    if(!free[j]){
                        String id=p.get(j%w,y+1,j/w);
                        if(id.contains("_door[")||id.startsWith("ladder")){
                            int a=cell;while(!route[a]){route[a]=true;if(parent[a]==a)break;a=parent[a];}
                        }
                    }else if(parent[j]==-1){parent[j]=cell;queue[n++]=j;}
                }
            }
        }
        for(int z=1;z<d-1;z++)for(int x=1;x<w-1;x++)
            if(Math.abs(x-w/2)<= (w>=13?1:0)||z==d/2)route[x+z*w]=true;
    }
    boolean ok(int x,int z){
        int i=x+z*w;
        return x>0&&x<w-1&&z>0&&z<d-1&&free[i]&&!route[i]&&p.get(x,y+1,z).equals("air");
    }
    void put(int x,int z,String base,String top){
        if(!ok(x,z))return;
        p.set(x,y+1,z,base);
        if(top!=null)p.set(x,y+2,z,top);
    }
    void partition(int x,int z,boolean glass){
        if(!ok(x,z)||!p.get(x,y+3,z).equals("air"))return;
        p.fill(x,y+1,z,x,y+3,z,glass?"light_gray_stained_glass":"white_terracotta");
        if(!glass)p.set(x,y+1,z,wood+"_planks");
    }
    void layout(){
        int width=Math.max(1,w/2-(w>=13?2:1));
        int rows=Math.max(1,(d-2)/6),cols=Math.max(1,width/7);
        int initial=rng.nextInt(5);
        for(int side=0;side<=1;side++)for(int i=0;i<cols;i++)for(int j=0;j<rows;j++){
            int x0=(side==0?1:w-1-width)+i*width/cols,x1=x0+(i+1)*width/cols-i*width/cols-1;
            int z0=1+j*(d-2)/rows,z1=(j+1)*(d-2)/rows;
            int centre=(z0+z1)/2;
            if(s.detail>0&&w>=13&&d>=11&&width>=5){
                int wall=side==0?x1:x0;
                for(int z=z0;z<=z1;z++)if(z!=centre&&z!=centre+1)partition(wall,z,z==z0+1);
                if(side==0)x1--;else x0++;
                if(j>0){
                    for(int x=x0;x<=x1;x++)if(x!=(x0+x1)/2)partition(x,z0,false);
                    z0++;
                }
            }
            int kind=(initial+i+2*j+side*3)%5;
            if(y==0&&j==0)kind=side==0?0:1;
            furnish(x0,z0,x1,z1,kind);
        }
    }
    void furnish(int x0,int z0,int x1,int z1,int kind){
        if(x1<x0||z1<z0)return;
        String plank=wood+"_planks",desk=wood+"_slab[type=top]";
        String seat=wood+"_stairs[facing=north]",pot=rng.nextBoolean()?"potted_fern":"potted_poppy";
        int m=(x0+x1)/2,n=(z0+z1)/2;
        boolean small=x1-x0<3||z1-z0<3;
        if(small||s.detail==0){
            put(x0,z0,"bookshelf",pot);
            if(z1>z0+2)put(x1,z1,wood+"_stairs[facing=south]",null);
            return;
        }
        switch(kind){
            case 0->{
                for(int i=-1;i<=1;i++)put(m+i,z0,seat,null);
                put(m,n,wood+"_slab",null);
                put(m,z1,plank,"black_concrete");
                put(m-1,z1,plank,"black_stained_glass");put(m+1,z1,plank,pot);
                if(x1-x0>=4)put(x0,z0,"bookshelf","bookshelf");
                p.note("Гостиные");
            }
            case 1->{
                put(x0,z0,"iron_block","iron_block");
                put(x0+1,z0,"smooth_quartz","stone_pressure_plate");
                put(x0+2,z0,"water_cauldron[level=3]",null);
                put(x0+3,z0,plank,pot);
                for(int x=m-1;x<=m;x++){
                    put(x,z1-1,desk,null);put(x,z1,wood+"_stairs[facing=south]",null);
                }
                if(s.detail==2)put(x1,z1-1,wood+"_stairs[facing=east]",null);
                p.note("Кухни и столовые");
            }
            case 2->{
                for(int x=m-1;x<=m;x++)if(ok(x,z0)&&ok(x,z0+1)){
                    put(x,z0,"white_wool",null);put(x,z0+1,colour+"_wool",null);
                }
                put(m+1,z0,plank,s.lights?"ochre_froglight":pot);
                put(x0,z1,"bookshelf","bookshelf");put(x0+1,z1,plank,plank);
                put(x1,z1,desk,"potted_bamboo");
                p.note("Спальни");
            }
            case 3->{
                for(int x=x0;x<=Math.min(m,x0+2);x++)put(x,z0,"bookshelf","bookshelf");
                put(x1,z0,plank,pot);
                for(int x=m-1;x<=m+1;x++)put(x,z1,desk,x==m?"black_stained_glass_pane[east=true,west=true]":null);
                put(m,z1-1,seat,null);p.note("Кабинеты");
            }
            case 4->{
                put(x0,z0,"water_cauldron[level=3]",null);put(x0+1,z0,"smooth_quartz","light_blue_stained_glass");
                put(x1,z0,"quartz_pillar","white_stained_glass");
                put(x1,z0+1,"white_stained_glass","white_stained_glass");
                put(x0,z1,"smooth_quartz","stone_button[face=floor]");
                put(x1,z1,plank,pot);p.note("Ванные");
            }
        }
        if(s.detail>0){
            for(int u=m-1;u<=m+1;u++)for(int v=n;v<=n+1;v++){
                if(!ok(u,v)||p.get(u,y,v).contains("lantern"))continue;
                p.set(u,y+1,v,colour+"_carpet");
            }
            if(s.lights&&ok(m,n-1)&&p.get(m,y+3,n-1).equals("air"))
                p.set(m,y+3,n-1,"lantern[hanging=true]");
        }
    }
}
