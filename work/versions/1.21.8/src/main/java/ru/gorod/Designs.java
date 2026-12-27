package ru.gorod;



/** Shared definitions used by the library, preview, saved projects and server. */
final class Designs {
    static final int FIRST_GROUP=52;
    static boolean groupId(int style){return style>=FIRST_GROUP&&style<60;}
    static int newIcon(int mode,int id,int v){
        int index=mode==3?12+id-42:mode==4?36:id-60;
        return Transport.icon(Transport.GROUPS.length,0)+4*index+v;
    }
    static final String[] COURTS={"Без двора","Тихий сад","Игровой двор","Двор с фонтаном","Спортивный двор","Сад камней","Кафе и перголы","Двор с парковкой","Променад"};
    static final String[] FORMS={"Уличный ряд","Два крыла","Замкнутый двор","Два ряда","Отдельные башни"};
    static final String[] DISTRICTS={"Старый город","Семейный район","Деловой центр","Культурный центр","Торговый район","Жилой массив","Зелёный квартал","Вокруг площади"};
    static final int[][] GROUPS={
        {1,2,1,6,5,1}, {2,5,2,7,2,6}, {5,6,1,2,7,3}, {3,7,3,2,3,7},
        {4,4,4,4,4,4}, {0,0,0,0,0,0}, {8,10,9,13,11,12}, {6,7,5,1,3,2}
    };
    // Preserve the saved 1..16 face indices. The eight group presets are not individual facades.
    static int faceId(int i){return i<=16?35+i:60+i-17;}
    static final String[] FACES=new String[17+Catalog.HOMES.length-60];
    static {
        FACES[0]="Как в проекте";
        for(int i=1;i<FACES.length;i++)FACES[i]=Catalog.HOMES[faceId(i)].name();
    }
    static void group(Settings s,int id){
        var it=Catalog.HOMES[id];int i=id-FIRST_GROUP;
        s.style=id;s.design=0;s.width=it.width();s.depth=it.depth();s.floors=it.floors();
        s.rowCount=1;s.shape=s.roof=s.theme=s.ground=s.attic=0;
        s.sections=new int[]{5,4,4,4,5,2,2,5}[i];
        s.arrangement=new int[]{0,2,1,3,0,3,4,0}[i];
        s.court=new int[]{8,3,6,1,5,2,1,6}[i];
        s.spacingHomes=i==6?8:i==5?4:0;
        s.mix=i!=5;s.fronts=new int[Settings.SLOTS];s.heights=new int[Settings.SLOTS];s.clamp();
    }
    static int defaultFace(Settings s,int index){
        if(!s.group())return s.style;
        int offset=switch(index/6){case 1->s.arrangement==4?s.sections:1;case 2->2;case 3->4;default->0;};
        return 36+GROUPS[s.style-FIRST_GROUP][(index%6+offset)%6];
    }
    static int houseDepth(Settings s){
        boolean back=s.arrangement>=2;
        return Math.min(back?s.arrangement==4?22:15:21,(s.depth-6-15)/(back?2:1));
    }
    static int wingCount(Settings s){
        int length=s.depth-6-houseDepth(s)*(s.arrangement>=2?2:1);
        return Math.max(1,length/13);
    }
    static int[] sides(Settings s){
        return switch(s.arrangement){
            case 1->new int[]{0,2,3};case 2->new int[]{0,1,2,3};
            case 3,4->new int[]{0,1};default->new int[]{0};
        };
    }
    static void district(Settings s,int id){
        int[][] uses={{0,0,0,0},{0,3,12,0},{7,11,8,7},{14,13,17,0},{6,10,11,8},{0,0,0,0},{0,1,0,2},{14,0,10,0}};
        int[][] faces={{37,38,41,42},{36,36,36,36},{50,47,45,46},{38,43,37,38},{43,42,37,39},{36,36,36,36},{45,45,44,45},{41,39,42,37}};
        s.services=new int[4];s.frontVariants=new int[4];s.yards=new int[4];
        s.mode=2;s.design=id;s.detail=2;s.frame=s.windows=s.porch=s.rail=s.cornice=s.ground=s.terrace=s.attic=0;s.plots=uses[id].clone();s.style=faces[id][0];s.shape=s.theme=s.roof=0;
        s.floors=new int[]{4,5,10,4,4,5,8,5}[id];s.width=id==5?27:23;s.depth=17;
        s.mix=false;s.court=new int[]{6,2,0,3,0,4,5,1}[id];
        s.clearX=5;s.clearZ=s.court==0?5:12;s.separate=true;
        s.lanes=id==2?4:2;s.walk=4;s.lamp=id==0?5:4;s.trees=s.fixtures=true;
        for(int j=0;j<4;j++){s.fronts[j]=faces[id][j]-35;s.heights[j]=s.plots[j]!=0?0:id==5?5:s.floors-(j%2);}
        s.clamp();
    }
    static String[] options(int mode,int id){
        if(mode==2)return DISTRICTS;
        if(mode==1)return new String[]{"Тихая улица","Бульвар","Проспект","Магистраль"};
        if(mode==4){
            if(id==20)return new String[]{"Городская","У магазина","У стадиона","Без машин"};
            if(id==24||id==25||id==26||id==44)return new String[]{"Клубная арена","Красная трибуна","Большой стадион","Открытые трибуны"};
            if(id==15)return new String[]{"Для малышей","Семейная","Игровой парк","Двор у дома"};
            return new String[]{"Городской","Зелёный","Парадный","Камерный"};
        }
        if(mode==3&&id>=42)return new String[]{"Исходный","Светлый","Графитовый","Лазурный"};
        if(mode==3)return switch(id){
            case 0,1,39->new String[]{"Городская","С приёмным крылом","Медицинская башня","Стеклянный холл"};
            case 16,40->new String[]{"Полицейское бюро","С башней","Патрульная база","Штаб с атриумом"};
            case 32,41->new String[]{"Гранд-опера","С колоннадой","Камерный театр","Золотой зал"};
            case 8,36->new String[]{"Гипермаркет","Торговая галерея","Павильон","Витражный зал"};
            case 11,37->new String[]{"Классический","Городской отель","Высотный","Террасный"};
            default->new String[]{"Основной","С крыльями","Высокий корпус","Панорамный"};
        };
        if(groupId(id))return new String[]{"Исходный","С крыльями","Внутренний двор","Две линии"};
        if(id==36||id==1)return new String[]{"Исходный","Панельный","Секционный","С лоджиями"};
        if(id>=44)return new String[]{"Исходный","Пентхаус","Высотный","С террасами"};
        return switch(Catalog.HOMES[id].group()){
            case 1->new String[]{"Семейный","С верандой","С мансардой","С панорамой"};
            case 2->new String[]{"Классика","С лавками","Мансардный","Парадный"};
            case 4->new String[]{"Оригинал","Пентхаус","Высотный","С террасами"};
            default->new String[]{"Городской","С витринами","Сад на крыше","Панорамный"};
        };
    }
    static void select(Settings s,int id,int v){
        int mode=s.mode;
        if(mode==2){district(s,v);return;}
        s.corners=s.balconyStep=s.shape=s.theme=s.roof=s.frame=s.ground=s.attic=s.mural=s.cornice=s.pitch=s.rail=s.terrace=s.porch=s.windows=0;
        s.rowCount=1;s.detail=2;s.balconies=true;s.court=0;s.mix=true;
        Catalog.pick(s,id);s.design=v;
        if(mode==0){
            if(s.group()){
                if(v!=0){s.arrangement=v;s.court=new int[]{0,2,3,6}[v];s.spacingHomes=0;}
                if(v==1)s.sections=3;
                if(v==2){s.depth=Math.max(57,s.depth);s.sections=4;if(id==53){s.sections=5;s.court=5;s.width+=8;}}
                if(v==3){s.sections=5;s.depth=Math.max(s.depth,55);}
            }else{
                boolean tall=Catalog.HOMES[id].group()==4||id>=44&&id<52;
                switch(v){
                    case 1->{s.ground=1;s.theme=tall?2:3;s.porch=3;s.rail=1;s.cornice=2;s.attic=3;s.width+=4;s.floors+=1;}
                    case 2->{s.theme=tall?5:6;s.roof=tall?4:2;s.frame=2;s.pitch=2;s.floors+=tall?6:1;s.width+=6;s.depth+=2;}
                    case 3->{s.theme=tall?1:4;s.windows=3;s.terrace=2;s.rail=2;s.porch=2;s.width+=2;s.floors+=2;s.roof=4;if(id<36)s.shape=tall?13:8;}
                }
                if(Catalog.HOMES[id].group()==3&&id<44&&v==2)s.roof=4;
                if(id==36||id==1){
                    if(v==1){s.theme=1;s.ground=s.attic=0;s.roof=1;}
                    if(v==2){s.width=Math.max(39,s.width);s.roof=1;s.theme=6;}
                    if(v==3){s.theme=7;s.roof=1;s.balconyStep=1;}
                }
            }
        }else if(mode==3){
            s.layout=new int[]{0,2,3,1}[v];s.canopy=s.signs=true;
            if(v==1){s.width+=8;s.depth+=2;s.theme=(id==16||id==40)?5:1;s.cornice=2;}
            if(v==2){s.width-=4;s.floors+=3;s.theme=id==0||id==39?5:2;s.windows=1;}
            if(v==3){s.floors+=1;s.windows=3;s.theme=5;s.width+=4;s.depth+=4;}
        }else if(mode==4){
            s.paving=new int[]{0,3,1,2}[v];s.pattern=new int[]{0,2,3,4}[v];
            s.width+=new int[]{0,6,16,-6}[v];s.depth+=new int[]{0,4,16,-4}[v];
            s.density=new int[]{1,2,3,0}[v];s.canopy=v!=3;s.cars=v!=3;s.tree=new int[]{1,4,3,2}[v];
            s.beds=s.trees=v!=3;s.lamp=new int[]{1,5,6,0}[v];s.edge=v!=1;
            if(id==0)s.width=new int[]{5,7,11,3}[v];
        }else if(mode==1){
            s.lanes=new int[]{2,2,4,6}[v];s.walk=new int[]{3,6,4,3}[v];s.marking=v>=2?1:0;
            s.divider=new int[]{0,3,2,1}[v];s.lamp=new int[]{1,5,4,6}[v];s.trees=v!=3;
            s.length=Math.max(s.length,45);
        }
        s.clamp();
    }
    static int art(int mode,int i,int v){
        if(mode==2)return 544+v;
        if(mode==0&&i>=60||mode==3&&i>=42||mode==4&&i==44)return newIcon(mode,i,v);
        if(v==0)return Catalog.icon(mode,i);
        int start=switch(mode){case 0->0;case 1->60;case 3->66;default->108;};
        return 561+3*(start+i)+v-1;
    }
    static final int ICONS=561+3*152;
}
