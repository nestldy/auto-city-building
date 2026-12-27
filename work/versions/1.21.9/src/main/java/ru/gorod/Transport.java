package ru.gorod;

import java.util.ArrayList;

/** Shared corridor geometry. Sample the same smoothed centreline for the
 * ballast, rail paths, bank revetments and the spacing of individual props. */
final class Transport {
    static final String[] GROUPS={"Улицы","Железные дороги","Станции и переезды","Мосты","Реки и каналы"};
    static final String[][] NAMES={
        {"Тихая улица","Бульвар","Проспект","Магистраль","Сланец и гранит","Велобульвар","Скоростная трасса","Улица с остановкой"},
        {"Пригородная","Электрифицированная","Грузовая линия","Городской трамвай"},
        {"Полустанок","Городская станция","Вокзал с галереей","Переезд","Депо","Крытый перрон"},
        {"Каменный мост","Подвесной мост","Ж/д виадук","Ж/д фермы","Пешеходный","Деревянный"},
        {"Природная река","С тротуаром","Каменный канал","Набережная","Дощатый настил","Речной парк"}
    };
    static int icon(int family,int id){
        int result=Designs.ICONS+id;
        for(int i=0;i<family;i++)result+=NAMES[i].length;
        return result;
    }
    static String name(Settings s){return NAMES[s.network][s.variant];}
    static void profile(Settings bridge,Settings road){
        bridge.bridgeStyle=road.variant;bridge.walk=Math.max(1,road.walk);bridge.lanes=road.lanes;
        bridge.lamp=road.lamp;bridge.spacing=road.spacing;bridge.fixtures=road.fixtures;
        bridge.grass=road.grass;bridge.sidewalk=road.sidewalk;
        bridge.marking=road.marking;bridge.divider=road.divider;
        System.arraycopy(road.materials,12,bridge.materials,12,4);
    }
    static void profile(Settings s,int id){
        Settings road=new Settings();preset(road,0,id);profile(s,road);
    }
    static void preset(Settings s,int group,int id){
        s.mode=1;s.network=group;s.variant=id;
        s.materials=new String[16];java.util.Arrays.fill(s.materials,"");
        s.bend=(group==1||group==4)?s.bend==4?4:0:group==0?s.bend:0;
        s.fixtures=true;s.trees=true;s.benches=true;s.canopy=true;s.signs=true;s.edge=true;
        s.tree=1;s.lamp=1;s.grass=0;s.sidewalk=3;s.crosswalk=true;s.walk=4;
        s.spacing=14;s.planting=14;s.tracks=2;
        if(group==0){
            s.lanes=new int[]{2,2,4,6,2,4,6,2}[id];s.walk=new int[]{3,6,4,3,5,6,2,6}[id];
            s.marking=new int[]{0,0,1,1,0,1,1,0}[id];s.divider=new int[]{0,3,2,1,0,2,1,0}[id];
            s.lamp=new int[]{1,5,4,6,2,6,4,1}[id];s.trees=id!=3&&id!=6;
            if(id==4){s.materials[13]="deepslate_tiles";s.materials[15]="polished_diorite";}
            if(id==5)s.detail=2;
            if(id==6){s.crosswalk=false;s.spacing=26;}
            if(id==7)s.spacing=20;
        }else if(group==1){
            s.tracks=new int[]{1,2,3,2}[id];s.walk=id==3?4:1;
            s.canopy=id==1||id==3;s.trees=id==3;
        }else if(group==2){
            s.tracks=new int[]{1,2,2,2,3,2}[id];s.walk=id==3?9:6;s.canopy=id!=3;
            s.lanes=2;
            if(id==3){s.autoProfile=true;profile(s,0);}
        }else if(group==3){
            s.deckHeight=new int[]{5,6,7,5,5,3}[id];s.span=id==2?13:20;
            s.walk=id<2?3:id<4?2:id==4?3:2;s.lanes=2;
            s.materials[12]=id==5?"spruce_planks":"smooth_stone";
            s.length=Math.max(s.length,48);
            if(id<2)profile(s,s.bridgeStyle);
        }else{
            s.waterWidth=new int[]{15,13,9,21,13,17}[id];s.waterDepth=new int[]{5,5,4,7,4,6}[id];
            s.walk=new int[]{4,4,3,6,4,6}[id];s.lamp=id==2?0:1;s.tree=id==5?4:2;
            s.fixtures=id!=0;s.trees=id!=2&&id!=4;s.edge=id>=2&&id!=5;
            if(id==4)s.materials[12]="spruce_planks";
            if(id==2)s.materials[12]="bricks";
        }
        s.clamp();
    }
    static int width(Settings s){
        int edge=(s.tracks-1)*3;
        if(s.river())return s.waterWidth+s.walk*2;
        if(s.bridge()){
            if(s.variant<2)return 4*s.lanes+1+2*Math.max(s.walk,1)+(s.divider>0&&s.lanes%2==0?2:0);
            if(s.variant>=4)return 2*Math.max(1,s.walk)+1;
            return 2*(edge+2+Math.max(1,s.walk))+1;
        }
        if(s.network==2)return 2*(edge+2+Math.max(s.variant==3?8:5,s.walk))+1;
        return 2*(edge+2+s.walk)+1;
    }
    static int gauge(Settings s){return s.river()?s.waterWidth:s.byRail()?s.tracks:s.bridge()&&s.variant>=4?s.walk:s.lanes;}
    static String unit(Settings s){return s.river()?"Русло":s.byRail()?"Пути":s.bridge()&&s.variant>=4?"Настил":"Полосы";}
    static void resize(Settings s,int step){
        if(s.river())s.waterWidth+=step*2;
        else if(s.byRail())s.tracks+=step;
        else if(s.bridge()&&s.variant>=4)s.walk+=step;
        else s.lanes+=step;
    }
    static void palm(Plan p){
        p.set(0,0,0,"moss_block");p.fill(0,1,0,0,6,0,"jungle_log");
        String leaf="jungle_leaves[persistent=true]";
        for(int r=0;r<4;r++)for(int k=1;k<=2;k++)
            p.set(Plan.rx(k,0,r),8-k,Plan.rz(k,0,r),leaf);
        p.fill(-1,7,-1,1,7,1,leaf);p.set(0,8,0,leaf);
    }
    static void streetDetail(Plan p,Settings s,int road,int half){
        if(s.length<14||!s.signs&&s.variant==6)return;
        int n=s.length/2;
        var decor=new Plan();
        if(s.variant==6&&s.walk>0){
            for(int side:new int[]{1,-1}){
                int x=(road+1)*side;
                decor.fill(x,1,n,x,8,n,"andesite_wall");
                int a=side*road/2;
                decor.fill(a-3,7,n-1,a+3,10,n-1,"green_concrete");
                decor.fill(a-3,10,n-1,a+3,10,n-1,"white_concrete");
                for(int i=-1;i<=1;i++)decor.set(a+i,8+Math.abs(i),n-1,"white_concrete");
                decor.set(a,7,n-1,"white_concrete");decor.set(a,9,n-1,"sea_lantern");
            }
            decor.fill(-road-1,8,n,road+1,8,n,"polished_andesite");
            p.note("Указатели над дорогой");
        }else if((s.variant==7||s.variant==4)&&s.walk>=4){
            if(s.canopy){
                for(int k:new int[]{-3,3})decor.fill(half-1,1,n+k,half-1,4,n+k,"polished_blackstone_wall");
                decor.fill(half-1,1,n-2,half-1,3,n+2,"light_blue_stained_glass");
                decor.fill(half-3,4,n-3,half,4,n+3,"cyan_concrete");
                decor.fill(half-3,4,n-2,half-1,4,n+2,"light_blue_stained_glass");
                decor.fill(half-3,4,n-1,half-3,4,n+1,"sea_lantern");
                decor.fill(half-3,3,n+3,half-1,3,n+3,"blue_concrete");
                decor.set(half-2,3,n+3,"white_concrete");
                p.note("Павильон остановки");
            }
            if(s.benches){Garden.bench(decor,half-2,n,1);Garden.bench(decor,-half+2,n,3);}
            for(int k:new int[]{-3,3})decor.set(-half+2,1,n+k,Garden.FLOWER);
        }else return;
        StreetLights.tree(p,0,0,decor);
    }

