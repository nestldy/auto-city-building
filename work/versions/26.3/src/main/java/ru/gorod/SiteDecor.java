package ru.gorod;

/** Fit small-scale amenities only on leftover paving. Reserve access axes,
 * playing surfaces, objects above the path and the footprint of the main exhibit. */
final class SiteDecor extends Spaces {
    final boolean[][] occupied;
    SiteDecor(Plan p,Settings s){
        super(p,s);occupied=new boolean[w][d];
        p.forEach((x,y,z,b)->{
            if(x>=0&&x<w&&z>=0&&z<d&&y>0)occupied[x][z]=true;
        });
    }
    boolean free(int x,int z,int r){
        if(x-r<1||z-r<1||x+r>=w-1||z+r>=d-1)return false;
        for(int i=x-r;i<=x+r;i++)for(int j=z-r;j<=z+r;j++){
            if(occupied[i][j])return false;
            String b=p.get(i,0,j);
            if(!b.equals(tile)&&!b.equals(edge))return false;
        }
        return true;
    }
    void dress(){
        if(s.detail==0||Math.max(w,d)<33)return;
        boolean sport=id>=16&&id<=18;
        int k=id==42?4*Math.clamp((Math.min(w,d)-4)/8,2,5):0;
        for(int x=2;x<w-2;x++)for(int z=2;z<d-2;z++){
            int u=Math.abs(x-m),v=Math.abs(z-n);
            if(occupied[x][z]||!p.get(x,0,z).equals(tile))continue;
            if(id==42&&u<=k&&v<=k)continue;
            if(!sport&&s.pattern==0&&(u==3||v==3||Math.min(m-u,n-v)==3||
                (id>=28&&id<=35||id==27)&&(u+v==Math.min(m,n)-4||u+v==Math.min(m,n)-6)))at(x,0,z,edge);
        }
        int nx=Math.max(1,(w-5)/2/(s.detail==2?10:13)),nz=Math.max(1,(d-5)/2/(s.detail==2?10:13));
        if(sport){nx=Math.max(1,(w-3)/22);nz=Math.max(1,(d-3)/22);}
        for(int i=0;i<nx;i++)for(int j=0;j<nz;j++){
            int a=6+(m-6)*i/nx,b=6+(n-6)*j/nz;
            if(id==42&&m-k>=16)a=11+(m-11)*i/nx;
            if(id==42&&n-k>=16)b=10+(n-10)*j/nz;
            for(int sign:new int[]{-1,1})for(int other:new int[]{-1,1}){
                int x=m+sign*(m-a),z=n+other*(n-b);
                int u=Math.abs(x-m),v=Math.abs(z-n);
                if(u<6||v<6||id==42&&u<k+5&&v<k+5||!free(x,z,4))continue;
                if(id>=28&&id<=35&&u<m/2&&v<n/2)continue;
                if(id==27&&z>d-7-Math.min(m-2,d-9))continue;
                int type=(i+2*j+id)%5;
                if(sport&&i%3==0||id==27&&type==2){
                    Garden.kiosk(p,x,z,sport?"cyan_concrete":accent,white,true);
                    p.note(sport?"Спортивный прокат":"Кассы и буфеты");
                }else if(type==4&&s.benches||id==42&&i==0&&s.benches){
                    new DistrictExtras(p,s).pergola(x,z);
                    if(id==42)at(x,1,z,"crafting_table");
                }else if(type==1&&!sport&&id!=21&&id!=12&&id!=13){
                    for(int t=-3;t<=3;t++)for(int h=-2;h<=2;h++){
                        if(Math.abs(t)+Math.abs(h)>4)continue;
                        boolean rim=Math.abs(t)==3||Math.abs(h)==2||Math.abs(t)+Math.abs(h)==4;
                        at(x+t,0,z+h,rim?white:"cyan_terracotta");
                        at(x+t,1,z+h,rim?"smooth_quartz_slab":POOL);
                    }
                    at(x,2,z,glass);at(x,3,z,s.fixtures?"sea_lantern":white);p.note("Малые фонтаны");
                }else{
                    for(int t=-3;t<=3;t++)for(int h=-2;h<=2;h++){
                        if(Math.abs(t)+Math.abs(h)>4)continue;
                        at(x+t,0,z+h,MOSS);
                        if(s.beds&&(Math.abs(h)==2||Math.abs(t)==3))at(x+t,1,z+h,Math.abs(t)%2==1?BUSH:FLOWER);
                    }
                    if(s.trees)Garden.tree(p,x,z,species(x,z),5);
                    else if(s.fixtures)Garden.light(p,x,z,s.lamp);
                    if(s.benches)Garden.bench(p,x,z-other*3,other<0?0:2);
                    p.note("Зелёные островки");
                }
            }
        }
    }
}