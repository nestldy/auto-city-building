package ru.gorod;

/** A drive aisle serves two rows. Additional depth adds new aisles instead of
 * lengthening a parking bay. A continuous spine links every cross-aisle. Only the main gate starts open. */
final class Parking extends Spaces {
    final String line,light;
    final int lane;
    int stalls,occupied,chargers,sheds;
    static final String[] PAINT={"white_concrete","red_concrete","light_gray_concrete","blue_concrete","black_concrete","yellow_concrete","cyan_concrete","white_concrete","orange_concrete"};
    Parking(Plan p,Settings s){
        super(p,s);line=asphalt.equals(paint)?"white_concrete":paint;
        light=s.fixtures?"sea_lantern":white;lane=w>=39?3:2;
    }
    void build(){
        p.gates.add(new Plan.Gate(m,0,2,lane,asphalt,line));
        p.gates.add(new Plan.Gate(m,d-2,0,lane,asphalt,line,false));
        box(1,0,1,w-2,0,d-2,asphalt);
        box(m-lane,0,0,m+lane,0,d-2,asphalt);
        for(int z=2;z<d-2;z+=6)box(m,0,z,m,0,z+1,line);
        if(w<19){
            narrow();
        }else{
            int aisles=Math.max(1,d/16);
            int pitch=(d-1)/aisles;
            int depth=Math.clamp((pitch-6)/2,3,6);
            int end=0;
            for(int i=0;i<aisles;i++){
                int z=(2*i+1)*(d-1)/(2*aisles);
                p.gates.add(new Plan.Gate(1,z,1,2,asphalt,line,false));
                p.gates.add(new Plan.Gate(w-2,z,3,2,asphalt,line,false));
                int reach=depth+2;
                if(z-reach>end+1)median(end+1,z-reach-1);
                for(int v:new int[]{-1,1}){
                    int first=z+v*3,last=z+v*reach;
                    group(1,m-lane-1,first,last,v,i,0);
                    group(m+lane+1,w-2,first,last,v,i,1);
                }
                for(int x=3;x<w-3;x+=5)if(Math.abs(x-m)>lane+2)at(x,0,z,line);
                for(int a=-2;a<=2;a++)at(m,0,z+a,asphalt);
                if(w>=29){
                    for(int side:new int[]{-1,1}){
                        int x=m+side*(lane+1);
                        for(int a=-2;a<=2;a+=2)at(x,0,z+a,line);
                    }
                }
                end=z+reach;
            }
            if(end<d-2)median(end+1,d-2);
            p.note("Поперечные проезды",aisles);
            if(w>=27&&d>=19&&s.detail>0)sign(m-lane-3,0);
        }
        box(m-lane,0,d-1,m+lane,0,d-1,edge);
        p.note("Парковочные места",stalls);p.note("Припаркованные машины",occupied);
        p.note("Зарядные станции",chargers);p.note("Солнечные навесы",sheds);
    }
    void narrow(){
        int width=m-3;
        for(int side:new int[]{-1,1}){
            int count=(d-3)/4,z0=(d-1-count*4)/2;
            for(int k=0;k<=count;k++){
                int z=z0+k*4;
                box(m+side*3,0,z,m+side*(m-1),0,z,line);
                if(k<count){
                    stalls++;
                    if(s.cars&&width>=5&&rng.nextInt(4)==0)car(m+side*3,z+2,side>0?3:1,width,PAINT[rng.nextInt(PAINT.length)]);
                }
            }
        }
        p.note("Продольный проезд");
    }
    void group(int l,int r,int near,int far,int dir,int band,int side){
        int available=r-l+1;
        int pitch=s.detail==0&&available>=11?5:4;
        int run=s.detail==2?3:4;
        int split=s.gx()==0?2:s.gx()+1;
        int count=(available-1)/pitch;
        // The spacing control sizes the island between groups, never a stall.
        if(available<(run+1)*pitch+1+split)run=count+1;
        while(count>1&&count*pitch+1+split*((count-1)/run)>available)count--;
        int used=count*pitch+1+split*((count-1)/run);
        int x=side==0?r-used+1:l;
        if(side==0&&l<x)margin(l,x-1,near,far,dir,band);
        if(side==1&&x+used<=r)margin(x+used,r,near,far,dir,band);
        for(int j=0;j<count;j++){
            if(j>0&&j%run==0){
                box(x+1,0,near,x+split-1,0,far,tile);
                if(split>=5){
                    island(x+1,near,far,dir,band+j);
                    island(x+split-1,near,far,dir,band+j+1);
                }else island(x+split/2,near,far,dir,band+j);
                x+=split;
            }
            int center=x+pitch/2;
            int len=Math.abs(far-near)+1;
            box(x,0,near,x,0,far,line);
            box(x+pitch,0,near,x+pitch,0,far,line);
            int fromSpine=side==0?count-1-j:j;
            boolean accessible=s.detail>0&&band==0&&fromSpine==0&&dir<0&&len>=4;
            boolean ev=s.detail>0&&len>=5&&fromSpine==0&&dir>0;
            if(accessible||ev){
                box(x+1,0,near,x+pitch-1,0,far,accessible?"blue_concrete":"green_concrete");
                at(center,0,near+dir,line);at(center,0,near+dir*2,line);
                at(center+1,0,near+dir,line);at(center-1,0,near+dir*2,line);
                if(ev){
                    box(center,1,far,center,2,far,white);at(center,3,far,"lime_concrete");
                    at(center,2,far-dir,"black_stained_glass");chargers++;
                }else p.note("Места у входа");
            }else{
                if(s.cars&&len>=4&&rng.nextInt(100)<(s.detail==0?14:s.detail==2?43:29))
                    car(center,near,dir==1?0:2,len,PAINT[rng.nextInt(PAINT.length)]);
                if(s.detail>0&&s.canopy&&len>=5&&fromSpine>=2&&dir==1&&band%2==0){
                    box(x,1,far,x,4,far,dark);box(x+pitch,1,far,x+pitch,4,far,dark);
                    box(x,5,far-dir*3,x+pitch,5,far,"blue_stained_glass");
                    box(x,5,far,x+pitch,5,far,edge);box(x,5,far-dir*4,x+pitch,5,far-dir*4,white);
                    at(center,4,far-dir*2,light);sheds++;
                }
            }
            stalls++;x+=pitch;
        }
    }
    void margin(int x,int a,int near,int far,int dir,int index){
        box(x,0,near,a,0,far,tile);
        if(a-x>=2){
            int mid=(x+a)/2;
            island(mid,near,far,dir,index);
        }
    }
    void island(int x,int near,int far,int dir,int index){
        box(x,0,near,x,0,far,MOSS);
        int z=(near+far)/2;
        if(s.trees&&x>=2&&x<w-2&&z>=2&&z<d-2&&index%2==0)Garden.tree(p,x,z,species(x,z),5);
        else if(s.fixtures)Garden.light(p,x,z,0);
        if(s.beds){
            at(x,1,near,FLOWER);at(x,1,far,BUSH);
        }
    }
    void median(int lo,int hi){
        for(int v:new int[]{-1,1}){
            int x=v==-1?1:m+lane+1,a=v==-1?m-lane-1:w-2;
            box(x,0,lo,a,0,hi,tile);
            if(hi-lo>1&&s.detail>0){
                int z=(hi+lo)/2;
                for(int i=x+2;i<a-1;i+=7){
                    if(s.beds){box(i-1,0,z,i+1,0,z,MOSS);at(i-1,1,z,FLOWER);at(i+1,1,z,BUSH);}
                    if(s.fixtures&&Math.abs(i-m)>7)Garden.light(p,i,z,s.lamp);
                }
            }
        }
        int z=(lo+hi)/2;
        if(z>=2&&z<d-2){
            for(int u=-lane;u<=lane;u++)at(m+u,0,z,(u+lane)%2==0?line:asphalt);
            p.note("Пешеходные переходы");
        }
    }
    void sign(int x,int z){
        box(x,1,z,x,3,z,dark);box(x-2,4,z,x+2,10,z,"blue_concrete");
        String glyph="111101111100100";
        for(int i=0;i<15;i++)if(glyph.charAt(i)=='1')at(x+1-i%3,9-i/3,z,light);
    }
    void car(int x,int z,int rot,int len,String color){
        int length=Math.min(5,len);
        int move=0;
        for(int i=0;i<length;i++)for(int u=-1;u<=1;u++){
            int X=x+Plan.rx(u,i+move,rot),Z=z+Plan.rz(u,i+move,rot);
            boolean end=i==0||i==length-1,tyre=u!=0&&(i==1||i==length-2);
            at(X,1,Z,tyre?"black_concrete":end&&u!=0?(i==0?"red_terracotta":white):color);
            if(end)at(X,2,Z,"polished_andesite_slab");
            else{
                at(X,2,Z,i==2&&u==0?color:"gray_stained_glass");
                if(length==4||i!=length-2)at(X,3,Z,color);
            }
        }
        occupied++;
    }
}