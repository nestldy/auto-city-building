package ru.gorod;

/** A single concourse opens either onto the apron or onto covered railway platforms. */
final class Terminal extends Metropolis {
    Terminal(Plan p,Settings s){super(p,s);}
    @Override void build(){
        if(id==44){airstrip();return;}
        boolean station=id==58;
        int end=station?Math.max(9,d-18):Math.max(11,Math.min(d/3,d-6));
        int height=5+n*2;
        lo=w>=41?5:2;hi=w-1-lo;
        if(!station)apron(end);
        int pitch=s.windows==1?3:s.windows==3?7:5;
        for(int x=lo-1;x<=hi+1;x++){
            int u=Math.abs(x-m),a=front+(s.layout==2&&u<w/5?2:0);
            int arch=id==43?Math.round((float)(3*Math.abs(Math.sin(Math.PI*(x-lo)/14.)))):
                station?(int)Math.round(4*Math.sqrt(Math.max(0,1-Math.pow((double)u/(m-lo+1),2)))):u<=w/5?2:0;
            int y=height+arch;
            boolean post=(x-lo)%pitch==0||x==lo||x==hi;
            for(int z=a-3;z<=end+1;z++){
                if(z==a-3||z==end+1)box(x,y-1,z,x,y,z,trim);
                else at(x,y,z,station&&!post?glass:roof);
                if(post)box(x,y-2,z,x,y-1,z,wall);
                if(x<lo||x>hi||z<a||z>end)continue;
                if(z==a||z==end||x==lo||x==hi){
                    box(x,1,z,x,y-1,z,post&&(z==a||z==end)||z%5==0&&(x==lo||x==hi)?wall:glass);
                    at(x,1,z,base);at(x,4,z,accent);
                }else if(z%5==3&&post)at(x,y-3,z,glow);
            }
            if(post&&u>4){
                box(x,1,a-2,x,height-3,a-2,base);
                for(int k=0;k<arch+2;k++)at(x,height-3+k,a-2+k/2,trim);
                at(x,2,a-2,glow);
            }
            if(x>=lo&&x<=hi&&s.layout==2&&u==w/5)box(x,1,front,x,y-1,front+2,wall);
        }
        entrance(m,front+(s.layout==2?2:0),0);
        if(w>=55)for(int v:new int[]{-1,1})entrance(m+v*w/3,front,0);
        sign(station?"RAIL":id==43?"PORT":"AIR",m,height-2,front+(s.layout==2?-2:-3),base,glow);
        if(s.interior){
            for(int x=lo+4;x<hi-2;x+=8)if(Math.abs(x-m)>5&&Math.abs(Math.abs(x-m)-w/3)>3){
                counter(x,0,front+3);
                if(end>=16){
                    seats(x-2,0,end-4,5);seats(x-2,0,end-3,5);
                    box(x-1,5,front+3,x+1,6,front+3,base);at(x,5,front+3,glow);
                    box(x,7,front+3,x,height-1,front+3,"iron_bars");
                }
            }
            if(w>=31&&end>14){
                for(int x=m-4;x<=m+4;x++)for(int z=front+3;z<end-2;z++)
                    if(Math.abs(x-m)>=2&&(Math.abs(x-m)==4||Math.abs(x-m)==2||z==front+3||z==end-3))
                        at(x,1,z,"polished_deepslate_slab");
                p.note("Выдача багажа");
            }
        }
        if(station)platforms(end);else{
            int count=id==43&&w>=71?2:1;
            for(int i=0;i<count;i++){
                int x=count==1?m:(i==0?w/4:w*3/4);
                gate(x,end);
            }
            if(w>=37&&end>=13)tower(6,end-5,height+8);
        }
        plaza();p.note(station?"Пассажирский зал":"Аэровокзал");
    }
    private void platforms(int end){
        box(m-2,1,end,m+2,3,end,"air");
        int span=d-end-1;
        int count=span>=14?2:1;
        for(int z=end+1;z<d;z++){
            int a=z-end;
            for(int x=0;x<w;x++){
                int dist=a-(span>=14?6:span-2);
                if(count==2&&a>=9)dist-=6;
                if(Math.abs(dist)<=2){
                    at(x,0,z,Railway.bed(dist,x,"gravel"));
                    if(Math.abs(dist)==1)at(x,1,z,Railway.STEEL);
                }else{
                    at(x,0,z,Math.abs(dist)==3?"yellow_concrete":paving);
                    if(a==2&&x%8==2&&Math.abs(x-m)>3){
                        box(x,1,z,x,7,z,wall);at(x,5,z+1,glow);
                        if(s.benches)seats(x+1,0,z,Math.min(3,w-1-x));
                    }
                }
                if(s.canopy){
                    int y=7+(int)Math.round(3*Math.sin(Math.PI*a/span));
                    at(x,y,z,x%8==2||a==1||a==span?trim:glass);
                    if(x%8==2)at(x,y-1,z,base);
                }
            }
        }
        p.note("Пути со шпалами",count);
    }
    private void apron(int end){
        box(0,0,end+1,w-1,0,d-1,"light_gray_concrete");
        for(int x=0;x<w;x++){
            if(x%9<5)at(x,0,d-3,paint);
            if(x%8==0)at(x,0,d-1,glow);
        }
        for(int x=0;x<w;x+=12)for(int z=end+1;z<d-3;z++)at(x,0,z,"smooth_stone");
    }
    private void gate(int x,int end){
        int length=d-end-1;
        box(x-1,1,end,x+1,3,end,"air");
        for(int a=2;a<length-3;a++)at(x,0,end+a,"yellow_concrete");
        if(length<13)return;
        int reach=Math.min(8,length/3);
        for(int z=end+1;z<=end+reach;z++){
            int y=Math.min(2,(z-end)/2);
            box(x-2,y,z,x+2,y,z,base);
            if(z==end+2||z==end+4)box(x-1,y,z,x+1,y,z,"stone_brick_stairs[facing=south]");
            for(int a:new int[]{-2,2})box(x+a,y+1,z,x+a,y+3,z,z%4==0?trim:glass);
            box(x-2,y+4,z,x+2,y+4,z,trim);at(x,y+4,z,glow);
        }
        box(x-2,1,end+reach,x+2,2,end+reach,base);
        box(x-2,3,end+reach,x+2,5,end+reach,glass);
        p.note("Телетрап");
        if(length>=38&&w>=35){
            int marks= Math.min(20,Math.min(x-1,w-x-2));
            for(int t:new int[]{-1,1}){
                int edge=x+t*marks;
                for(int i=9;i<length-4;i++)if(i%5<3)at(edge,0,end+i,paint);
                box(x+t*2,0,end+reach+3,edge,0,end+reach+3,"yellow_concrete");
                box(x+t*2,0,end+reach+4,x+t*4,0,end+reach+4,paint);
                box(edge-t*3,0,d-5,edge,0,d-5,paint);
            }
        }
        if(s.cars&&length>=38&&w>=35){
            int z=end+reach+3;
            box(x-2,2,z-3,x+2,2,z,base);for(int u:new int[]{-1,1})box(x+u,3,z-3,x+u,5,z,glass);box(x,3,z-3,x,5,z,"air");
            box(x-1,6,z-3,x+1,6,z,trim);
            aircraft(x,z,Math.min(36,d-z-4),Math.min(19,Math.min(x-1,w-x-2)),id==43?"cyan_concrete":accent);
        }
    }
    private void aircraft(int x,int start,int len,int span,String livery){
        int mid=len*2/5;
        for(int i=0;i<=len;i++){
            int z=start+i;
            int r=i==0||i>len-3?1:2;
            for(int u=-r;u<=r;u++)for(int j=-2;j<=2;j++){
                if(u*u+j*j>r*r+1)continue;
                String b=j<0?"light_gray_concrete":"white_concrete";
                if(Math.abs(u)==r&&j==0)b=i%2==0&&i>2&&i<len-5?"gray_stained_glass":livery;
                if(i<=2&&j==1&&Math.abs(u)<2)b="black_stained_glass";
                if(i>len-6&&j>=0)b=livery;
                at(x+u,4+j,z,b);
            }
        }
        for(int side:new int[]{-1,1}){
            for(int i=2;i<=span;i++){
                int z=start+mid+i/2,a=x+i*side;
                int width=1+5*(span-i)/span;
                box(a,3,z,a,3,z+width,"white_concrete");at(a,3,z,"smooth_stone");
                if(i==span){box(a,4,z,a,5,z+1,livery);at(a,5,z,glow);}
                if(i<=span/2)box(a,5,start+len-6+i/3,a,5,start+len-4+i/3,"white_concrete");
            }
            int a=x+side*(span/2),z=start+mid+span/4;
            box(a-1,2,z-2,a+1,3,z+1,livery);
            box(a-1,2,z-3,a+1,3,z-3,"smooth_quartz");box(a,2,z-3,a,3,z-3,"black_concrete");
            at(a,2,z+2,"polished_deepslate");
            at(x+side*2,4,start+5,"light_gray_concrete");
            at(x+side*2,4,start+len-6,"light_gray_concrete");
            if(s.lights)at(x+side*span,4,start+mid+span/2,side>0?"red_concrete":"lime_concrete");
            for(int j:new int[]{4,mid+4})box(x+side,1,start+j,x+side,1,start+j+1,"black_concrete");
        }
        for(int i=0;i<7;i++)box(x,5+i,start+len-7+i/2,x,5+i,start+len-1,livery);
        box(x,11,start+len-4,x,11,start+len,"white_concrete");
        box(x,9,start+len-3,x,9,start+len-2,"white_concrete");at(x,10,start+len-3,"white_concrete");
        p.note("Самолёты");
    }
    private void tower(int x,int z,int h){
        box(x-1,1,z-1,x+1,h,z+1,wall);
        for(int k=0;k<3;k++)box(x-k-1,h-2+k,z-k-1,x+k+1,h-2+k,z+k+1,base);
        box(x-4,h,z-4,x+4,h,z+4,trim);
        box(x-3,h+1,z-3,x+3,h+3,z+3,"gray_stained_glass");
        box(x-2,h+1,z-2,x+2,h+3,z+2,"air");
        for(int u:new int[]{-3,3})for(int v:new int[]{-3,3})box(x+u,h+1,z+v,x+u,h+3,z+v,base);
        box(x-4,h+4,z-4,x+4,h+4,z+4,trim);at(x,h+4,z,glow);
        box(x-2,h+5,z-2,x+2,h+5,z+2,accent);
        box(x,h+6,z,x,h+11,z,"iron_bars");if(s.lights)at(x,h+12,z,"redstone_torch");
        box(x-1,1,z-1,x-1,h-1,z-1,wall);
        box(x,1,z,x,h+1,z,wall);
        box(x,1,z-1,x,h+1,z-1,"ladder[facing=north]");
        box(x,1,z-2,x,h-1,z-2,"air");
        at(x,h+1,z+2,base);
        p.note("Диспетчерская вышка");
    }
    private void airstrip(){
        int a=w*2/3,r=Math.min(10,w/4);
        box(a-r,0,0,a+r,0,d-1,asphalt);
        for(int z=0;z<d;z++){
            if(z%9<5)at(a,0,z,paint);
            for(int side:new int[]{-1,1}){
                at(a+side*(r-1),0,z,paint);
                if(z%6==0)at(a+side*r,0,z,glow);
            }
        }
        for(int x=a-r+3;x<=a+r-3;x+=2){
            box(x,0,2,x,0,6,paint);box(x,0,d-7,x,0,d-3,paint);
        }
        int width=a-r-2,end=Math.min(d-3,Math.max(12,d/3));
        if(width>=9){
            for(int x=1;x<=width;x++){
                int t=Math.min(x-1,width-x);
                int y=5+n+Math.min(4,t/2);
                box(x,y,5,x,y,end,roof);
                box(x,1,end,x,y,end,wall);
                if(t==0)box(x,1,5,x,y,end,wall);
                if(t<2||s.canopy)box(x,t<2?1:4+n,5,x,y,5,trim);
                if(x%4==2)box(x,y-1,6,x,y-1,end-1,glow);
            }
            if(d>=32)tower(5,d-8,12+n*2);
        }
        if(s.cars&&d>=65&&width>=23)aircraft(width/2,end+2,Math.min(31,d-22-end),width/2-1,accent);
        box(0,0,d/2,a-r,0,d/2,"yellow_concrete");
        p.note("Взлётная полоса");
    }
}
