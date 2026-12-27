package ru.gorod;

/** Secondary structures around the primary use, at the same scale as the player. */
final class DistrictExtras extends Spaces {
    final String light;
    DistrictExtras(Plan p,Settings s){super(p,s);light=s.fixtures?"ochre_froglight":white;}
    void gardens(){
        if((s.detail==0&&s.gx()==0)||Math.min(w,d)<23)return;
        int many=Math.clamp((w-17)/10+(d-17)/12+(s.detail==2?2:0),1,8);
        if(id==7||id==9)many=Math.min(4,many);
        int x0=5,z0=5;
        int[][] anchors={{x0,d-1-z0},{w-1-x0,z0},{x0,z0},{w-1-x0,d-1-z0},
            {x0,n-6},{w-1-x0,n+6},{m+6,z0},{m-6,d-1-z0}};
        if(s.gx()>0||s.gz()>0){
            int pitchX=7+(s.gx()==0?5:s.gx()),pitchZ=7+(s.gz()==0?5:s.gz());
            int nx=(m-5)/pitchX,nz=(n-5)/pitchZ;
            var grid=new java.util.ArrayList<int[]>();
            int offsetX=m-5,offsetZ=n-5;
            if(m>=5+pitchX/2)offsetX=Math.max(5,Math.min(m-5,(pitchX+1)/2+1));
            if(n>=5+pitchZ/2)offsetZ=Math.max(5,Math.min(n-5,(pitchZ+1)/2+1));
            if(id==7||id==9){
                offsetX=Math.min(m-5,Math.max(5,m/2+pitchX/2-2));
                offsetZ=Math.min(n-5,Math.max(5,n/2+pitchZ/2-2));
            }
            for(int j=0;j<=nz;j++)for(int i=0;i<=nx;i++){
                for(int signX:new int[]{-1,1})for(int signZ:new int[]{1,-1}){
                    int x=m+signX*(offsetX+i*pitchX),z=n+signZ*(offsetZ+j*pitchZ);
                    if(x<5||x>w-6||z<5||z>d-6)continue;
                    grid.add(new int[]{x,z});
                }
            }
            anchors=grid.toArray(int[][]::new);
            many=Math.min(s.detail==2?24:12,Math.max(1,(w-5+pitchX-7)/pitchX)*Math.max(1,(d-5+pitchZ-7)/pitchZ));
        }
        int count=0;
        for(int[] at:anchors){
            if(count>=many)break;
            int x=at[0],z=at[1];
            if(Math.abs(x-m)<5||Math.abs(z-n)<5)continue;
            if((id==7||id==9)&&Math.hypot((Math.abs(x-m)-3)/(m*.57),(Math.abs(z-n)-3)/(n*.5))<1.15)continue;
            if(id==11&&Math.abs(x-m-Math.sin((z+(s.seed%21))*.21)*m*.38)<=4)continue;
            if(!available(x,z,4))continue;
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++)at(x+i,0,z+j,Math.abs(i)==3||Math.abs(j)==3?edge:tile);
            if(id!=7&&id!=9){
                int link=id==11?m+(int)Math.round(Math.sin((z+(s.seed%21))*.21)*m*.38):m;
                int dx=Integer.signum(link-x),end=x;
                while(end!=link&&p.get(end,1,z).equals("air"))end+=dx;
                if(end!=x)box(x,0,z-1,end,0,z+1,tile);
            }
            int kind=(count+(id==7||id==9?1:id==11?2:id==12||id==13?4:id==8?3:0))%8;
            switch(kind){
                case 0->pergola(x,z);
                case 1->{
                    for(int i:new int[]{-2,2})for(int j:new int[]{-2,2})box(x+i,1,z+j,x+i,4,z+j,"stripped_dark_oak_log");
                    for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++)at(x+i,5+(3-Math.max(Math.abs(i),Math.abs(j)))/2,z+j,roof);
                    if(s.benches)Garden.bench(p,x,z+2,2);
                    at(x,5,z,light);p.note("Чайный павильон");
                }
                case 2->{Garden.table(p,x,z,"yellow_wool");p.note("Место для пикника");}
                case 3->{
                    if(s.beds){
                        box(x-2,1,z-2,x+2,1,z+2,edge);box(x-1,2,z-1,x+1,2,z+1,FLOWER);
                        box(x,2,z,x,4,z,"cherry_log");box(x-2,5,z-2,x+2,5,z+2,"cherry_leaves[persistent=true]");p.note("Розарий");
                    }else pergola(x,z);
                }
                case 4->{Garden.kiosk(p,x,z,accent,white,true);p.note("Киоск");}
                case 5->{
                    box(x-2,1,z-2,x+2,1,z+2,white);
                    for(int i=1;i<=5;i++){at(x-2+i/2,i+1,z,"waxed_cut_copper");at(x+2-i/2,i+1,z,"oxidized_copper");}
                    at(x,7,z,light);p.note("Скульптура");
                }
                case 6->{
                    box(x-2,1,z-1,x+2,1,z+1,"oak_planks");box(x-2,2,z+1,x+2,3,z+1,"bookshelf");
                    box(x-3,4,z,x+3,4,z+2,"spruce_slab");p.note("Уличная библиотека");
                }
                default->{new Yard(p,s).play(x,z,6,3);}
            }
            count++;
        }
    }
    boolean available(int x,int z,int r){
        for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++)
            for(int y=1;y<=5;y++)if(!p.get(x+i,y,z+j).equals("air"))return false;
        return true;
    }
    void pergola(int x,int z){
        for(int i:new int[]{-2,2}){
            for(int j:new int[]{-2,2})box(x+i,1,z+j,x+i,4,z+j,"stripped_spruce_log");
            box(x+i,5,z-3,x+i,5,z+3,"spruce_planks");
        }
        for(int i=-3;i<=3;i+=2)box(x-3,6,z+i,x+3,6,z+i,"dark_oak_slab");
        if(s.benches)Garden.bench(p,x,z+2,2);
        if(s.beds)for(int j:new int[]{-3,3})box(x+j,1,z-2,x+j,2,z+2,BUSH);
        p.note("Пергола");
    }
    void sports(){
        int width=id==16?33:id==17?23:21,depth=id==16?49:id==17?33:31;
        int margin=s.detail==0?0:4;
        int cols=Math.max(1,(w+s.gx())/(width+s.gx())),rows=Math.max(1,(d+s.gz())/(depth+s.gz()));
        int a=s.gx()>0?Math.min(w,width):w/cols,b=s.gz()>0?Math.min(d,depth):d/rows;
        int fw=Math.min(width,a-(a>=width+margin?margin:0)),fd=Math.min(depth,b-(b>=depth+margin?margin:0));
        fw-=1-fw%2;fd-=1-fd%2;
        for(int i=0;i<cols;i++)for(int j=0;j<rows;j++){
            int x=s.gx()==0?(2*i+1)*w/(cols*2):(w-1-(cols-1)*(fw+s.gx()))/2+i*(fw+s.gx());
            int z=s.gz()==0?(2*j+1)*d/(rows*2):(d-1-(rows-1)*(fd+s.gz()))/2+j*(fd+s.gz());
            Settings sub=s.copy();sub.width=fw;sub.depth=fd;sub.benches=false;
            Plan child=new Plan();new Spaces(child,sub).court();
            p.paste(child,x-fw/2,0,z-fd/2,0);p.note(id==16?"Футбольные поля":id==17?"Баскетбольные площадки":"Теннисные корты");
            int span=Math.min(8,fd/3);
            int seats=Math.min(5,1+(a-fw)/2);
            if(s.benches)for(int u:new int[]{-1,1}){
                for(int r=0;r<seats;r++){
                    int X=x+u*(fw/2+r);
                    if(r>0)box(X,1,z-span,X,r,z+span,edge);
                    for(int v=-span;v<=span;v++)at(X,r+1,z+v,v%5==0?white:"spruce_stairs[facing="+(u<0?"west":"east")+"]");
                }
                p.note(seats>1?"Трибуны":"Скамейки команд");
            }
            if(s.detail>0&&a>=21&&b>=27){
                int X=x+fw/2,Z=z-fd/2+3;
                for(int v:new int[]{-2,2})box(X,1,Z+v,X,5,Z+v,dark);
                box(X,5,Z-2,X,8,Z+2,dark);
                for(int k:new int[]{-1,1})box(X,6,Z+k,X,7,Z+k,light);
                p.note("Табло");
            }
            if(s.detail>0&&b-fd>=10){
                Garden.kiosk(p,x,z+fd/2+2,accent,white,false);p.note("Пункт проката");
            }
            if(s.detail>0&&s.fixtures&&a>=25&&b>=33){
                for(int u:new int[]{-1,1})for(int v:new int[]{-1,1}){
                    int X=x+u*(fw/2-1),Z=z+v*(fd/2-1);
                    box(X,1,Z,X,8,Z,dark);box(X-1,9,Z,X+1,9,Z,light);p.note("Мачты освещения");
                }
            }
        }
    }
}
