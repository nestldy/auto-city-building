package ru.gorod;

/** A bowl with continuous rounded corners, cross aisles, entrances, end screens
 * and cantilevered roofs. At larger sizes an extra gallery and VIP boxes fit. */
final class Arena extends Spaces {
    final String seat,bw,light;
    final int tier,rx,rz,radius;
    Arena(Plan p,Settings s){
        super(p,s);
        seat=s.design==1||id==25?"red_concrete":id==26?"cyan_concrete":"blue_concrete";
        bw="light_gray_concrete";light=s.fixtures?"sea_lantern":white;
        tier=Math.clamp(Math.min(m,n)/3-2+s.detail,4,16);
        rx=m-tier-4;rz=n-tier-4;
        radius=id==25?Math.min(rx,rz):Math.max(4,Math.min(rx,rz)/3);
    }
    private boolean aisle(int lateral,int straight){
        return lateral>=3&&lateral<=Math.max(4,straight)&&
            (lateral==3||lateral==4||lateral>=12&&(lateral%10==2||lateral%10==3));
    }
    void build(){
        if(id==27){theatre();return;}
        int seats=0;
        for(int x=-m;x<=m;x++)for(int z=-n;z<=n;z++){
            int u=Math.abs(x),v=Math.abs(z),a=u-rx+radius,b=v-rz+radius;
            int k=(int)Math.round(Math.hypot(Math.max(0,a),Math.max(0,b))+Math.min(0,Math.max(a,b)))-radius;
            int X=m+x,Z=n+z;
            boolean across=a>b;
            int lateral=across?v:u;
            boolean aisle=aisle(lateral,across?rz-radius:rx-radius);
            // Quantise the two lanes of a stair together, even on the end of an oval.
            if(aisle&&k>=0)k=across?u-rx:v-rz;
            if(k<=0){
                String mat=id==26?"packed_ice":id==25?"red_terracotta":"green_terracotta";
                if(id==25){
                    int bands=rx>=18&&rz>=21?3:2;
                    mat=k< -bands*3?"green_terracotta":k%3==0?paint:"red_terracotta";
                    if(z==0&&x>0&&k>=-bands*3)mat=paint;
                }
                if(id==26&&k==0){at(X,1,Z,white);at(X,2,Z,glass);}
                at(X,0,Z,mat);
                continue;
            }
            if(k>tier+1)continue;
            boolean gate=u<=1||v<=1;
            int split=tier/2;
            boolean balcony=tier>=9;
            boolean landing=balcony&&(k==split||k==split+1);
            int y=k-(balcony&&k>split?1:0);
            if(gate&&y<=4)continue;
            String facing=across?(x>0?"east":"west"):(z>0?"south":"north");
            if(y>=2&&(!gate||y>5))box(X,gate?5:1,Z,X,y-1,Z,bw);
            if(aisle){
                at(X,y,Z,landing&&k>split?"smooth_quartz":"smooth_quartz_stairs[facing="+facing+"]");
            }else if(k==1||k==tier+1){
                at(X,y,Z,k==1?bw:seat);
                if(k==tier+1)at(X,y+1,Z,lateral%6==0?light:glass);
            }else if(landing){
                at(X,y,Z,edge);
                if(k==split&&!gate&&lateral>5)at(X,y+1,Z,glass);
            }else{
                boolean band=k==tier-1||k==2&&tier>8;
                at(X,y,Z,(band?"smooth_quartz":id==26?"warped":s.design==1||id==25?"crimson":"polished_blackstone")+"_stairs[facing="+facing+"]");
                if(y>1&&!gate)at(X,y-1,Z,band?white:seat);
                seats++;
            }
        }
        p.note("Зрительские места",seats);
        p.note("Ярусы трибун",tier>=9?2:1);
        p.note("Входные тоннели",4);
        int a=rx-(id==25?6:2),b=rz-(id==25?7:2);
        if(id==25)athletics();
        else for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
            int u=Math.abs(x),v=Math.abs(z),X=m+x,Z=n+z;
            if(id==26){
                boolean circle=Math.round(Math.hypot(u-Math.max(2,a/2),v-b*2/3))==Math.min(4,a/3);
                at(X,0,Z,z==0||circle||v==b-2?"red_concrete":v==b/3?"blue_concrete":(x+z)%7==0?"light_blue_concrete":"packed_ice");
            }else{
                int half=Math.max(3,a/2),pen=Math.max(2,b/5);
                boolean lines=u==a||v==b||z==0||u<=half&&v==b-pen||u==half&&v>b-pen||Math.round(Math.hypot(u,v))==Math.min(6,a/3);
                at(X,0,Z,lines?paint:(z+100)/4%2==0?"green_concrete":"green_terracotta");
            }
        }
        for(int sign:new int[]{-1,1}){
            if(id!=25){
            int z=n+sign*(id==26?b-2:b),r=id==26?2:Math.min(4,a/2),h=id==26?2:4;
            String material=id==26?"red_concrete":white;
            for(int u:new int[]{-r,r})box(m+u,1,z,m+u,h,z,material);
            box(m-r,h,z,m+r,h,z,material);
            box(m-r,1,z+sign,m+r,h-1,z+sign,"iron_bars[east=true,west=true]");
            }
            int roofY=tier+(tier>=9?8:6);
            for(int v=-(rz-radius/2);v<=rz-radius/2;v++){
                int edgeX=m+sign*(m-3);
                if(s.canopy&&v%6==0&&Math.abs(v)>2&&!aisle(Math.abs(v),rz-radius))box(edgeX,1,n+v,edgeX,roofY,n+v,dark);
                if(id!=44&&s.detail>0&&s.canopy)for(int u=0;u<=tier;u++){
                    int y=roofY-u/6,X=edgeX-sign*u;
                    at(X,y,n+v,v%6==0?dark:u==tier||s.design==1&&u%5<2?seat:u%4==0?glass:white);
                    if(u==tier-1&&v%3==0)at(X,y-1,n+v,light);
                }
            }
            if(tier>=9&&s.detail>0){
                int X=m+sign*(m-4);
                for(int v:new int[]{-6,6}){
                    box(X-sign,roofY-5,n+v-3,X+sign,roofY-2,n+v+3,glass);
                    box(X-sign,roofY-5,n+v-3,X+sign,roofY-5,n+v+3,seat);
                    box(X-sign,roofY-2,n+v-3,X+sign,roofY-2,n+v+3,white);
                    p.note("Ложи");
                }
            }
            if(sign==1||d>=75)board(n+sign*(n-3),tier+(tier>=9?6:4),-sign);
            if(w>=57&&(id==24||id==44)){
                int X=m+sign*(rx-1);
                for(int j=-4;j<=4;j++){
                    at(X,1,n+j,"spruce_stairs[facing="+(sign==1?"east":"west")+"]");at(X,4,n+j,glass);
                    if(Math.abs(j)==4)box(X,2,n+j,X,3,n+j,white);
                }
                p.note("Скамейки команд");
            }
        }
        if(id==44)oval();
        if(id!=25)p.note("Ворота",2);
        if(s.detail>0)p.note("Крытые трибуны",2);
        if(s.fixtures)for(int u:new int[]{-1,1})for(int v:new int[]{-1,1})
            flood(m+u*(m-4),n+v*(n-5),tier+12);
        if(w>=65&&s.detail>0)for(int u:new int[]{-1,1})for(int v:new int[]{-1,1}){
            int x=m+u*(m-9),z=n+v*(n-4);
            if(p.get(x,1,z).equals("air")){Garden.kiosk(p,x,z,seat,white,false);p.note("Билетные кассы");}
        }
    }
    private void oval(){
        int top=tier+13;
        for(int x=-m;x<=m;x++)for(int z=-n;z<=n;z++){
            int u=Math.abs(x),v=Math.abs(z);
            int a=u-rx+radius,b=v-rz+radius;
            int k=(int)Math.round(Math.hypot(Math.max(0,a),Math.max(0,b))+Math.min(0,Math.max(a,b)))-radius;
            int x0=m+x,z0=n+z,t=a>b?v:u;
            if(k==tier+3){
                int first=u<4||v<4?6:1;
                box(x0,first,z0,x0,top,z0,t%4==0?white:t%4==2?dark:"light_blue_stained_glass");
                for(int y=7;y<top;y+=6)at(x0,y,z0,y==7&&t%4==1?light:white);
                if(u==4||v==4)box(x0,1,z0,x0,6,z0,seat);
            }
            if(k<0||k>tier+3||!s.canopy||s.detail==0)continue;
            int y=top+Math.min(k,tier+3-k)/4;
            boolean rib=t%6==0||k==0||k==tier+3||k%7==3;
            at(x0,y,z0,rib?white:(x+z)%2==0?glass:"light_blue_stained_glass");
            if(rib)at(x0,y-1,z0,k==0&&t%3==0?light:edge);
        }
        p.note("Входные арки",4);
        if(s.canopy&&s.detail>0)p.note("Кольцевая крыша");
    }
    void athletics(){
        int lanes=rx>=18&&rz>=21?3:2;
        int a=rx-lanes*3-1,b=rz-lanes*3-1;
        p.note("Беговые дорожки",lanes);
        // Keep the run-ups inside an inscribed rectangle even in a compact oval.
        int length=Math.max(3,(int)(b*.70));
        int left=m-Math.max(2,a/2),right=m+Math.max(2,a/3);
        box(left-1,0,n-length,left+1,0,n+length,"orange_terracotta");
        for(int side:new int[]{-1,1})
            box(left+side,0,n-length,left+side,0,n+length,paint);
        box(left-1,0,n+length-2,left+1,0,n+length,"smooth_sandstone");
        box(left-1,0,n+length-3,left+1,0,n+length-3,paint);
        p.note("Разбег и яма для прыжков в длину");
        int z=n-length/2;
        box(right-1,0,z-1,right+1,0,z+1,"blue_concrete");
        box(right-1,1,z-1,right+1,1,z,"light_blue_wool");
        for(int side:new int[]{-1,1})box(right+2*side,1,z+1,right+2*side,3,z+1,"iron_bars");
        box(right-2,3,z+1,right+2,3,z+1,"yellow_concrete");
        p.note("Прыжки в высоту");
        if(a>=7&&length>=5){
            int k=n+length-2;
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++){
                int r=(int)Math.round(Math.hypot(i,j));
                if(r<=2)at(right+i,0,k+j,r==2?paint:"polished_andesite");
            }
            for(int i=1;i<=Math.min(5,length-1);i++)for(int side:new int[]{-1,1})
                at(right+side*(1+i/3),0,k-2-i,paint);
            p.note("Сектор толкания ядра");
        }
    }
    void board(int z,int h,int sign){
        p.note("Табло");
        for(int u:new int[]{-5,5})box(m+u,1,z,m+u,h,z,dark);
        if(id==25){
            // Lane 2, illustrative 12.48 s. Reverse the pixel axis for
            // spectators facing the opposite end of the field.
            box(m-12,h,z,m+12,h+6,z,"black_concrete");
            box(m-12,h+6,z,m+12,h+6,z,"polished_blackstone");
            int[] values={2,1,2,4,8},x={-11,-5,-1,4,8};
            for(int k=0;k<5;k++)for(int i=0;i<3;i++)for(int j=0;j<5;j++)
                if(Digits.pixel(values[k],i,j))at(m+sign*(x[k]+i),h+5-j,z+sign,k==0?"yellow_concrete":light);
            box(m-sign*7,h+1,z+sign,m-sign*7,h+5,z+sign,"cyan_concrete");
            at(m+sign*3,h+1,z+sign,light);
            p.note("Время забега и дорожка");return;
        }
        box(m-6,h,z,m+6,h+6,z,"black_concrete");
        for(int u:new int[]{-4,2})for(int i=0;i<3;i++)for(int j=1;j<=5;j++)
            if(i==0||i==2||j==1||j==5)at(m+u+i,h+j,z+sign,light);
        at(m,h+2,z+sign,"yellow_concrete");at(m,h+4,z+sign,"yellow_concrete");
    }
    void flood(int x,int z,int h){
        box(x,1,z,x,h,z,dark);
        box(x-2,h,z,x+2,h+2,z,white);
        for(int i=-2;i<=2;i++)for(int j=0;j<=2;j++)if((i+j)%2==0)at(x+i,h+j,z,light);
        p.note("Прожекторные мачты");
    }
    void theatre(){
        int radius=Math.min(m-2,d-9),center=d-6;
        int podium=Math.max(5,radius/3),places=0;
        for(int u=-radius;u<=radius;u++)for(int v=2;v<=radius;v++){
            int r=(int)Math.round(Math.hypot(u,v));
            if(r>radius||r<=podium)continue;
            int x=m+u,z=center-v,y=1+(r-podium)/2;
            box(x,1,z,x,y,z,(r-podium)%2==0?edge:"sandstone");
            if((r-podium)%2==0&&Math.abs(u)>1&&Math.abs(Math.abs(u)-v)>1){
                at(x,y+1,z,"spruce_stairs[facing=north]");places++;
            }
            if(r==radius&&u%6==0&&s.fixtures)at(x,y+1,z,light);
        }
        box(m-podium,1,center-3,m+podium,1,center+2,"dark_oak_planks");
        box(m-podium,2,center+2,m+podium,6,center+2,"red_wool");
        for(int u=-podium-1;u<=podium+1;u++){
            int top=9-Math.abs(u)*3/(podium+1);
            box(m+u,top,center-3,m+u,top+1,center+3,roof);
            if(u%3==0)at(m+u,top-1,center-3,light);
            if(Math.abs(u)==podium)box(m+u,1,center-2,m+u,top,center-2,white);
        }
        p.note("Открытая сцена");p.note("Зрительские места",places);
        if(w>=43)for(int u:new int[]{-1,1}){box(m+u*(podium+2),1,center-2,m+u*(podium+3),5,center,"black_concrete");p.note("Акустические башни");}
        if(w>=55&&s.detail>0)for(int u:new int[]{-1,1}){
            Garden.kiosk(p,m+u*(m-4),4,accent,white,true);p.note("Буфеты");
        }
    }
}
