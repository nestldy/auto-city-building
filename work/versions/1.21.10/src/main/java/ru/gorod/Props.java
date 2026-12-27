package ru.gorod;

/** Free-standing pieces for the site editor. Size is independent of the plot. */
final class Props {
    static final String[][] names={
        {"Берёза","Дуб","Ель","Сакура","Тёмный дуб","Акация","Пальма","Ива","Кипарис","Цветущая азалия","Сосна","Тополь"},
        {"Живая изгородь","Цветущая изгородь","Круглый куст","Кашпо из кирпича","Клумба с тюльпанами","Лаванда","Каменный сад","Пергола с зеленью","Островок с кустами","Ряд светящихся кашпо"},
        {"Скамейка","Лавка с подлокотниками","Стол для пикника","Столик с зонтом","Навес для кафе","Фруктовая лавка","Киоск с навесом","Велопарковка","Урна","Уличные часы","Светильник на тумбе","Фонарь с плитами","Парковый фонарь","Болларды","Арка с подсветкой","Питьевой фонтан","Скульптура «Кольцо»","Шезлонг","Песочница","Качели"}
    };
    static int count(int m){return m==8?Forest.COUNT:m>=5&&m<=7?names[m-5].length:0;}
    static String label(int m,int id){
        if(id<0||id>=count(m))throw new IllegalArgumentException("Нет такого объекта");
        return m==8?Forest.model(id).name():names[m-5][id];
    }
    static String species(int k){return switch(k){
        case 1->"birch";case 3,11->"spruce";case 4->"cherry";case 5->"dark_oak";case 6->"acacia";
        case 7->"jungle";case 8->"mangrove";case 9->"spruce";default->"oak";
    };}
    static String leaves(int k){return (k==10?"flowering_azalea":k==12?"birch":species(k))+"_leaves[persistent=true]";}
    static void tree(Plan p,int x,int z,int k,int size,boolean compact){
        int h=(compact?4:3)+size+(k==7||k==9||k==11||k==12?2:0);
        int radius=compact?1:1+size;
        String wood=species(k)+"_log",leaf=leaves(k);
        if(!p.get(x,1,z).equals("air"))return;
        p.set(x,0,z,"moss_block");p.fill(x,1,z,x,h,z,wood);
        if(k==7){
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                if(i==0&&j==0)continue;
                int len=radius-(i*j==0?0:1);
                for(int d=1;d<=len;d++){
                    int y=h+1-(d==len?1:0);
                    putLeaf(p,x+i*d,y,z+j*d,leaf);
                    if(len>1&&d==len)putLeaf(p,x+i*d,y-1,z+j*d,leaf);
                }
            }
            p.set(x,h+1,z,leaf);p.set(x,h+2,z,leaf);return;
        }
        if(k==9||k==12||k==3||k==11){
            int bottom=k==11?h-2:2,top=h+2;
            for(int y=bottom;y<=top;y++){
                int r=k==3||k==11?Math.min(radius,(top-y+2)/2):Math.min(radius,k==9?1:2);
                if(y==top||y==top-1&&k==9)r=0;
                for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
                    int v=i*i+j*j;
                    if(v>r*r+((y+1)%2))continue;
                    putLeaf(p,x+i,y,z+j,leaf);
                }
            }return;
        }
        if(!compact&&radius>1)for(int a:new int[]{-1,1})
            for(int j=1;j<radius;j++){
                p.set(x+a*j,h-1+j/2,z,wood+"[axis=x]");
                if(k!=1)p.set(x,h-1+j/2,z+a*j,wood+"[axis=z]");
            }
        for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++){
            int d=i*i+j*j;if(d>radius*radius+1)continue;
            boolean rim=d>(radius-1)*(radius-1);
            int lo=h-(k==6?0:rim?1:2),hi=h+(k==6?1:rim?1:k==1?3:2);
            if(k==8&&rim)lo=Math.max(2,h-2-Math.floorMod(i*7+j,3));
            if(k==5&&!rim)hi++;
            if(k==4&&rim)hi-=(i+j)&1;
            for(int y=lo;y<=hi;y++)putLeaf(p,x+i,y,z+j,leaf);
        }
    }
    private static void putLeaf(Plan p,int x,int y,int z,String leaf){
        if(p.get(x,y,z).equals("air"))p.set(x,y,z,leaf);
    }
    static Plan create(int m,int id,int size,int tint){
        if(m==8)return Forest.model(id).make(size,tint);
        label(m,id);size=Math.clamp(size,1,3);
        String color=new String[]{"cyan","red","yellow","blue","lime","orange","pink","purple"}[tint&7];
        Plan p=new Plan();
        if(m==5){tree(p,0,0,id+1,size,false);return p;}
        String dark="polished_blackstone_wall",seat="spruce_slab",lit="sea_lantern",grey="polished_andesite",trim="smooth_stone_slab";
        String green=Garden.BUSH,flower=Garden.FLOWER;
        if(m==6){
            int n=size;
            switch(id){
                case 0,1->{for(int i=-n;i<=n;i++){p.set(i,0,0,"moss_block");p.fill(i,1,0,i,n>2?2:1,0,id==0?green:flower);}}
                case 2->{p.set(0,0,0,"moss_block");for(int i=-n;i<=n;i++)for(int j=-n;j<=n;j++)
                    if(i*i+j*j<=n*n)p.fill(i,1,j,i,Math.max(1,n+1-(i*i+j*j)/n),j,green);}
                case 3->{p.fill(-n,1,0,n,1,0,"bricks");p.fill(-n,2,0,n,2,0,flower);}
                case 4,5->{for(int i=-n;i<=n;i++)for(int j=-1;j<=1;j++){
                    p.set(i,0,j,"moss_block");p.set(i,1,j,id==4?((i+j)%2==0?"red_tulip":"white_tulip"):"allium");}}
                case 6->{p.fill(-n,0,-1,n,0,1,"moss_block");p.set(-n,1,0,"andesite_slab");p.set(n,1,-1,grey);p.set(0,1,1,"mossy_cobblestone");
                    p.set(0,1,0,green);p.set(n,1,0,flower);}
                case 7->{for(int x:new int[]{-n-1,n+1})for(int z:new int[]{-1,1})p.fill(x,1,z,x,3,z,"dark_oak_fence");
                    for(int i=-n-1;i<=n+1;i++)for(int j=-1;j<=1;j++){
                        p.set(i,4,j,j==0?green:seat);if((i+j)%3==0)p.set(i,5,j,flower);}}
                case 8->{for(int i=-n;i<=n;i++)for(int j=-n;j<=n;j++){
                    int a=i*i+j*j;if(a<=n*n+1){p.set(i,0,j,"moss_block");p.set(i,1,j,a>=n*n?trim:(a%2==0?flower:green));}}}
                case 9->{for(int i=-n;i<=n;i+=2){p.set(i,1,0,lit);p.set(i,2,0,flower);}}
            }
        }else switch(id){
            case 0->p.fill(-size,1,0,size,1,0,"spruce_stairs[facing=north]");
            case 1->{Garden.bench(p,0,0,0);for(int a:new int[]{-2,2})p.set(a,1,0,grey);}
            case 2->{p.fill(-size,1,0,size,1,0,"spruce_planks");for(int a:new int[]{-2,2})p.fill(-size,1,a,size,1,a,seat);}
            case 3->Garden.table(p,0,0,color+"_wool");
            case 4,5->Garden.kiosk(p,0,0,color+"_wool","white_wool",id==5);
            case 6->{p.fill(-1,1,-1,1,1,1,grey);p.fill(-1,2,-1,1,3,-1,"spruce_planks");
                for(int i:new int[]{-1,1})p.fill(i,2,1,i,3,1,"iron_bars");
                p.fill(-2,4,-1,2,4,2,color+"_concrete");p.fill(-2,5,-1,2,5,1,trim);}
            case 7->{for(int i=-size;i<=size;i++)p.fill(i*2,1,0,i*2,1,1,"iron_bars");p.fill(-size*2,1,-1,size*2,1,-1,trim);}
            case 8->{p.set(0,1,0,color+"_concrete");p.set(0,2,0,"iron_trapdoor");}
            case 9->{p.fill(0,1,0,0,4,0,dark);p.fill(-1,5,0,1,7,0,"quartz_block");
                p.fill(0,6,0,1,6,0,"black_concrete");p.set(0,7,0,"black_concrete");p.fill(-1,8,0,1,8,0,"polished_blackstone_slab");}
            case 10->{p.set(0,1,0,grey);p.set(0,2,0,lit);p.set(0,3,0,trim);}
            case 11->StreetLights.place(p,0,0,1,0,6,grey);
            case 12->Garden.light(p,0,0,2);
            case 13->{for(int i=-size;i<=size;i++)p.set(i*2,1,0,dark);}
            case 14->{for(int a:new int[]{-2,2})p.fill(a,1,0,a,5,0,grey);p.fill(-2,6,0,2,6,0,lit);p.fill(-2,7,0,2,7,0,trim);}
            case 15->{p.set(0,1,0,"quartz_pillar");p.set(0,2,0,"water_cauldron[level=3]");p.set(0,2,-1,"andesite_wall");p.set(0,1,-1,grey);}
            case 16->{p.fill(-1,1,0,1,1,0,grey);for(int a:new int[]{-2,2})p.fill(a,3,0,a,5,0,color+"_concrete");
                for(int y:new int[]{2,6})p.fill(-1,y,0,1,y,0,color+"_concrete");}
            case 17->{p.fill(0,1,-1,0,1,0,seat);p.set(0,1,1,"spruce_stairs[facing=south]");}
            case 18->{p.fill(-size-1,1,-size-1,size+1,1,size+1,"oak_slab");p.fill(-size,0,-size,size,0,size,"sand");p.fill(-size,1,-size,size,1,size,"air");}
            case 19->{for(int i:new int[]{-2,2})p.fill(i,1,0,i,4,0,color+"_concrete");p.fill(-2,5,0,2,5,0,"spruce_log[axis=x]");
                for(int i:new int[]{-1,1})p.fill(i,2,0,i,4,0,"iron_bars");p.fill(-1,1,0,1,1,0,"spruce_slab[type=top]");}
        }
        return p;
    }
}