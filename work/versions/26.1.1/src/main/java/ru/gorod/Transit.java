package ru.gorod;

/** Roadside buildings grow in independent bays, with room for access. */
final class Transit extends Spaces {
    final String light;
    Transit(Plan p,Settings s){super(p,s);light=s.fixtures?"sea_lantern":white;}
    void stopSite(){
        int pitch=9+(s.gx()==0?5:s.gx());
        int cols=1+(w-11)/pitch;
        int dz=10+(s.gz()==0?6:s.gz());
        int rows=id==21?1:Math.max(1,(d-(d>=31?12:2)+(dz-10))/dz);
        int start=(d-(rows-1)*dz-10)/2+1;
        if(id==21&&d>=19)start=2;
        if(id==39&&d>=31)start=Math.max(1,start-5);
        for(int j=0;j<rows;j++){
            int z=start+j*dz+2;
            if(d>=17||id==39){
                box(0,0,z-2,w-1,0,z+2,asphalt);
                for(int x=0;x<w;x+=5)box(x,0,z,Math.min(w-1,x+1),0,z,paint);
                for(int x:new int[]{2,w-3})for(int a=-2;a<=2;a+=2)at(x,0,z+a,paint);
                p.note("Полосы для автобусов");
            }
            for(int i=0;i<cols;i++){
                int x=m-(cols-1)*pitch/2+i*pitch;
                String band=(i+j)%3==1?"cyan_concrete":(i+j)%3==2?"blue_concrete":accent;
                if((id==39||d>=17)&&s.cars&&w>=15&&(j+2*i)%3==0&&x>=6&&x<w-6)bus(x,z,band);
                int t=z+((d>=17||id==39)?5:2);
                for(int u=-4;u<=4;u++){
                    box(x+u,1,t+1,x+u,3,t+1,u%4==0?dark:glass);
                    box(x+u,4,t-2,x+u,4,t+2,u%4==0?white:roof);
                    at(x+u,4,t-2,band);
                    if(u%2==0)at(x+u,0,t-2,"yellow_concrete");
                }
                for(int u:new int[]{-4,4})box(x+u,1,t-1,x+u,3,t,glass);
                if(s.benches)Garden.bench(p,x,t,2);
                if(s.detail>0){
                    box(x+3,1,t,x+3,3,t,band);at(x+3,2,t,light);
                    box(x-3,2,t,x-2,3,t,"black_stained_glass");
                    at(x,3,t-1,light);
                    p.note("Табло и билетные автоматы");
                }
                box(x-4,1,t-2,x-4,5,t-2,dark);box(x-4,5,t-2,x-3,6,t-2,"blue_concrete");at(x-4,6,t-2,light);
                p.note("Остановочные павильоны");
            }
        }
        if(s.detail==0)return;
        if(id==21){
            if(w>=29&&d>=37){
                for(int sign:new int[]{-1,1}){
                    int x=m+sign*(m/2),z=(d+17)/2;
                    if(!free(x,z,4))continue;
                    new DistrictExtras(p,s).pergola(x,z);
                    for(int i:new int[]{-3,3})if(s.beds)box(x+i,1,z-2,x+i,1,z+2,BUSH);
                }
            }
            if(d>=29&&w>=19){
                for(int x=5;x<w-4;x+=12){
                    if(!free(x,16,3))continue;
                    if(x%24==5){Garden.kiosk(p,x,16,accent,white,true);p.note("Газетные киоски");}
                    else{for(int k=-2;k<=2;k+=2)box(x+k,1,16,x+k,1,17,"iron_bars[north=true,south=true]");p.note("Велопарковки");}
                }
            }
            return;
        }
        if(d>=31){
            int z=d-6;
            for(int x=6;x<=w-7;x+=13)if(free(x,z,3)){
                box(x-4,1,z-2,x+4,3,z+2,glass);
                box(x-3,1,z-1,x+3,3,z+1,"air");box(x-1,1,z-2,x+1,2,z-2,"air");
                for(int a:new int[]{-4,4})for(int b:new int[]{-2,2})box(x+a,1,z+b,x+a,4,z+b,white);
                box(x-5,4,z-3,x+5,4,z+3,roof);box(x-5,4,z-3,x+5,4,z-3,accent);
                box(x-2,1,z+1,x+2,1,z+1,white);at(x,3,z,light);
                box(x-2,5,z-2,x+2,6,z-2,dark);at(x-1,6,z-2,light);at(x+1,6,z-2,light);
                p.note("Кассовые павильоны");
            }
        }
        for(int z=4;z<d-3;z+=3)for(int x=4;x<w-3;x+=4){
            if(!free(x,z,3)||Math.abs(x-m)<3)continue;
            if((x/4+z)%4==0||id==39&&z>d-11){
                Garden.kiosk(p,x,z,id==39?"blue_wool":accent,white,true);p.note(id==39?"Кассы":"Газетные киоски");
            }else if(s.trees)Garden.tree(p,x,z,species(x,z),5);
            else if(s.benches)Garden.bench(p,x,z,2);
        }
    }
    boolean free(int x,int z,int radius){
        for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++)
            if(!p.get(x+a,0,z+b).equals(tile)&&!p.get(x+a,0,z+b).equals(edge))return false;
        return clear(x,z,radius);
    }
    void bus(int x,int z,String c){
        for(int i=-5;i<=5;i++)for(int j=-1;j<=1;j++){
            boolean wheel=(i==-3||i==3)&&j!=0;
            at(x+i,1,z+j,wheel?"black_concrete":i==5&&j!=0?light:c);
            at(x+i,2,z+j,(i==0||i==4||i==-5)?white:"black_stained_glass");
            at(x+i,3,z+j,(i==0||i==4||i==-5)?c:"gray_stained_glass");
            at(x+i,4,z+j,"smooth_quartz_slab");
        }
        box(x-1,4,z,x+1,4,z,edge);
        p.note("Автобусы");
    }
    void fuelSite(){
        box(1,0,1,w-2,0,d-2,asphalt);box(m-2,0,0,m+2,0,2,asphalt);
        int pitch=11+(s.gx()==0?5:s.gx()),step=7+(s.gz()==0?7:s.gz());
        int cols=1+Math.max(0,w-13)/pitch;
        int tail=d<19?5:9,span=d-tail;
        int rows=1+Math.max(0,span-9)/step;
        for(int j=0;j<rows;j++){
            int z=Math.max(4,(span-1-(rows-1)*step)/2)+j*step;
            for(int i=0;i<cols;i++){
                int x=m-(cols-1)*pitch/2+i*pitch;
                String band=(i+j)%3==2?"cyan_concrete":accent;
                box(x-5,6,z-3,x+5,6,z+3,white);
                box(x-5,6,z-3,x+5,6,z-3,band);
                box(x-5,6,z+3,x+5,6,z+3,band);
                for(int u:new int[]{-3,3}){
                    int a=x+u;
                    box(a,0,z-2,a,0,z+2,tile);
                    box(a,1,z,a,5,z,white);
                    for(int t:new int[]{-1,1}){
                        at(a,1,z+t,band);at(a,2,z+t,"black_stained_glass");at(a,3,z+t,band);
                        at(a,1,z+2*t,"yellow_concrete");
                        at(a-u/3,5,z+2*t,light);
                    }
                    p.note("Топливные колонки");
                }
                if(s.cars&&s.detail>0&&(i+2*j)%3==1)new Parking(p,s).car(x,z-2,0,5,Parking.PAINT[(i+j*2)%9]);
                else for(int t:new int[]{-2,1})at(x,0,z+t,paint);
                p.note("Заправочные островки");
            }
        }
        int z=d-tail+1;
        box(1,0,z-1,w-2,0,d-2,tile);
        int half=tail>=9?Math.min(7,m-2):4;
        for(int x=m-half;x<=m+half;x++){
            box(x,1,z,x,3,d-2,white);
            if(Math.abs(x-m)<half){
                if(z+1<=d-3)box(x,1,z+1,x,3,d-3,"air");
                box(x,1,z,x,3,z,glass);
                if(Math.abs(x-m)<=1)box(x,1,z,x,2,z,"air");
                if(tail>=9&&Math.abs(x-m)>2)box(x,1,d-3,x,2,d-3,"bookshelf");
            }
            box(x,4,z-1,x,4,d-2,white);at(x,4,z-1,accent);
            if(x%4==0)at(x,3,z+1,light);
        }
        box(m-2,5,z-1,m+2,5,z-1,roof);
        p.note("Мини-маркет");
        if(s.detail>0&&tail>=9){
            for(int x=6;x<=m-half-6;x+=12){
                box(x-4,1,z,x+4,5,d-2,white);box(x-3,1,z,x+3,4,d-2,"air");
                box(x-4,6,z-1,x+4,6,d-2,"blue_concrete");
                for(int u:new int[]{-3,3})box(x+u,1,z+2,x+u,4,z+3,"cyan_concrete");
                box(x-2,4,z+1,x+2,4,z+1,light);p.note("Автомойка");
                Garden.table(p,w-x-1,z+3,accent);p.note("Зона отдыха");
            }
        }
        if(w>=21){
            for(int x:new int[]{2,w-3}){
                box(x,1,1,x,5,1,dark);box(x-1,5,1,x+1,9,1,white);
                for(int y=5;y<=9;y+=2)box(x-1,y,1,x+1,y,1,y==9?accent:roof);
            }
            p.note("Стелы с ценами",2);
        }
    }
}