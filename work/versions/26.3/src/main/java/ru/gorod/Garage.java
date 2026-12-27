package ru.gorod;

/** A two-way central driveway with stacked ramps and a pedestrian stair. */
final class Garage extends Metropolis {
    Garage(Plan p,Settings s){super(p,s);}
    @Override void build(){
        if(id==62){
            Settings a=s.copy();a.mode=4;a.space=20;a.fixtures=s.lights;
            a.detail=s.layout==2?2:1;
            // The canopy covers both banks on this site, even when the parcel fits just one aisle.
            a.canopy=false;
            new Parking(p,a).build();
            if(s.canopy){
                int aisles=Math.max(1,d/16),pitch=(d-1)/aisles;
                int reach=Math.clamp((pitch-6)/2,3,6)+2;
                for(int i=0;i<aisles;i++)for(int dir:new int[]{-1,1}){
                    int z=(2*i+1)*(d-1)/(2*aisles)+dir*reach;
                    for(int t:new int[]{-1,1}){
                        int left=t<0?1:m+(w>=39?5:4),right=t<0?m-(w>=39?5:4):w-2;
                        if(right-left<4)continue;
                        for(int x=left;x<=right;x++){
                            boolean post=x==left||x==right;
                            if(post)box(x,1,z,x,4,z,base);
                            for(int k=0;k<reach-2;k++)at(x,5,z-k*dir,post||k==0||k==reach-3?trim:
                                    (x-left)%5==0?"smooth_stone":"blue_stained_glass");
                            if((x-left)%5==2)at(x,4,z-dir,glow);
                        }
                        p.note("Навесы над рядами");
                    }
                }
            }
            return;
        }
        p.gates.add(new Plan.Gate(m,0,2,2,asphalt,paint));
        p.gates.add(new Plan.Gate(m,d-2,0,2,asphalt,paint,false));
        int slots=0,cars=0;
        int span=Math.min(10,d-10),a=(d-span)/2;
        for(int f=0;f<n;f++){
            int y=f*5;
            if(y>0)box(1,y,2,w-2,y,d-2,trim);
            box(2,y,3,w-3,y,d-3,asphalt);
            if(f==0){
                box(m-2,0,0,m+2,0,d-2,asphalt);
                box(m,0,2,m,0,3,paint);
                box(m,0,d-5,m,0,d-4,paint);
            }
            // One aisle down each side, with a clear turning space across the front and back.
            Plan parked=new Plan();
            Parking row=new Parking(parked,s);
            for(int t:new int[]{-1,1}){
                int k=m+t*(m-3);
                for(int z=4;z+4<=d-3;z+=4){
                    int len=Math.min(5,m-7);
                    if(len<3||t==1&&z+4>=d-8)continue;
                    for(int zz:new int[]{z,z+4})box(k,y,zz,k-t*(len-1),y,zz,paint);
                    if(s.cars&&len>=4&&rng.nextInt(10)<4)row.car(k,z+2,t==1?1:3,len,Parking.PAINT[rng.nextInt(Parking.PAINT.length)]);
                    slots++;
                }
                for(int z=5;z<=d-5;z+=6){
                    at(m+t*4,y,z,paint);
                    if(y!=0)at(m+t*5,y,z,glow);
                }
            }
            cars+=row.occupied;p.paste(parked,0,y,0,0);
            for(int x=1;x<w-1;x++){
                int u=Math.abs(x-m);
                boolean post=(x-1)%6==0||x==w-2;
                for(int z:new int[]{2,d-2}){
                    if(f==0&&u<=2)continue;
                    at(x,y+1,z,id==60?BAR:trim);
                    if(f>0)at(x,y,z,f%2==0?base:trim);
                    if(f+1==n)continue;
                    if((post||u==3)&&u>2)box(x,y+1,z,x,y+4,z,base);
                    if(id==61&&u>3&&(x+f/2)%4!=0)
                        box(x,y+1,z,x,y+4,z,x%4==0?accent:wall);
                    if(x%6==4)at(x,y+4,z,glow);
                }
            }
            for(int x:new int[]{1,w-2})for(int z=3;z<d-2;z++){
                at(x,y+1,z,wall);
                if(f+1<n&&(z%6==0||id==61&&z%3==0))box(x,y+1,z,x,y+4,z,base);
            }
            int x=w-5;
            if(s.signs&&w>=31&&f+1<n){
                for(int col=0;col<3;col++)for(int r=0;r<5;r++){
                    at(w-5-col,y+5-r,1,Digits.pixel(f+1,col,r)?glow:accent);
                }
            }
            if(f+1<n){
                box(x,1+y,d-4,x,5+y,d-4,base);
                box(x,1+y,d-5,x,5+y,d-5,"ladder[facing=north]");
            }
        }
        // Cut the headroom only after all decks have been laid.
        for(int f=0;f+1<n;f++){
            int y=5*f;
            for(int i=0;i<span;i++){
                int z=a+i,h=1+5*i/span;
                box(m-2,y+h,z,m+2,y+h+3,z,"air");
                box(m-2,y+h,z,m+2,y+h,z,i==0||5*(i-1)/span<h-1?
                    "stone_brick_stairs[facing=south]":asphalt);
                for(int t:new int[]{-3,3})at(m+t,y+h,z,i%3==0?glow:"yellow_concrete");
            }
            p.note("Рампы");
        }
        for(int f=1;f<n;f++){
            int x=w-5;
            at(x,5*f,d-5,"ladder[facing=north]");
        }
        if(s.canopy){
            box(m-3,4,0,m+3,4,2,base);
            box(m-2,4,0,m+2,4,0,glow);
        }
        sign("P",m-6,3,1,"blue_concrete",glow);
        if(n==1)box(m-6,1,1,m-6,3,1,base);
        if(s.benches&&w>=27)Garden.bench(p,w-6,1,2);
        if(s.trees&&w>=29)for(int x:new int[]{3,w-4}){
            Plan tree=new Plan();
            Garden.tree(tree,x,1,s.tree==0?1:s.tree,4);
            tree.forEach((tx,ty,tz,block)->{
                if(tx>=0&&tx<w&&tz>=0&&tz<d&&(ty==0||p.get(tx,ty,tz).equals("air")))at(tx,ty,tz,block);
            });
            p.note("Деревья");
        }
        p.note("Парковочные места",slots);p.note("Припаркованные машины",cars);
        p.note("Уровни паркинга",n);
    }
}
