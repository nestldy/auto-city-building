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
        radius=id==25?rx:Math.max(4,Math.min(rx,rz)/3);
    }
    void build(){
        if(id==27){theatre();return;}
        int seats=0;
        for(int x=-m;x<=m;x++)for(int z=-n;z<=n;z++){
            int u=Math.abs(x),v=Math.abs(z),a=u-rx+radius,b=v-rz+radius;
            int k=(int)Math.round(Math.hypot(Math.max(0,a),Math.max(0,b))+Math.min(0,Math.max(a,b)))-radius;
            int X=m+x,Z=n+z;
            if(k<=0){
                String mat=id==26?"packed_ice":id==25?"red_terracotta":"green_terracotta";
                if(id==25&&k>=-5)mat=k%2==0?paint:"red_terracotta";
                if(id==26&&k==0){at(X,1,Z,white);at(X,2,Z,glass);}
                at(X,0,Z,mat);
                continue;
            }
            if(k>tier+1)continue;
            boolean gate=u<=2||v<=2;
            boolean aisle=gate||(a<=0&&u%10==0)||(b<=0&&v%10==0);
            boolean gap=tier>=9&&k==tier/2;
            int y=k+(tier>=9&&k>tier/2?2:0);
            if(gate&&k>1&&y<5)continue;
            if(k==1||k==tier+1){
                if(!gate||y>=5)box(X,gate?5:1,Z,X,y,Z,k==1?bw:Math.floorMod(x+z,5)==0?seat:white);
                if(k==tier+1)at(X,y+1,Z,gate?light:glass);
                continue;
            }
            if(!gate||y>5)box(X,gate?5:1,Z,X,y-1,Z,bw);
            if(gap||aisle){
                at(X,y,Z,gap?edge:white);
                if(gap)at(X,y+1,Z,glass);
            }else{
                String facing=a>b?(x>0?"east":"west"):(z>0?"south":"north");
                boolean band=k%5==1||Math.floorMod((u+v)/4,9)==0;
                at(X,y,Z,(band?"smooth_quartz":id==26?"warped":s.design==1||id==25?"crimson":"polished_blackstone")+"_stairs[facing="+facing+"]");
                at(X,y-1,Z,band?white:seat);seats++;
            }
        }
        p.note("Зрительские места",seats);
        p.note("Ярусы трибун",tier>=9?2:1);
        p.note("Входные тоннели",4);
        int a=rx-(id==25?6:2),b=rz-(id==25?7:2);
        if(id==25)b=Math.max(6,rz-radius+1);
        for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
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
        if(id==25){
            p.note("Беговые дорожки",3);
            for(int j=0;j<6;j++)at(m+rx-j,0,n,paint);
            if(a>9)for(int side:new int[]{-1,1})box(m+side*(a-2),1,n-3,m+side*(a-2),1,n+3,"yellow_terracotta");
        }
        for(int sign:new int[]{-1,1}){
            int z=n+sign*(id==26?b-2:b),r=id==26?2:Math.min(4,a/2),h=id==26?2:4;
            String material=id==26?"red_concrete":white;
            for(int u:new int[]{-r,r})box(m+u,1,z,m+u,h,z,material);
            box(m-r,h,z,m+r,h,z,material);
            box(m-r,1,z+sign,m+r,h-1,z+sign,"iron_bars[east=true,west=true]");
            int roofY=tier+(tier>=9?8:6);
            for(int v=-(rz-radius/2);v<=rz-radius/2;v++){
                int edgeX=m+sign*(m-3);
                if(s.canopy&&v%6==0&&Math.abs(v)>2)box(edgeX,1,n+v,edgeX,roofY,n+v,dark);
                if(s.detail>0&&s.canopy)for(int u=0;u<=tier;u++){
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
            if(w>=57&&id!=26){
                int X=m+sign*(rx-1);
                if(id==25)X=m+sign*(a-1);
                for(int j=-4;j<=4;j++){
                    at(X,1,n+j,"spruce_stairs[facing="+(sign==1?"east":"west")+"]");at(X,4,n+j,glass);
                    if(Math.abs(j)==4)box(X,2,n+j,X,3,n+j,white);
                }
                p.note("Скамейки команд");
            }
        }
        p.note("Ворота",2);
        if(s.detail>0)p.note("Крытые трибуны",2);
        if(s.fixtures)for(int u:new int[]{-1,1})for(int v:new int[]{-1,1})
            flood(m+u*(m-4),n+v*(n-5),tier+12);
        if(w>=65&&s.detail>0)for(int u:new int[]{-1,1})for(int v:new int[]{-1,1}){
            int x=m+u*(m-9),z=n+v*(n-4);
            if(p.get(x,1,z).equals("air")){Garden.kiosk(p,x,z,seat,white,false);p.note("Билетные кассы");}
        }
    }
    void board(int z,int h,int sign){
        p.note("Табло");
        for(int u:new int[]{-4,4})box(m+u,1,z,m+u,h,z,dark);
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