    record Point(int x,int z){}
    record Frame(double x,double z,double nx,double nz,double distance){
        Point at(double offset){return new Point((int)Math.round(x+nx*offset),(int)Math.round(z+nz*offset));}
    }
    static ArrayList<Frame> samples(Plan p){
        var out=new ArrayList<Frame>();double total=0;
        for(int k=1;k<p.spine.size();k++){
            var a=p.spine.get(k-1);var b=p.spine.get(k);
            double dx=b[0]-a[0],dz=b[1]-a[1],len=Math.hypot(dx,dz);
            if(len<.001)continue;
            int n=(int)Math.ceil(len*3);
            for(int j=k==1?0:1;j<=n;j++){
                double f=(double)j/n;
                out.add(new Frame(a[0]+dx*f,a[1]+dz*f,dz/len,-dx/len,total+f*len));
            }
            total+=len;
        }
        return out;
    }
    final Plan p;final Settings s;final Rivers river;final Railway rail;
    Transport(Plan p,Settings s){
        this.p=p;this.s=s;river=s.river()?new Rivers(p,s):null;rail=river==null?new Railway(p,s):null;
    }
    void cell(int x,int z,int d,int t){
        if(river!=null)river.cell(x,z,d,t);else rail.cell(x,z,d,t);
    }
    void finish(){
        var points=samples(p);
        if(river!=null)river.finish(points);else rail.finish(points);
    }
}
