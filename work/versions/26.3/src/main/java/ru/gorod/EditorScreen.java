package ru.gorod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import com.mojang.blaze3d.platform.InputConstants;
import static ru.gorod.GorodClient.settings;
import static ru.gorod.GorodClient.STYLES;
import static ru.gorod.GorodClient.ROADS;

final class EditorScreen extends Screen {
    private static final int BASE=0xff0a0c13, PANEL=0xff10131c, BORDER=0xff292f3e,
        FIELD=0xff191e2a, HOVER=0xff282f44, ON=0xff414fb0, MINT=0xff92aeff,
        INK=0xffffffff, TEXT=0xffe7eaf6, MUTED=0xff939eb6, PALE=0xffbbc5de;
    private static final String[] MODES={"Жильё","Дороги","Квартал","Здания","Среда","Природа"};
    private static final String[] SHAPES={"Авто","Коробка","Подиум","2 башни","Г","3 башни","Крест","Т","П","Н","Секции","Двор","Круг","Ярусы","Волна","Блоки"};
    private static final String[] ROOFS={"Авто","Плоская","Скатная","Шпиль","Сад на крыше"};
    private static final String[] MURALS={"Авто","Без узора","Шевроны","Солнце","Номер","Глухой","Пояса","Орнамент"};
    private static final String[] MARKINGS={"Пунктир","Жёлтая ось","Без линий","Белая ось"};
    private static final String[] PARTS={"Стены","Отделка","Окна","Крыша","Цоколь","Акцент","Углы","Узор I","Узор II","Узор III","Карниз","Балкон","Плитка","Асфальт","Бордюр","Разметка"};
    private static final int TOP=30, FOOT=36;
    private final Preview preview=new Preview(),inset=new Preview(),overlayPart=new Preview();
    private Plan plan;
    private Request base;
    private HistoryPage history;
    private String searchText="";
    private boolean typing;
    private HistoryPage.Row selected;
    private long rename;
    private static final int[] MAP_COLOUR={0xff727790,0xff949bc3,0xff697494,0xff67ada1,0xff45856a,0xffe6b56f,0xff528ef1,0xff796b91};
    private Settings originalSettings;
    EditorScreen(HistoryPage page){super(Component.literal("Город • История"));history=page;searchText=page.query();
        if(!page.rows().isEmpty())selected=page.rows().getFirst();}
    EditorScreen(Request packet,Plan area,Settings previous){
        super(Component.literal("Город • Импорт"));base=packet;plan=area;originalSettings=previous;
        layout=new Layout();layout.layer=1;layout.note="Участок из мира  ·  Изменения применятся после подтверждения";
    }
    EditorScreen(Request base){this();this.base=base;}
    private final List<Hit> actions=new ArrayList<>();
    private record Hit(int x,int y,int w,int h, Runnable click, Runnable other) {
        boolean has(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    private int w,h,left,right,pane,mx,my,tab,first,shown,row,part=-1,matRow,matCols,matRows,modalX,modalY;
    private double yaw,pitch,zoom;
    private float scale;
    private boolean drag,paint=true,markers=true,dimensions=true,previewing,dragged;
    private Sequence tape;
    private long playback;
    private int cut=-1,handle=-1,hx,hy,hv,hoverRole=-1,rolePage,filterTab,group=-1;
    private String hint="";
    private final java.util.List<int[]> entrances=new ArrayList<>();
    static final java.util.Set<String> favorites=new java.util.LinkedHashSet<>();
    static final java.util.List<String> recent=new ArrayList<>();
    private record Drop(int x,int y,int width,String[] choices,int value,IntConsumer change){}
    private Drop drop;
    private double axisX,axisY;
    private int exposed(){return cut<0?settings.floors:Math.min(cut,settings.floors);}
    private static final String[] SPEED={"Обычная","Быстрая","Медленная","Сразу"};
    private static final String[] PAVING={"Гладкий камень","Асфальт","С бордюром","Плитка полосами","Кирпичная"};
    private static final String[] LAMPS={"На столбе","Консольный","Бульварный","Парковый","Дорожный","Ретро","Двойной с плитами"};
    private static final String[] TREES={"Смешанные","Берёза","Дуб","Ель","Сакура","Тёмный дуб","Акация","Пальма","Ива","Кипарис","Азалия","Сосна","Тополь"};
    private static final String[] DIVIDE={"Нет","Бордюр","Газон","Изгородь"};
    private static final String[] PAINT_FILTER={"Все","По цвету","Семейство","Недавние","Избранное"};
    private boolean buildMenu,seamMenu,help,editSeed,shelf,inventory;
    private boolean binding;
    private String bindingHint="";
    private void menuKey(com.mojang.blaze3d.platform.InputConstants.Key next){
        var open=GorodClient.open;
        for(var other:minecraft.options.keyMappings){
            if(other!=open&&!other.isUnbound()&&other.saveString().equals(next.getName())){
                bindingHint="Занято · "+Component.translatable(other.getName()).getString();
                binding=false;return;
            }
        }
        open.setKey(next);
        net.minecraft.client.KeyMapping.resetMapping();
        minecraft.options.save();
        binding=false;bindingHint="Сохранено";
    }
    private static final String[] DETAIL={"Свободно","Обычно","Плотно"};
    private int contentsPage;
    private boolean keepCounts;
    private int category,replaceSlot=-1;
    private static final int[] ORDER={0,1,3,4,5,2};
    private String seedText="";
    private static final Settings[] drafts=new Settings[6];
    private IntConsumer slider;
    private GuiGraphicsExtractor g;
    private String filter="",error="";
    private List<Block> blocks=List.of();
    private final List<Block> catalog=Materials.catalog();
    private String[] palette;
    EditorScreen(){
        super(Component.literal("Город • Архитектор"));
        resetView(); rebuild();
        first=Math.max(0,Catalog.current(settings)-2);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){preview.close();inset.close();overlayPart.close();if(originalSettings!=null)settings=originalSettings;else if(history==null)GorodClient.save();}
    @Override public void extractBackground(GuiGraphicsExtractor ctx,int mouseX,int mouseY,float delta){}
    private void resetView(){
        yaw=settings.mode==0?28:32;pitch=settings.group()?34:settings.mode==0?19:36;zoom=1;
    }
    private void rebuild(){
        settings.clamp();error="";previewing=false;cut=-1;entrances.clear();hoverRole=-1;
        try{
            palette=Buildings.palette(settings);
            plan=Projects.generate(settings);
            tape=new Sequence(settings,plan);
            if(settings.building())plan.forEach((x,y,z,b)->{
                if(y==1&&b.contains("_door[")&&b.contains("half=lower"))entrances.add(new int[]{x,z,b.contains("south")?1:-1});
            });
        }catch(Exception e){
            Gorod.LOG.warn("Could not generate preview",e);plan=null;
            error="Уменьши размеры проекта";
        }
    }
    private void mode(int id){
        if(settings.mode==id)return;
        base=null;
        GorodClient.rememberRoad();drafts[settings.mode]=settings.copy();
        boolean series=settings.repeated;int pavingLimit=settings.paveGap;
        settings=id==1?GorodClient.recallRoad(GorodClient.roadFamily,settings.seed):drafts[id]!=null?drafts[id].copy():Catalog.fresh(id,settings.seed);
        settings.repeated=series;settings.paveGap=pavingLimit;
        resetLibrary();
    }
    private void resetLibrary(){
        tab=category=rolePage=0;first=Math.max(0,Catalog.current(settings)-2);
        resetView();rebuild();
    }
    private void newVariant(){GorodClient.randomize();rebuild();}
    private void prepare(){
        if(plan==null)return;
        minecraft.gui.setScreen(null);GorodClient.begin();
    }
    private void undo(){minecraft.gui.setScreen(null);GorodClient.undo();}
    private void style(int i){
        if(settings.mode==0&&settings.style!=i)settings.shape=0;
        if(i!=Catalog.current(settings))base=null;
        Catalog.pick(settings,i);
        resetView();rebuild();
    }
    private void rect(int x,int y,int width,int height,int color){g.fill(x,y,x+width,y+height,color);}
    private void text(String t,int x,int y,int color){g.text(font,t,x,y,color,false);}
    private void center(String t,int x,int y,int color){text(t,x-font.width(t)/2,y,color);}
    private String crop(String t,int width){return font.width(t)<=width?t:font.plainSubstrByWidth(t,width-7)+"…";}
    private boolean hover(int x,int y,int width,int height){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    private void action(int x,int y,int width,int height,Runnable a){actions.add(new Hit(x,y,width,height,a,null));}
    private void button(String t,int x,int y,int width,int height,int kind,Runnable a){
        boolean over=hover(x,y,width,height);
        int color=kind==2?(over?0xff7885ff:0xff5463dd):kind==1?(over?0xff5366ce:ON):(over?HOVER:FIELD);
        rect(x,y,width,height,color);
        if(kind==1)rect(x,y+height-1,width,1,MINT);
        center(crop(t,width-4),x+width/2,y+(height-8)/2,kind==2?INK:kind==1?0xffffffff:PALE);
        action(x,y,width,height,a);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor ctx,int mouseX,int mouseY,float delta){
        g=ctx;
        scale=Math.min(1f,Math.min(width/752f,height/432f));
        w=Math.round(width/scale);h=Math.round(height/scale);
        left=Math.clamp(w/6,140,183);pane=Math.clamp(w*27/100,222,266);right=w-pane;
        mx=(int)(mouseX/scale);my=(int)(mouseY/scale);
        ctx.pose().pushMatrix();ctx.pose().scale(scale,scale);
        actions.clear();hint="";
        rect(0,0,w+1,h+1,BASE);
        if(chooser>=0){designs();ctx.pose().popMatrix();g=null;return;}
        if(gallery){treeGallery();ctx.pose().popMatrix();g=null;return;}
        if(history!=null){drawHistory();ctx.pose().popMatrix();g=null;return;}
        if(layout!=null){layout.draw();ctx.pose().popMatrix();g=null;return;}
        int cursorX=mx,cursorY=my;
        if(drop!=null||part>=0||help||editSeed){mx=-1;my=-1;}
        frame();library();viewport();properties();footer();
        if(part>=0||help||editSeed){
            mx=cursorX;my=cursorY;actions.clear();
            if(part>=0)materials();else dialog();
        }
        else if(drop!=null){mx=cursorX;my=cursorY;actions.clear();dropdown();}
        else if(!hint.isEmpty()&&!drag){
            int span=font.width(hint)+14,xx=Math.clamp(mx+10,3,w-span-3), yy=Math.clamp(my+13,3,h-23);
            rect(xx-1,yy-1,span+2,20,BORDER);rect(xx,yy,span,18,0xff080c16);
            text(hint,xx+7,yy+5,TEXT);
        }
        ctx.pose().popMatrix();
        g=null;
    }
    private void frame(){
        rect(0,0,w,TOP,BASE);rect(0,TOP-1,w,1,BORDER);
        rect(10,12,4,9,MINT);rect(16,6,4,15,0xff6577ec);rect(22,9,4,12,0xff9caafd);
        text("ГОРОД",33,11,TEXT);
        button("Проекты",78,5,57,19,0,()->{help=true;seamMenu=buildMenu=false;shelf=true;inventory=false;replaceSlot=-1;});
        for(int i=0;i<ORDER.length;i++){
            int stride=Math.min(70,(w-261-left)/ORDER.length),id=ORDER[i],xx=left+3+stride*i;
            boolean selected=settings.mode==id;
            if(hover(xx,3,stride-2,25)||selected)rect(xx,3,stride-2,25,selected?0xff1a2037:FIELD);
            if(selected)rect(xx,28,stride-2,2,0xff738aff);
            center(MODES[id],xx+(stride-2)/2,11,selected?MINT:PALE);
            action(xx,3,stride-2,25,()->mode(id));
        }
        button("Стыки",w-256,5,41,19,settings.paveGap>0?1:0,()->{buildMenu=false;help=seamMenu=true;inventory=shelf=false;});
        if(hover(w-256,5,41,19))hint="Тротуары между участками · "+(settings.paveGap==0?"автоматически отключены":"до "+settings.paveGap+" бл.");
        button("Серия",w-211,5,56,19,settings.repeated?1:0,()->settings.repeated=!settings.repeated);
        if(hover(w-211,5,56,19))hint="Оставаться в режиме размещения после постройки";
        button("Управление",w-151,5,72,19,0,()->{help=true;seamMenu=buildMenu=false;shelf=false;inventory=false;});
        button("Закрыть  ×",w-75,5,67,19,0,this::onClose);
        rect(0,TOP,left,h-FOOT-TOP,PANEL);rect(left-1,TOP,1,h-FOOT-TOP,BORDER);
        rect(right,TOP,pane,h-FOOT-TOP,PANEL);rect(right,TOP,1,h-FOOT-TOP,BORDER);
    }
    private static final String[] NATURE_GROUPS={"Вся природа","Деревья","Кустарники","Клумбы и сады","Exsilit · все 370","Лиственные","Хвойные","Тропические","Цветущие","Сухие деревья"};
    // Modal choice is staged. Only the chosen card can change the active draft.
    private int chooser=-1,choiceId,section;
    private void choose(int id){
        if(settings.mode==1){chooser=9;return;}
        if(settings.mode==5){style(id);return;}
        choiceId=id;chooser=settings.mode==2?4:0;
    }
    private int servicePage;
    private static final int SERVICE_PAGES=(Catalog.SERVICES.length+20)/21;
    private void turnServices(int by){servicePage=Math.floorMod(servicePage+by,SERVICE_PAGES);}
    private void buildingsForLot(){
        int width=Math.min(w-32,905),height=Math.min(h-20,550);
        int x=(w-width)/2,y=(h-height)/2;
        rect(x-1,y-1,width+2,height+2,BORDER);rect(x,y,width,height,PANEL);
        text("ЗДАНИЕ ДЛЯ УЧАСТКА    /    "+(section+1),x+13,y+13,TEXT);
        button("×",x+width-32,y+6,23,20,0,()->chooser=-1);
        int cw=(width-22)/7,ch=(height-75)/3;
        for(int i=0;i<21;i++){
            int id=servicePage*21+i;
            if(id>=Catalog.SERVICES.length)break;
            int l=x+12+i%7*cw,t=y+35+i/7*ch;
            boolean over=hover(l,t,cw-4,ch-4);
            rect(l,t,cw-4,ch-4,over?HOVER:settings.plots[section]==22&&settings.services[section]==id?ON:FIELD);
            int size=Math.min(cw-6,ch-24);
            StyleIcons.draw(g,Catalog.icon(3,id),l+(cw-4-size)/2,t+1,size);
            center(crop(Catalog.SERVICES[id].name(),cw-8),l+(cw-4)/2,t+ch-18,over?MINT:TEXT);
            action(l,t,cw-4,ch-4,()->{choiceId=id;chooser=7;});
        }
        text("Размеры корпуса подстроятся под участок.",x+12,y+height-24,MUTED);
        button("‹",x+width-128,y+height-30,31,20,0,()->turnServices(-1));
        center((servicePage+1)+" / "+SERVICE_PAGES,x+width-69,y+height-24,PALE);
        button("›",x+width-43,y+height-30,31,20,0,()->turnServices(1));
    }
    private void applyDesign(int v){
        Settings s=settings;
        if(chooser==9){
            if(v!=s.variant)Transport.preset(s,s.network,v);
            chooser=-1;tab=0;resetView();rebuild();return;
        }
        if(chooser==5){
            layout.choosePart(choiceId,v);
            chooser=-1;return;
        }
        if(chooser==7){
            s.plots[section]=22;s.services[section]=choiceId;s.frontVariants[section]=v;
            s.heights[section]=Math.min(12,Catalog.SERVICES[choiceId].floors()+(v==2?3:v==3?1:0));
        }else if(chooser==8){
            s.yards[section]=v+1;
        }else if(chooser==1){
            s.court=v;
            if(s.mode==2)Arrays.fill(s.yards,0);
        }else if(chooser==3){
            s.fronts[section]=v;
        }else if(chooser==4){
            Settings a=s.copy();a.mode=0;Designs.select(a,choiceId,v);
            java.util.Arrays.fill(s.fronts,0);java.util.Arrays.fill(s.heights,0);
            s.mix=false;s.style=choiceId;s.floors=a.floors;s.shape=a.shape;
            s.theme=a.theme;s.roof=a.roof;s.frame=a.frame;s.windows=a.windows;s.ground=a.ground;
            s.rail=a.rail;s.attic=a.attic;s.cornice=a.cornice;s.terrace=a.terrace;s.porch=a.porch;
            s.balconies=true;s.detail=a.detail;
            tab=0;
        }else{
            if(s.mode!=0&&s.mode!=2&&s.mode!=3&&choiceId!=Catalog.current(s))base=null;
            int yard=s.mode==0&&!s.group()?s.court:0;
            Designs.select(s,choiceId,v);
            if(s.mode==0&&!s.group())s.court=yard;
            if(s.mode==2){category=0;first=Math.max(0,s.style-2);}
            tab=rolePage=section=0;
            resetView();
        }
        chooser=-1;rebuild();
    }
    private void designs(){
        Settings s=settings;
        if(chooser==6){buildingsForLot();return;}
        boolean transport=chooser==9;
        boolean yard=chooser==1||chooser==8,area=chooser==2,faces=chooser==3;
        int mode=chooser==7?3:chooser==5?layout.addMode:chooser==4?0:s.mode;
        String[] names=transport?Transport.NAMES[s.network]:yard?Designs.COURTS:area?Designs.DISTRICTS:faces?Designs.FACES:Designs.options(mode,choiceId);
        int cols=transport&&names.length==6?3:faces?6:yard?3:4,rows=(names.length+cols-1)/cols;
        int width=Math.min(w-32,faces?922:yard?655:868),height=Math.min(h-20,rows==1?302:rows==2?460:542);
        int x=(w-width)/2,y=(h-height)/2;
        String title=transport?"ВАРИАНТЫ    /    "+Transport.GROUPS[s.network]:yard?"ДВОР":area?"ГОТОВЫЕ КВАРТАЛЫ":faces?"ФАСАД    /    "+(s.group()?"СЕКЦИЯ ":"УЧАСТОК ")+(section+1):
            "ВАРИАНТЫ    /    "+Catalog.items(mode)[choiceId].name();
        rect(x-1,y-1,width+2,height+2,BORDER);rect(x,y,width,height,PANEL);
        rect(x,y,3,33,ON);text(title,x+13,y+13,TEXT);
        button("×",x+width-32,y+6,23,20,0,()->chooser=-1);
        int cw=(width-22)/cols,ch=(height-70)/rows;
        int picked=transport?s.variant:chooser==7?s.plots[section]==22&&s.services[section]==choiceId?s.frontVariants[section]:-1:chooser==5?-1:chooser==8?s.yard(section):yard?s.court:faces?s.fronts[section]:area||chooser!=4&&choiceId==Catalog.current(s)?s.design:-1;
        String message=chooser==8?"Двор только для участка "+(section+1)+".":chooser==7?"Проект подстроится под ширину и глубину участка.":yard?s.group()?"Двор займёт пространство между домами.":s.mode==2?"Двор появится у каждого жилого дома.":"Глубину двора можно менять во вкладке «Форма».":
            faces?"Выбор изменит только эту секцию.":area?"Состав и высоту домов можно изменить по участкам.":"Выбери проект, затем настрой его в редакторе.";
        for(int i=0;i<names.length;i++){
            int t=i,l=x+12+i%cols*cw,b=y+36+i/cols*ch;
            boolean over=hover(l,b,cw-4,ch-4),selected=i==picked;
            int icon=transport?Transport.icon(s.network,i):yard?552+i:faces?Catalog.icon(0,i==0?(Designs.defaultFace(s,section)):Designs.faceId(i)):Designs.art(mode,choiceId,i);
            rect(l,b,cw-4,ch-4,over?MINT:selected?0xff798cff:BORDER);
            g.fillGradient(l+1,b+1,l+cw-5,b+ch-5,over?0xff2e3b55:selected?0xff293568:0xff202837,0xff0d121c);
            int foot=rows==1?37:20;
            int size=Math.min(cw-10,ch-foot-9);
            StyleIcons.draw(g,icon,l+(cw-4-size)/2,b+2+(ch-foot-8-size)/2,size);
            rect(l+1,b+ch-4-foot,cw-6,foot-1,selected?ON:over?HOVER:FIELD);
            center(crop(names[i],cw-12),l+cw/2-2,b+ch-foot+2,over?MINT:selected?TEXT:PALE);
            if(rows==1){
                Settings a=chooser==5?Catalog.fresh(mode,s.seed):s.copy();a.mode=mode;if(transport)Transport.preset(a,s.network,i);else Designs.select(a,choiceId,i);
                String dims=transport?a.tracks+" пут.  ·  "+Streets.width(a)+" бл.":chooser==7?(s.width+8)+" × "+(s.depth+8)+"  ·  "+Math.min(12,a.floors)+" эт.":a.mode==1?a.lanes+" пол.  ·  "+Streets.width(a)+" бл.":a.width+" × "+a.depth+(a.mode==4?" бл.":"  ·  "+a.floors+" эт.");
                center(dims,l+cw/2-2,b+ch-17,selected?TEXT:MUTED);
            }
            if(over&&faces&&i!=0)message=Catalog.HOMES[Designs.faceId(i)].hint();
            action(l,b,cw-4,ch-4,()->applyDesign(t));
        }
        text(crop(message,width-132),x+13,y+height-21,PALE);
        button("Esc   Назад",x+width-100,y+height-27,86,19,0,()->chooser=chooser==7?6:-1);
    }
    private void sectionPanel(Settings s,int x,int y,int span){
        boolean district=s.mode==2;
        int[] sides=district?new int[]{0}:Designs.sides(s);
        int row=section/6;
        if(Arrays.binarySearch(sides,row)<0)row=0;
        if(sides.length>1){
            String[] labels={"Фасад","Сзади","Лево","Право"};
            int unit=span/sides.length;
            for(int i=0;i<sides.length;i++){
                int side=sides[i];
                button(labels[side],x+unit*i,y-6,unit-2,17,side==row?1:0,()->section=side*6);
            }
            y+=15;
        }else {text(district?"УЧАСТОК":"СЕКЦИЯ",x,y,MUTED);y+=15;}
        int count=district?4:row<2?s.sections:Designs.wingCount(s);
        section=row*6+Math.clamp(section%6,0,count-1);
        for(int i=0;i<count;i++){
            int j=i+row*6;
            button(""+(j+1),x+i*(span/count),y,span/count-2,20,section==j?1:0,()->section=j);
        }
        y+=27;
        int k=section;
        if(district){
            select("Назначение",Catalog.ZONES,s.plots[k],y,v->{s.plots[k]=v;s.heights[k]=0;if(v==22){servicePage=0;chooser=6;}});y+=26;
            button("Здание из каталога   ›",x,y,span,20,1,()->{servicePage=s.plots[k]==22?s.services[k]/21:0;chooser=6;});y+=24;
            if(s.plots[k]!=0){
                if(s.plots[k]==22){
                    int id=s.services[k];
                    int v=s.frontVariants[k];
                    StyleIcons.draw(g,Designs.art(3,id,v),x,y,68);
                    text(crop(Catalog.SERVICES[id].name(),span-72),x+71,y+11,TEXT);
                    text(crop(Designs.options(3,id)[v],span-72),x+71,y+25,PALE);
                    button("Варианты   ›",x+71,y+40,span-72,19,0,()->{choiceId=id;servicePage=id/21;chooser=7;});
                    y+=75;
                }
                int t=s.plots[k];
                if(t>=3&&t<=7||t==10||t==11||t==13||t>=16&&t<=18||t==22){
                    number("Этажи",s.heights[k],y,0,12,1,v->s.heights[k]=v);y+=30;
                    text("0 — высота из проекта",x,y,MUTED);y+=18;
                }
                button("‹  Все участки",x,y+8,span,20,0,()->tab=0);return;
            }
        }
        int id=s.fronts[k]>0?Designs.faceId(s.fronts[k]):Designs.defaultFace(s,k);
        rect(x,y,span,53,hover(x,y,span,53)?HOVER:FIELD);
        StyleIcons.draw(g,Catalog.icon(0,id),x+2,y+2,49);
        text(crop(Catalog.HOMES[id].name(),span-60),x+53,y+12,TEXT);
        text("Сменить фасад  ›",x+53,y+30,MINT);
        action(x,y,span,53,()->chooser=3);y+=62;
        number("Этажи",s.heights[k],y,0,district?12:18,1,v->s.heights[k]=v);y+=30;
        text("0 — высота из проекта",x,y,MUTED);y+=19;
        button("Сбросить секцию",x,y,span,19,0,()->{s.fronts[k]=s.heights[k]=0;if(district)s.yards[k]=0;rebuild();});y+=26;
        if(district){
            button("Двор   /   "+Designs.COURTS[s.yard(k)]+"   ›",x,y,span,20,1,()->chooser=8);y+=25;
            button("‹  Все участки",x,y,span,20,0,()->tab=0);return;
        }
        select("Крыша",ROOFS,s.roof,y,v->s.roof=v);y+=23;
        toggle("Балконы",s.balconies,y,()->s.balconies=!s.balconies);y+=23;
        toggle("Освещение",s.lights,y,()->s.lights=!s.lights);
    }
    private void groupPanel(Settings s,int x,int y,int span){
        text(Catalog.label(s),x,y,TEXT);y+=18;
        select("Схема",Designs.FORMS,s.arrangement,y,v->s.arrangement=v);y+=24;
        number("Ширина",s.width,y,s.minWidth(),s.maxWidth(),2,v->s.width=v);y+=28;
        number("Глубина",s.depth,y,s.minDepth(),s.maxDepth(),2,v->s.depth=v);y+=28;
        number("Этажи",s.floors,y,1,s.maxFloors(),1,v->s.floors=v);y+=28;
        number("Домов в ряд",s.sections,y,2,Math.min(s.arrangement==4?3:6,(s.width-6)/(s.arrangement==4?11:7)),1,v->s.sections=v);y+=28;
        number("Между домами",s.spacingHomes,y,0,s.maxSpacing(),1,v->s.spacingHomes=v);y+=29;
        toggle("Разная этажность",s.mix,y,()->s.mix=!s.mix);y+=23;
        button("Двор   /   "+Designs.COURTS[s.court]+"   ›",x,y,span,20,0,()->chooser=1);y+=25;
        button("Настроить секции   ›",x,y,span,20,1,()->tab=1);
    }
    private boolean gallery,planting;
    private void planting(Settings s,int x,int y,int span){
        button(s.trees?"Вкл.":"Выкл.",x,y,42,19,s.trees?1:0,()->{s.trees=!s.trees;rebuild();});
        String title=s.nature==0?"Деревья и клумбы":Catalog.NATURE[s.nature-1].name();
        button(crop(title,span-63)+"  ›",x+45,y,span-45,19,1,()->{
            planting=gallery=true;forestGroup=s.nature<=Forest.START?3:4;forestPage=forestGroup==3?0:(s.nature-1-Forest.START)/PAGE_TREES;
        });
    }
    private static int forestGroup=4,forestPage;
    private static final int PAGE_TREES=32;
    private int[] treeList(){
        if(planting&&forestGroup<4)return java.util.stream.IntStream.range(-Forest.START,0).toArray();
        return java.util.stream.IntStream.range(0,Forest.COUNT)
            .filter(i->forestGroup==4||Forest.model(i).group()==forestGroup).toArray();
    }
    private void showTrees(){
        planting=false;if(forestGroup<4)forestGroup=4;
        if(layout==null&&Forest.active(settings)){
            int id=settings.space-Forest.START;
            if(forestGroup!=4&&forestGroup!=Forest.model(id).group())forestGroup=4;
            int[] list=treeList();
            for(int i=0;i<list.length;i++)if(list[i]==id)forestPage=i/PAGE_TREES;
        }
        gallery=true;
    }
    private void treePage(int d){
        forestPage=Math.clamp(forestPage+d,0,(treeList().length-1)/PAGE_TREES);
    }
    private void chooseTree(int id){
        gallery=false;
        if(planting){
            settings.nature=Forest.START+id+1;settings.trees=true;planting=false;rebuild();return;
        }
        if(layout!=null){
            layout.addMode=8;layout.page=id/layout.perPage();layout.choose(id);return;
        }
        category=forestGroup;
        first=Math.max(0,java.util.Arrays.binarySearch(treeList(),id)-2);
        style(Forest.START+id);
    }
    private void treeGallery(){
        int width=Math.min(w-32,848),height=Math.min(h-22,510);
        int x=(w-width)/2,y=(h-height)/2;
        rect(x-1,y-1,width+2,height+2,ON);rect(x,y,width,height,PANEL);
        text(planting?"ОЗЕЛЕНЕНИЕ":"ДЕРЕВЬЯ    /    EXSILIT",x+13,y+12,MINT);
        if(planting){
            button("Деревья и клумбы",x+130,y+5,126,20,forestGroup==3?1:0,()->{forestGroup=3;forestPage=0;});
            button("Как в стиле",x+260,y+5,93,20,0,()->{gallery=planting=false;settings.nature=0;settings.trees=true;rebuild();});
        }
        button("×",x+width-30,y+5,23,20,0,()->gallery=planting=false);
        int unit=(width-22)/6;
        for(int i=0;i<6;i++){
            int t=i+4;
            button(i==0?"Все 370":NATURE_GROUPS[t],x+11+i*unit,y+31,unit-3,21,t==forestGroup?1:0,()->{forestGroup=t;forestPage=0;});
        }
        var ids=treeList();
        int max=(ids.length-1)/PAGE_TREES;
        forestPage=Math.clamp(forestPage,0,max);
        int cw=(width-22)/8,ch=(height-95)/4;
        String note=forestGroup==3?"Выбери озеленение для своего проекта.":"Высота указана в блоках. Колесо листает страницы.";
        for(int j=0;j<PAGE_TREES&&j+forestPage*PAGE_TREES<ids.length;j++){
            int id=ids[j+forestPage*PAGE_TREES];
            var m=id<0?null:Forest.model(id);
            int l=x+11+j%8*cw,t=y+59+j/8*ch;
            boolean over=hover(l,t,cw-4,ch-4),picked=planting?settings.nature==Forest.START+id+1:layout==null&&settings.space==Forest.START+id;
            rect(l,t,cw-4,ch-4,over?HOVER:picked?0xff27315b:FIELD);
            if(over||picked)rect(l,t+ch-6,cw-4,2,picked?0xff748df9:MINT);
            int icon=Math.min(ch-18,cw-6);
            StyleIcons.draw(g,Forest.ICON+id,l+(cw-4-icon)/2,t,icon);
            text(""+(id<0?id+Forest.START+1:id+1),l+4,t+4,picked?MINT:MUTED);
            center(crop(id<0?Catalog.NATURE[Forest.START+id].name():m.name().substring(0,m.name().lastIndexOf(' '))+" · "+m.h(),cw-7),l+(cw-4)/2,t+ch-16,over?INK:TEXT);
            if(over)note=id<0?Catalog.NATURE[Forest.START+id].name():m.name()+"     "+m.dimensions()+" бл.     "+m.blocks()+" блоков";
            action(l,t,cw-4,ch-4,()->chooseTree(id));
        }
        text(note,x+13,y+height-24,PALE);
        int a=x+width-157;
        button("‹",a,y+height-31,33,22,0,()->treePage(-1));
        center((forestPage+1)+" / "+(max+1),a+72,y+height-24,MINT);
        button("›",a+111,y+height-31,33,22,0,()->treePage(1));
    }
    private void network(int id){
        if(settings.network!=id){
            GorodClient.rememberRoad();base=null;
            Settings old=settings;
            settings=GorodClient.recallRoad(id,old.seed);
            settings.repeated=old.repeated;settings.speed=old.speed;settings.paveGap=old.paveGap;
            resetLibrary();
        }
        chooser=9;
    }
    private void transportLibrary(){
        Settings s=settings;
        int available=h-TOP-FOOT,span=left-14;
        int y=TOP+6;
        for(int i=0;i<5;i++){
            int k=i;
            button(Transport.GROUPS[k]+"  ›",7,y,span,20,k==s.network?1:0,()->network(k));
            y+=22;
        }
        int rows=s.special()?(Transport.NAMES[s.network].length+1)/2:3;
        y+=5;
        int ch=Math.min(105,(available-130)/rows),cw=span/2;
        String[] names=s.special()?Transport.NAMES[s.network]:ROADS;
        for(int i=0;i<names.length;i++){
            int x=7+(i%2)*cw,b=y+(i/2)*ch,id=i;
            boolean selected=s.special()?s.variant==i:s.bend==i,over=hover(x,b,cw-2,ch-3);
            int size=Math.min(cw-5,ch-19);
            rect(x,b,cw-2,ch-3,selected?ON:over?HOVER:BORDER);
            g.fillGradient(x+1,b+1,x+cw-3,b+ch-18,selected?0xff293568:0xff202837,0xff0d121c);
            StyleIcons.draw(g,s.special()?Transport.icon(s.network,i):Catalog.icon(1,i),x+(cw-2-size)/2,b+1,size);
            center(crop(names[i],cw-6),x+cw/2-1,b+ch-15,selected?TEXT:PALE);
            if(over)hint=names[i];
            action(x,b,cw-2,ch-3,()->{
                if(s.special()){
                    if(s.variant!=id)Transport.preset(s,s.network,id);
                }else if(s.bend!=id){
                    s.bend=id;s.route=new int[0];base=null;
                }
                tab=0;resetView();rebuild();
            });
        }
    }
    private void transportProperties(Settings s,int x,int y,int span){
        text(crop(Transport.name(s),span),x,y,MINT);y+=18;
        if(tab==0){
            if(s.network==1||s.river()){
                button("Прямая",x,y,span/2-1,19,!s.path()?1:0,()->{s.bend=0;s.route=new int[0];rebuild();});
                button("По точкам",x+span/2+1,y,span/2-1,19,s.path()?1:0,()->{s.bend=4;rebuild();});y+=26;
            }
            int min=s.bridge()?20:s.crossing()?s.crossingLength():s.network==2?26:12;
            number(s.path()?"Пример":"Длина",s.length,y,min,320,1,v->s.length=v);y+=32;
            if(s.river()){
                number("Ширина русла",s.waterWidth,y,3,35,2,v->s.waterWidth=v);y+=32;
                number("Глубина",s.waterDepth,y,1,10,1,v->s.waterDepth=v);y+=32;
            }else if(s.byRail()){
                number("Число путей",s.tracks,y,1,4,1,v->s.tracks=v);y+=32;
                if(s.network==1&&s.variant!=3){toggle("Упоры в тупиках",s.bufferStops,y,()->s.bufferStops=!s.bufferStops);y+=26;}
                if(s.crossing()){
                    toggle("Профиль соседней улицы",s.autoProfile,y,()->s.autoProfile=!s.autoProfile);y+=26;
                    select(s.autoProfile?"Если нет улицы":"Профиль",Transport.NAMES[0],s.bridgeStyle,y,v->Transport.profile(s,v));y+=25;
                    number("Полосы",s.lanes,y,1,6,1,v->{s.lanes=v;s.autoProfile=false;});y+=32;
                }
            }else if(s.variant<2){
                select("Профиль",Transport.NAMES[0],s.bridgeStyle,y,v->Transport.profile(s,v));y+=24;
                number("Полосы",s.lanes,y,1,6,1,v->s.lanes=v);y+=32;
            }
            if(s.bridge()){
                number("Подъём",s.deckHeight,y,2,12,1,v->s.deckHeight=v);y+=32;
                number("Пролёт",s.span,y,8,48,1,v->s.span=v);y+=32;
                if(s.footbridge()){toggle("Продлить до тротуара",s.approaches,y,()->s.approaches=!s.approaches);y+=26;}
                if(s.byRail()){
                    text("Подъезд  "+Bridges.ramp(s)+" из "+(5*s.deckHeight)+" бл.",x,y+3,PALE);y+=17;
                    text("Пологий мост от "+(10*s.deckHeight+8)+" бл.",x,y+3,MUTED);y+=20;
                }
            }
            if(s.path()){number("Радиус",s.radius,y,5,50,1,v->s.radius=v);y+=32;}
            if(s.network!=2){
                number(s.river()?"Ширина берега":s.bridge()&&s.variant>=4?"Полуширина":"По краям",s.walk,y,s.network==1?0:1,6,1,v->s.walk=v);y+=32;
            }
            text("Общая ширина    "+Streets.width(s)+" бл.",x,y+3,PALE);y+=21;
            text(s.path()?"ЛКМ добавляет точки. ПКМ строит.":"ЛКМ начало, ПКМ конец.",x,y,MUTED);y+=14;
            if(s.river())text("Уровень воды по первой точке.",x,y,MUTED);
            if(s.bridge())text("Ставь от берега до берега.",x,y,MUTED);
        }else if(tab==1){
            toggle("Освещение",s.fixtures,y,()->s.fixtures=!s.fixtures);y+=26;
            if(s.motorBridge()){
                number("Шаг фонарей",s.spacing,y,6,32,1,v->s.spacing=v);y+=32;
                select("Фонари",LAMPS,s.lamp,y,v->{s.lamp=v;s.fixtures=true;});y+=25;
                select("Разметка",MARKINGS,s.marking,y,v->s.marking=v);y+=25;
                select("Разделитель",DIVIDE,s.divider,y,v->s.divider=v);y+=26;
                button("Профиль последней улицы",x,y,span,20,1,()->{Transport.profile(s,GorodClient.recallRoad(0,s.seed));rebuild();});
                y+=28;
            }
            if(s.river()||s.network==1){
                number("Шаг опор",s.spacing,y,6,32,1,v->s.spacing=v);y+=34;
                toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=26;
            }
            if(s.river()){
                select("Фонари",LAMPS,s.lamp,y,v->{s.lamp=v;s.fixtures=true;});y+=25;
                select("Деревья",TREES,s.tree,y,v->{s.tree=v;s.trees=true;});y+=25;
                toggle("Перила и ограждения",s.edge,y,()->s.edge=!s.edge);y+=26;
                toggle("Скамейки",s.benches,y,()->s.benches=!s.benches);y+=26;
                text("Для скамеек и деревьев нужен",x,y+3,MUTED);
                text("берег от трёх блоков.",x,y+17,MUTED);
            }else if(s.network==1){
                toggle("Контактная сеть",s.canopy,y,()->s.canopy=!s.canopy);y+=26;
                toggle("Семафоры",s.signs,y,()->s.signs=!s.signs);
            }else if(s.network==2&&s.variant!=3){
                toggle("Крыша",s.canopy,y,()->s.canopy=!s.canopy);y+=26;
                toggle("Номера платформ",s.signs,y,()->s.signs=!s.signs);y+=26;
                toggle("Скамейки",s.benches,y,()->s.benches=!s.benches);
            }else button("Выбрать другой тип  ›",x,y,span,21,0,()->chooser=9);
        }else{
            toggle("Строительная техника",s.machines,y,()->s.machines=!s.machines);y+=27;
            toggle("Ограждения стройки",s.safety,y,()->s.safety=!s.safety);y+=27;
            toggle("Серия построек",s.repeated,y,()->s.repeated=!s.repeated);y+=30;
            text("Варианты сохраняются отдельно",x,y,MUTED);
            text("для каждой группы.",x,y+15,MUTED);
        }
    }
    private void library(){
        if(settings.mode==1){transportLibrary();return;}
        boolean road=settings.mode==1;
        Catalog.Entry[] items=Catalog.items(settings.mode);
        String[] names=switch(settings.mode){
            case 3->Catalog.GROUP_CIVIC;case 4->Catalog.GROUP_SPACE;case 5->NATURE_GROUPS;case 2->new String[]{"Все дома","Частные","Исторические","Многоквартирные","Высотки","Новая коллекция"};default->Catalog.GROUP_HOME;
        };
        if(road)text("ТРАССА",10,TOP+10,MUTED);
        else{
            button(crop(names[category],left-37)+"  ▾",6,TOP+5,left-15,18,0,
               ()->drop=new Drop(6,TOP+5,left-15,names,category,v->{category=v;first=0;}));
            if(hover(6,TOP+5,left-15,18))hint=settings.mode==2?"Фильтр стилей жилых участков":"Фильтр каталога";
        }
        boolean home=settings.mode==0,quarter=settings.mode==2;
        int offset=home||quarter?22:0;
        if(home){
            int unit=(left-15)/2;
            button("Новые",6,TOP+26,unit-1,18,category==7?1:0,()->{category=category==7?0:7;first=0;});
            button("Группы",6+unit,TOP+26,unit,18,category==5?1:0,()->{category=category==5?0:5;first=0;});
        }
        if(quarter)button("Проекты кварталов  ›",6,TOP+26,left-15,18,2,()->chooser=2);
        int[] list=java.util.stream.IntStream.range(0,items.length)
            .filter(i->!quarter||!Designs.groupId(i))
            .filter(i->category==0||quarter&&category==5&&i>=36||home&&category==6&&i>=36||home&&category==7&&i>=60||settings.mode==3&&category==7&&i>=42||items[i].group()==category||settings.mode==5&&category==4&&i>=Forest.START).toArray();
        if(list.length==0)return;
        int available=h-FOOT-TOP-51-offset;
        shown=Math.min(list.length,Math.max(1,available/(road?52:60)));row=Math.min(88,available/shown);
        first=Math.clamp(first,0,list.length-shown);
        int y=TOP+26+offset;
        for(int j=0;j<shown;j++){
            int i=list[first+j];
            boolean active=i==Catalog.current(settings);
            int size=row-25;
            boolean over=hover(6,y,left-15,row-4);
            rect(6,y,left-15,row-4,active?0xff748df9:over?0xff526586:BORDER);
            g.fillGradient(7,y+1,left-10,y+row-23,active?0xff26304d:0xff1d2330,0xff0a0d15);
            rect(7,y+row-23,left-17,18,active?0xff1d2743:over?HOVER:FIELD);
            StyleIcons.draw(g,Catalog.icon(settings.mode,i),(left-size-3)/2,y+2,size);
            if(active)rect(7,y+1,2,row-6,MINT);
            text(crop(items[i].name(),left-24),12,y+row-18,active?TEXT:PALE);
            if(over)hint=items[i].hint();
            action(6,y,left-15,row-3,()->choose(i));y+=row;
        }
        int fy=h-FOOT-21;
        if(!road){
            int span=shown*row-4;
            rect(left-5,TOP+26+offset,2,span,BORDER);
            rect(left-5,TOP+26+offset+first*span/list.length,2,shown*span/list.length,0xff677ad5);
            button("‹",8,fy,23,16,0,()->first=Math.max(0,first-shown));
            center((first+1)+"–"+(first+shown)+" / "+list.length,left/2,fy+4,PALE);
            button("›",left-33,fy,23,16,0,()->first=Math.min(list.length-shown,first+shown));
        }else center("Ширина   "+Streets.width(settings)+" бл.",left/2,fy+4,MINT);
    }

    private void line(int x,int y,int u,int v,int color){
        int n=Math.max(Math.abs(x-u),Math.abs(y-v));
        if(n==0){rect(x,y,1,1,color);return;}
        for(int i=0;i<=n;i++)rect(x+(u-x)*i/n,y+(v-y)*i/n,1,1,color);
    }

    private void play(){
        if(plan==null||!tape.animate)return;
        previewing=!previewing;cut=-1;playback=System.nanoTime();
    }
    private void viewport(){
        int width=right-left,height=h-TOP-FOOT;
        int stage=previewing?(int)((System.nanoTime()-playback)/50_000_000L):-1;
        if(previewing&&stage>tape.end+7){previewing=false;stage=-1;}
        int slice=cut<0?Integer.MAX_VALUE:4*exposed()-1;
        preview.draw(g,plan,left,TOP,width,height,yaw,pitch,zoom,tape,stage,slice);
        boolean house=settings.building();
        int x=left+8,y=TOP+7;
        button("3D",x,y,23,17,pitch<77?1:0,this::resetView);
        button("План",x+25,y,34,17,pitch>=77?1:0,()->{pitch=89;yaw=0;zoom=1;});
        button("Размеры",x+61,y,52,17,dimensions?1:0,()->dimensions=!dimensions);
        button("Блоки",x+115,y,37,17,paint?1:0,()->paint=!paint);
        if(house)button(settings.mode==2?"Метки":"Входы",x+154,y,40,17,markers?1:0,()->markers=!markers);
        if(plan!=null&&!plan.features.isEmpty()){
            int bx=x+(house?196:154);
            button("Состав",bx,y,49,17,0,this::contents);
            if(hover(bx,y,49,17))hint="Открыть список объектов и настроить наполнение";
        }
        button("Правка",x+(house?247:205),y,52,17,1,()->{if(plan!=null){previewing=false;layout=new Layout();}});
        if(hover(x+(house?247:205),y,52,17))hint="Перемещать и растягивать отдельные части";
        button("−",right-76,y,18,17,0,()->zoom=Math.max(.35,zoom/1.16));
        button("1:1",right-56,y,27,17,0,this::resetView);
        button("+",right-27,y,18,17,0,()->zoom=Math.min(4,zoom*1.16));
        if(plan==null){center(error,(left+right)/2,h/2,0xffffad83);return;}
        if(!previewing)overlay(width,height);
        String partHint="";
        hoverRole=preview.pick(mx,my,plan);
        if(hint.isEmpty()&&paint&&!drag&&handle<0&&hoverRole>=0&&!previewing&&my>TOP+26&&my<h-FOOT-22){
            String name=BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(palette[hoverRole])).getName().getString();
            partHint=PARTS[hoverRole]+"  ·  "+crop(name,Math.max(48,width-266))+"   /   ЛКМ заменить";
        }
        String extent=(plan.maxX()-plan.minX()+1)+" × "+(plan.maxZ()-plan.minZ()+1)+" × "+(Forest.active(settings)?plan.maxY():plan.maxY()-plan.minY()+1);
        int fy=h-FOOT-17;
        text(extent,left+10,fy,MUTED);
        String msg=previewing?tape.label(stage):cut>=0?"Срез · "+exposed()+" эт.":"ЛКМ вращать   /   Колесо масштаб";
        if(!partHint.isEmpty()&&cut<0)msg=partHint;
        text(msg,right-10-font.width(msg),fy,partHint.isEmpty()?PALE:MINT);
        if(previewing)rect(left,h-FOOT-2,(int)(width*Math.min(1,stage/(float)tape.end)),2,MINT);
        if(house&&!previewing){
            int ly=TOP+58,lh=Math.min(height-122,128),lx=right-20;
            button("Все",lx-13,ly-24,26,16,cut<0?1:0,()->cut=-1);
            rect(lx-1,ly,2,lh+1,0xff425478);
            int mark=ly+lh-(int)(lh*(exposed()-1.0)/Math.max(1,settings.floors-1));
            rect(lx-3,mark-3,7,7,MINT);
            center(""+exposed(),lx,ly+lh+8,PALE);
            if(hover(lx-9,ly-6,19,lh+13))hint="Показать этажи до выбранного";
            action(lx-9,ly-6,19,lh+13,()->{
                vertical=cursor->cut=1+(int)Math.round((settings.floors-1)*Math.clamp((double)(ly+lh-cursor)/lh,0,1));
                vertical.accept(my);
            });
        }
    }
    private IntConsumer vertical;
    private double cy,sy,sp,cp,px,cx,cz,centerX,centerY;
    private int projectX(double x,double z){
        return (int)Math.round(centerX+px*(cy*(cx-x)+sy*(z-cz)));
    }
    private int projectY(double x,double y,double z){
        return (int)Math.round(centerY+px*(sp*(sy*(cx-x)-cy*(z-cz))-cp*y));
    }
    private void overlay(int wid,int high){
        cy=Math.cos(Math.toRadians(yaw));sy=Math.sin(Math.toRadians(yaw));
        sp=Math.sin(Math.toRadians(pitch));cp=Math.cos(Math.toRadians(pitch));
        int dx=plan.maxX()-plan.minX()+1,dz=plan.maxZ()-plan.minZ()+1,dy=plan.maxY()+1;
        px=Math.min(wid*.86/(dx*Math.abs(cy)+dz*Math.abs(sy)),high*.805/(dy*cp+(dx*Math.abs(sy)+dz*Math.abs(cy))*sp))*zoom;
        cx=plan.minX()+dx*.5;cz=plan.minZ()+dz*.5;
        centerX=left+wid*.5;centerY=TOP+high*.49+dy*cp*px*.5;
        int n=(int)Math.round(centerX),foot=projectY(cx,0,plan.minZ());
        if(markers&&settings.mode!=2&&cy>.05){
            int x=projectX(cx,plan.minZ());
            if(x>left+43&&x<right-60&&foot<h-FOOT-43&&foot>TOP+20){
                int u=x-(int)(sy*24),v=foot+(int)(cy*10)+3;
                line(x,foot,u,v,0xff6177f7);
                String label=settings.building()?"Фасад · улица":"Начало";
                int l=font.width(label);
                rect(u-l/2-4,v,l+8,12,0xe90c1223);center(label,u,v+2,0xffa4befc);
            }
        }
        if(settings.group()&&tab==1&&markers){
            for(var item:plan.units){
                int j=item.slot();
                if(j/6!=section/6)continue;
                int x=projectX(item.x()+.5,item.z()+.5),y=projectY(item.x()+.5,Math.min(item.y()+1,4*exposed()+3),item.z()+.5);
                if(x<=left+12||x>=right-34||y<=TOP+36||y>=h-FOOT-27)continue;
                rect(x-10,y-9,20,18,0xdf0a1223);
                button(""+(j+1),x-8,y-7,16,14,section==j?2:0,()->section=j);
            }
        }else if(markers&&settings.mode==2&&(tab==0||tab==5)){
            Settings s=settings;
            double offsetX=.5*(s.width+2*s.setbackX()+Streets.width(s));
            double offsetZ=.5*(s.depth+2*s.setbackZ()+Streets.width(s));
            for(int i=0;i<4;i++){
                int k=i;
                double u=cx+(i%2==0?-offsetX:offsetX),v=cz+(i<2?-offsetZ:offsetZ);
                int x=projectX(u,v),y=projectY(u,Math.min(5,exposed()*2),v);
                if(x<=left+12||x>=right-34||y<=TOP+36||y>=h-FOOT-27)continue;
                rect(x-9,y-9,18,18,0xdf0a1223);
                button(""+(i+1),x-7,y-7,14,14,1,()->{
                    if(tab==5){section=k;return;}
                    drop=new Drop(Math.clamp(x-65,left+6,right-133),y,128,Catalog.ZONES,s.plots[k],a->s.plots[k]=a);
                });
                if(hover(x-8,y-8,16,16))hint=Catalog.ZONES[s.plots[k]]+"   /   ЛКМ сменить назначение";
            }
        }else if(markers&&pitch<70&&settings.mode!=2){
            int last=-1000;
            for(int[] door:entrances){
                if(door[2]*cy>=-.10)continue;
                double z=door[1]+(door[2]>0?1:0);
                int x=projectX(door[0]+.5,z),y=projectY(door[0]+.5,4,z);
                if(x<left+20||x>right-36||y<TOP+43||y>=h-FOOT-16||Math.abs(x-last)<32)continue;
                last=x;
                if((settings.group()||entrances.size()>3)&&!hover(x-8,y-9,16,16)){
                    rect(x-3,y,6,2,MINT);rect(x-2,y+2,4,1,MINT);rect(x-1,y+3,2,1,MINT);continue;
                }
                rect(x-16,y-10,32,12,0xe63654bc);rect(x-2,y+2,4,2,0xff6175ed);
                rect(x-1,y+4,2,1,0xff6175ed);center("Вход",x,y-8,0xffffffff);
            }
        }
        if(!dimensions||settings.mode==5)return;
        double side=sy>=0?plan.minX():plan.maxX()+1;
        double end=cy>=0?plan.minZ():plan.maxZ()+1;
        double y=settings.building()?2*exposed():1.1;
        if(settings.building()){
            arrow(0,n,projectY(cx,cut<0?dy:4*exposed(),cz),0,-1,0xff808dff,"Этажи",settings.floors);
        }
        arrow(1,projectX(side,cz),projectY(side,y,cz),sy>=0?cy:-cy,Math.abs(sy)*sp,0xffff9464,
              settings.mode==1?Transport.unit(settings):"Ширина",settings.mode==1?Transport.gauge(settings):settings.width);
        arrow(2,projectX(cx,end),projectY(cx,y,end),cy>=0?-sy:sy,Math.abs(cy)*sp,0xff3fdfbf,
              settings.mode==1||settings.ribbon()?"Длина":"Глубина",settings.mode==1?settings.length:settings.depth);
    }
    private void arrow(int id,int a,int b,double dx,double dy,int color,String title,int value){
        double mag=Math.hypot(dx,dy);if(mag<.03)return;
        double u=dx/mag,v=dy/mag;
        if(a<left-10||a>right+12||b<TOP-14||b>h-FOOT+8)return;
        int x=Math.clamp(a+(int)(u*26),left+12,right-40),y=Math.clamp(b+(int)(v*26),TOP+37,h-FOOT-31);
        int startX=x-(int)(u*26),startY=y-(int)(v*26);
        boolean over=hover(x-8,y-8,16,16);
        int c=over||handle==id?0xffffffff:color;
        for(int offset=-2;offset<=2;offset++){
            int ox=(int)Math.round(v*offset),oy=-(int)Math.round(u*offset);
            line(startX+ox,startY+oy,x+ox,y+oy,offset<0||offset>1?0xab0b0e1a:c);
        }
        rect(startX-2,startY-2,5,5,0xff121622);rect(startX-1,startY-1,3,3,c);
        for(int i=0;i<8;i++){
            int xx=(int)Math.round(x-i*u),yy=(int)Math.round(y-i*v);
            int k=(int)Math.round(.44*i*v),j=(int)Math.round(.44*i*u);
            line(xx-k,yy+j,xx+k,yy-j,c);
        }
        if(over||handle==id)hint=title+"  "+value+"   /   Перетащи стрелку";
        action(x-9,y-9,18,18,()->{handle=id;hx=mx;hy=my;hv=value;axisX=u;axisY=v;});
    }
    private void footer(){
        int y=h-FOOT;
        rect(0,y,w,1,BORDER);
        button("Отменить",5,y+7,left/2-7,23,0,this::undo);
        button("Вернуть",left/2+2,y+7,left/2-7,23,0,()->{minecraft.gui.setScreen(null);GorodClient.redo();});
        if(hover(5,y+7,left-10,23))hint=mx<left/2?"Отменить постройку  ·  Ctrl+Z":"Вернуть постройку  ·  Ctrl+Y";
        String count=plan==null?"—":String.format(Locale.ROOT,"%,d",plan.size()).replace(',',' ')+" бл.";
        text(count,left+11,y+15,PALE);
        button(previewing?"Стоп":"▶ Стройка",left+80,y+7,68,23,previewing?1:0,()->{if(settings.speed==3)constructionOptions();else play();});
        button("Настр.",left+151,y+7,46,23,0,this::constructionOptions);
        if(hover(left+151,y+7,46,23))hint="Скорость, краны, леса и ограждения";
        String code=String.format(Locale.ROOT,"%06X",settings.seed&0xffffff);
        button("#"+code,right-167,y+7,53,23,0,()->{seedText="";editSeed=true;});
        button("Новый вариант   V",right-111,y+7,103,23,0,this::newVariant);
        if(base==null)button("Разместить в мире  →",right+9,y+7,pane-18,23,2,this::prepare);
        else{
            button("Как копию",right+8,y+7,70,23,0,this::prepare);
            button("Обновить в мире",right+82,y+7,pane-90,23,2,()->{if(plan!=null){minecraft.gui.setScreen(null);GorodClient.replace(base);}});
        }
    }
    private void shelfDialog(){
        int boxW=414,boxH=334,x=modalX=(w-boxW)/2,y=modalY=(h-boxH)/2;
        rect(0,0,w,h,0xc0060d14);
        rect(x-1,y-1,boxW+2,boxH+2,BORDER);rect(x,y,boxW,boxH,PANEL);
        text("МОИ ПРОЕКТЫ",x+13,y+13,MINT);
        text("Сейчас   /   "+crop(Catalog.label(settings),210),x+124,y+13,TEXT);
        button("×",x+boxW-30,y+7,20,19,0,()->help=false);
        for(int j=0;j<8;j++){
            int i=j,yy=y+34+j*34;
            Settings a=GorodClient.slots[i];
            rect(x+10,yy,boxW-20,31,BASE);
            text(""+(i+1),x+17,yy+11,MUTED);
            if(a!=null){
                StyleIcons.draw(g,a.special()?Transport.icon(a.network,a.variant):Catalog.icon(a.mode,Catalog.current(a)),x+29,yy+1,29);
                text(crop(Catalog.label(a),158),x+64,yy+5,TEXT);
                String sub=a.mode==1?Streets.width(a)+" × "+Streets.length(a):
                    a.mode==2?"4 участка":a.width+" × "+a.depth;
                text(MODES[a.mode]+"   /   "+sub+(a.building()?"   /   "+a.floors+" эт.":""),x+64,yy+17,MUTED);
                button("Открыть",x+235,yy+5,73,21,1,()->{
                    drafts[settings.mode]=settings.copy();
                    boolean series=settings.repeated;int pavingLimit=settings.paveGap;
                    base=null;settings=a.copy();settings.repeated=series;settings.paveGap=pavingLimit;help=false;resetLibrary();
                });
            }else text("Свободно",x+64,yy+11,MUTED);
            button(i==replaceSlot?"Заменить?":"Сохранить",x+312,yy+5,85,21,i==replaceSlot?2:0,()->{
                if(a!=null&&replaceSlot!=i){replaceSlot=i;return;}
                GorodClient.slots[i]=settings.copy();GorodClient.save();replaceSlot=-1;
            });
        }
        button("Изменить под прицелом",x+12,y+308,142,20,1,()->{help=false;minecraft.gui.setScreen(null);GorodClient.edit();});
        button("История мира",x+160,y+308,115,20,2,()->GorodClient.history(0,0));
        button("Из мира",x+281,y+308,116,20,1,()->{minecraft.gui.setScreen(null);GorodClient.startImport();});
    }
    private void historyStep(int delta){
        int next=history.page()+delta;
        if(next>=0&&next*HistoryPage.PAGE<history.total())GorodClient.historyQuery(history.tab(),next,history.query(),history.category());
    }
    private void runSearch(){
        if(rename!=0)GorodClient.group(rename,searchText);
        else GorodClient.historyQuery(history.tab(),0,searchText,history.category());
    }
    private void historyMap(int x,int y,int size){
        rect(x,y,size,size,0xff101522);
        for(int i=1;i<8;i++){
            int u=i*size/8;
            rect(x+u,y,1,size,0xff21283b);rect(x,y+u,size,1,0xff21283b);
        }
        if(selected==null)return;
        var a=selected.area();
        int l=a.x0(),n=a.z0(),r=a.x1(),f=a.z1();
        for(var e:history.map()){
            l=Math.min(l,e.x0());r=Math.max(r,e.x1());n=Math.min(n,e.z0());f=Math.max(f,e.z1());
        }
        double scale=(size-12.)/Math.max(1,Math.max(r-l+1,f-n+1));
        double cx=x+size*.5-(l+r)*.5*scale,cz=y+size*.5-(n+f)*.5*scale;
        for(var e:history.map().reversed()){
            int u=(int)(cx+e.x0()*scale),v=(int)(cz+e.z0()*scale);
            int dx=Math.max(2,(int)((e.x1()-e.x0()+1)*scale)),dz=Math.max(2,(int)((e.z1()-e.z0()+1)*scale));
            rect(u,v,dx,dz,MAP_COLOUR[Math.clamp(e.type(),0,7)]);
        }
        int u=(int)(cx+a.x0()*scale),v=(int)(cz+a.z0()*scale);
        int dx=Math.max(3,(int)((a.x1()-a.x0()+1)*scale)),dz=Math.max(3,(int)((a.z1()-a.z0()+1)*scale));
        rect(u-2,v-2,dx+4,dz+4,0xffffbf58);rect(u,v,dx,dz,0xffffffff);
        text("С",x+5,y+5,PALE);
    }
    private void drawHistory(){
        int width=Math.min(w-24,810),x=(w-width)/2,y=(h-414)/2;
        rect(x,y,width,414,PANEL);rect(x,y,3,414,ON);
        text("ИСТОРИЯ МИРА",x+16,y+15,MINT);
        text("Действий  "+history.done()+"    Отменено  "+history.undone(),x+145,y+15,PALE);
        button("Из мира",x+width-242,y+8,78,22,1,()->{minecraft.gui.setScreen(null);GorodClient.startImport();});
        button("Редактор",x+width-159,y+8,83,22,0,()->minecraft.gui.setScreen(new EditorScreen()));
        button("Закрыть",x+width-72,y+8,60,22,0,this::onClose);
        int unit=(width-26)/3;
        for(int i=0;i<3;i++){int j=i;
            button(new String[]{"Постройки","Все действия","Отменённые"}[i],x+13+unit*i,y+39,unit-3,21,history.tab()==i?1:0,()->GorodClient.historyQuery(j,0,history.query(),history.category()));
        }
        int field=width-273;
        rect(x+13,y+66,field,21,FIELD);
        if(typing)rect(x+13,y+86,field,1,MINT);
        String q=(rename==0?"Поиск   ":"Группа   ")+searchText+(typing?"_":"");
        if(!typing&&searchText.isEmpty())q="Название, группа или X Z";
        text(crop(q,field-15),x+21,y+72,typing?TEXT:PALE);
        action(x+13,y+66,field,21,()->typing=true);
        button(rename==0?"Найти":"Записать",x+width-255,y+66,76,21,1,this::runSearch);
        button("×",x+width-176,y+66,24,21,0,()->GorodClient.history(history.tab(),0));
        button(HistoryPage.TYPES[history.category()]+"  ›",x+width-149,y+66,135,21,0,
            ()->GorodClient.historyQuery(history.tab(),0,history.query(),(history.category()+1)%HistoryPage.TYPES.length));
        int index=0,area=width-224;
        for(var e:history.rows()){
            int v=y+95+index++*41;
            rect(x+13,v,area,38,e==selected?ON:hover(x+13,v,area,38)?HOVER:FIELD);
            StyleIcons.draw(g,e.icon(),x+16,v+2,33);
            text(crop(e.title(),166),x+55,v+6,TEXT);
            text(crop(e.group().isEmpty()?HistoryPage.TYPES[e.area().type()]:e.group(),166),x+55,v+22,e==selected?MINT:PALE);
            text(crop("X "+e.site().getX()+"  Y "+e.site().getY()+"  Z "+e.site().getZ(),area-303),x+231,v+6,PALE);
            text(String.format(Locale.ROOT,"%,d",e.count()).replace(',',' ')+" бл.",x+231,v+22,e==selected?TEXT:MUTED);
            action(x+13,v,area-86,38,()->{selected=e;typing=false;rename=0;searchText=history.query();GorodClient.mark(e);});
            if(e.live())button("Правка",x+area-67,v+8,72,22,0,()->GorodClient.select(e.id()));
            else center(history.tab()==2?"Отменено":"Архив",x+area-32,v+14,PALE);
        }
        int col=x+width-200;
        historyMap(col,y+95,186);
        if(selected!=null){
            button("Показать в мире",col,y+287,186,23,1,()->{onClose();GorodClient.mark(selected);GorodClient.tell(selected.title()+" · "+selected.site().toShortString());});
            if(selected.live())button("Задать группу",col,y+316,186,21,0,()->{rename=selected.id();typing=true;searchText=selected.group();});
        }else center("Записей нет",x+area/2,y+182,PALE);
        int pages=Math.max(1,(history.total()+HistoryPage.PAGE-1)/HistoryPage.PAGE);
        button("<",x+14,y+351,32,22,0,()->historyStep(-1));
        center((history.page()+1)+" / "+pages,x+95,y+358,PALE);
        button(">",x+144,y+351,32,22,0,()->historyStep(1));
        text("Всего  "+history.total(),x+200,y+358,MINT);
        if(history.done()>0)button("Отменить последнее",x+width-328,y+351,158,22,0,()->{onClose();GorodClient.undo();});
        if(history.undone()>0)button("Вернуть последнее",x+width-164,y+351,151,22,1,()->{onClose();GorodClient.redo();});
        text(rename!=0?"Введи название группы и нажми Enter. Пустое имя снимает группу.":"Выбери строку для подсветки. Поиск по X Z находит и участки, через которые проходит точка.",x+15,y+389,PALE);
    }
    private void contents(){help=true;seamMenu=buildMenu=false;inventory=true;shelf=false;contentsPage=0;}
    private String inventoryTitle(){
        if(plan==null||plan.features.isEmpty())return "Состав участка";
        int id=settings.space;
        if(settings.mode==4&&(id==15||id==36||id==19)){
            int pieces=0;
            for(String label:id==15?Yard.PLAY:id==19?Yard.GYM:Yard.SKATE)pieces+=plan.features.getOrDefault(label,0);
            return "Оборудование   ·   "+pieces+"   ›";
        }
        return "Состав участка    ›";
    }
    private void inventoryDialog(){
        var s=settings;
        int boxW=344,boxH=344,x=modalX=(w-boxW)/2,y=modalY=(h-boxH)/2;
        rect(0,0,w,h,0xc0060d14);rect(x-1,y-1,boxW+2,boxH+2,BORDER);rect(x,y,boxW,boxH,PANEL);
        text("СОСТАВ",x+13,y+13,MINT);
        text(crop(Catalog.label(s),201),x+76,y+13,TEXT);
        button("×",x+boxW-30,y+7,20,19,0,()->help=false);
        text("Наполнение",x+13,y+39,PALE);
        for(int i=0;i<3;i++){
            int t=i;
            button(DETAIL[i],x+94+80*i,y+34,77,19,s.detail==i?1:0,()->{s.detail=t;contentsPage=0;rebuild();});
        }
        text(s.mode==4&&!s.ribbon()?"При увеличении участка меняется состав и планировка.":"Уровень детализации меняет оформление проекта.",x+13,y+63,MUTED);
        if(plan==null)return;
        var all=new ArrayList<>(plan.features.entrySet());
        int pages=Math.max(1,(all.size()+10)/11);
        contentsPage=Math.min(contentsPage,pages-1);
        for(int i=0;i<11&&11*contentsPage+i<all.size();i++){
            int yy=y+83+i*20;
            var row=all.get(11*contentsPage+i);
            rect(x+12,yy,boxW-24,18,i%2==0?FIELD:BASE);
            text(crop(row.getKey(),248),x+20,yy+5,TEXT);
            String n=""+row.getValue();
            text(n,x+boxW-20-font.width(n),yy+5,MINT);
        }
        if(all.isEmpty())center("Дополнительных объектов нет",w/2,y+142,MUTED);
        if(pages>1){
            button("‹",x+12,y+310,24,21,0,()->contentsPage=Math.max(0,contentsPage-1));
            center((contentsPage+1)+" / "+pages,x+62,y+317,PALE);
            button("›",x+88,y+310,24,21,0,()->contentsPage=Math.min(pages-1,contentsPage+1));
        }
        button("К модели",x+boxW-126,y+310,114,21,2,()->help=false);
    }
    private void pavingLimit(int limit){
        settings.paveGap=Math.clamp(limit,0,24);
        if(settings.mode==0&&settings.rowCount>1)rebuild();
    }
    private void pavingDialog(){
        int boxW=368,boxH=326,x=modalX=(w-boxW)/2,y=modalY=(h-boxH)/2;
        rect(0,0,w,h,0xc0060d14);
        rect(x-1,y-1,boxW+2,boxH+2,0xff3a566b);rect(x,y,boxW,boxH,PANEL);
        text("СТЫКИ  /  ТРОТУАРЫ",x+14,y+13,MINT);
        button("×",x+boxW-30,y+7,20,19,0,()->help=false);
        text("При постройке заполнять промежутки до",x+14,y+42,TEXT);
        int n=settings.paveGap;
        button("−",x+246,y+35,21,20,0,()->pavingLimit(n-1));
        center(n==0?"Выкл.":n+" бл.",x+300,y+42,MINT);
        button("+",x+333,y+35,21,20,0,()->pavingLimit(n+1));
        int i=0;
        for(int v:new int[]{0,1,2,4,8,12,16,24})
            button(v==0?"Выкл.":""+v,x+14+i++*43,y+64,39,20,n==v?1:0,()->pavingLimit(v));
        text("Участки должны быть на одной высоте. Плитка",x+14,y+98,PALE);
        text("появится на земле между краями покрытий.",x+14,y+112,PALE);
        text("Места укладки подсвечиваются бирюзовым.",x+14,y+126,MINT);
        rect(x+14,y+146,boxW-28,1,BORDER);
        text("Наведи прицел на землю в зазоре до 24 блоков",x+14,y+158,TEXT);
        text("или во дворе. Нажми кнопку или введи /gorod pave.",x+14,y+172,PALE);
        button("Под прицелом",x+14,y+193,155,25,0,()->{help=false;onClose();GorodClient.pave();});
        button("Выделить область",x+175,y+193,boxW-189,25,2,()->{help=false;onClose();GorodClient.startPaving();});
        text("ЛКМ ставит углы. ПКМ укладывает плитку.",x+14,y+228,PALE);
        button("Соединить дороги",x+14,y+252,163,26,1,()->{help=false;onClose();GorodClient.connect();});
        button("Плиты на фонари",x+183,y+252,boxW-197,26,1,()->{help=false;onClose();GorodClient.simple(Request.CAPS);});
        button("Выезд с парковки",x+14,y+284,163,25,1,()->{help=false;onClose();GorodClient.parking();});
        if(hover(x+14,y+284,163,25))hint="Наведи прицел на асфальт внутри стоянки";
        button("Восстановить кроны",x+183,y+284,boxW-197,25,0,()->{help=false;onClose();GorodClient.simple(Request.TREES);});
    }
    private void constructionOptions(){
        help=buildMenu=true;seamMenu=shelf=inventory=false;
    }
    private void constructionDialog(){
        int boxW=374,boxH=303,x=modalX=(w-boxW)/2,y=modalY=(h-boxH)/2;
        rect(0,0,w,h,0xc0060d14);
        rect(x-1,y-1,boxW+2,boxH+2,0xff3a566b);rect(x,y,boxW,boxH,PANEL);
        text("СТРОИТЕЛЬСТВО",x+14,y+13,MINT);
        button("×",x+boxW-30,y+7,20,19,0,()->help=false);
        text("Скорость",x+14,y+36,PALE);
        for(int i=0;i<4;i++){int v=i;
            button(SPEED[i],x+14+87*i,y+52,84,21,settings.speed==i?1:0,()->{settings.speed=v;rebuild();});
        }
        String[] toggles={"Краны и дорожная техника","Строительные леса","Ограждения и конусы"};
        for(int i=0;i<3;i++){
            int id=i,yy=y+84+i*26;
            boolean set=i==0?settings.machines:i==1?settings.scaffold:settings.safety;
            text(toggles[i],x+15,yy+6,TEXT);
            button(set?"Вкл.":"Выкл.",x+290,yy,70,21,set?1:0,()->{
                if(id==0)settings.machines=!set;else if(id==1)settings.scaffold=!set;else settings.safety=!set;rebuild();
            });
        }
        text("Отступ лесов от выступов",x+15,y+173,TEXT);
        button("−",x+248,y+166,26,21,0,()->{settings.clearance--;rebuild();});
        center(settings.clearance+" бл.",x+304,y+173,MINT);
        button("+",x+334,y+166,26,21,0,()->{settings.clearance++;rebuild();});
        rect(x+15,y+200,344,1,BORDER);
        if(Clearance.supports(settings)){
            button("Замена препятствий     "+(settings.replace?"Вкл.":"Выкл."),x+14,y+205,346,21,settings.replace?1:0,()->settings.replace=!settings.replace);
            text("Контейнеры и бедрок сохраняются.",x+15,y+234,PALE);
        }else text("Техника подбирается под проект.",x+15,y+219,PALE);
        if(tape!=null&&tape.animate){
            button("▶  Показать стройку    ·    "+String.format(Locale.ROOT,"%.1f",tape.end/20.0)+" с",x+14,y+256,346,28,2,()->{help=false;play();});
        }else button("Готово    ·    установка сразу",x+14,y+256,346,28,2,()->help=false);
    }
    private void dialog(){
        if(help&&buildMenu){constructionDialog();return;}
        if(help&&seamMenu){pavingDialog();return;}
        if(inventory&&help){inventoryDialog();return;}
        if(help&&shelf){shelfDialog();return;}
        int boxW=help?362:266,boxH=help?333:117;
        int x=modalX=(w-boxW)/2,y=modalY=(h-boxH)/2;
        rect(0,0,w,h,0xc0060d14);
        rect(x-1,y-1,boxW+2,boxH+2,0xff3a566b);rect(x,y,boxW,boxH,PANEL);
        text(help?"УПРАВЛЕНИЕ":"КОД ВАРИАНТА",x+14,y+13,MINT);
        button("×",x+boxW-30,y+7,20,19,0,()->{help=false;editSeed=false;});
        if(editSeed){
            text("Введи до шести цифр или букв A–F.",x+14,y+33,PALE);
            rect(x+14,y+49,boxW-28,22,BASE);
            text("#"+seedText+"_",x+22,y+56,TEXT);
            button("Применить",x+14,y+81,boxW-28,22,2,this::applySeed);
            return;
        }
        String[] lines={
            "В творческом режиме выбери ровную площадку.",
            "В редакторе перетащи модель мышью для поворота.",
            "ЛКМ по фасаду открывает палитру. Тяни за стрелки,",
            "чтобы изменить размеры. Справа на модели — срезы.",
            "Нажми «Разместить в мире» и наведи прицел на землю.",
            "ЛКМ    Закрепить или снять привязку. Стрелки сдвигают.",
            "ПКМ    Построить по показанному контуру",
            "R         Повернуть на 90°       V    Сменить вариант",
            "Колесо    Этажи, длина или ширина проекта",
            "Esc     Выйти без строительства",
            "Alt    Круговое меню        Shift + стрелки    Шаг 5",
            "Для дорог и аллей укажи начало ЛКМ, затем конец",
            "и нажми ПКМ. «Серия» позволяет строить повторно.",
            "На изгибах ставь точки ЛКМ, закончи маршрут ПКМ.",
            "Backspace удаляет последнюю точку. До 12 отрезков.",
            "/gorod undo   Отменить      /gorod redo   Вернуть",
            "/gorod edit     Изменить постройку под прицелом",
            "/gorod history    История   /gorod import   Из мира",
            "/gorod caps    Плиты    /gorod connect    Соединить"
        };
        text("Меню города",x+14,y+38,PALE);
        button(binding?"Нажми клавишу":GorodClient.open.getTranslatedKeyMessage().getString(),
            x+112,y+31,136,21,binding?1:2,()->{binding=true;bindingHint="";});
        button("Сбросить",x+253,y+31,boxW-267,21,0,()->menuKey(GorodClient.open.getDefaultKey()));
        text(crop(binding?"Esc отменяет выбор":bindingHint.isEmpty()?"Нажми на клавишу, чтобы назначить другую.":bindingHint,boxW-28),x+14,y+58,MINT);
        int yy=y+77;
        for(int i=0;i<lines.length;i++){
            if(i==5||i==11||i==15)yy+=6;
            text(lines[i],x+14,yy,i==15?MINT:i>=5&&i<11?TEXT:PALE);
            yy+=12;
        }
    }
    private void applySeed(){
        if(!seedText.isEmpty()){settings.seed=Integer.parseInt(seedText,16);rebuild();}
        editSeed=false;
    }
    private void properties(){
        Settings s=settings;
        int x=right+10,span=pane-20,y=TOP+10;
        if(s.mode==5){
            button("Деревья · 370",x,y-4,span/2-2,21,0,this::showTrees);
            button("Кисть леса",x+span/2+1,y-4,span-span/2-1,21,2,ForestBrush::open);
            if(Forest.active(s)){
                var tree=Forest.current(s);
                int height=tree.height(s),diameter=tree.breadth(height,s.treeSpan);
                button(s.woodland?"Роща  ·  сменить":"Ряды  ·  сменить",x,y+21,span-46,19,s.woodland?1:0,()->{s.woodland=!s.woodland;rebuild();});
                if(s.woodland){
                    for(int i=0;i<4;i++){
                        int bit=1<<i;
                        button(Forest.species[i],x+i*(span/4),y+46,span/4-2,18,(s.forestMix&bit)!=0?1:0,
                           ()->{if(s.forestMix!=bit)s.forestMix^=bit;rebuild();});
                    }
                    number("Высота",height,y+70,3,tree.maxHeight(),1,v->s.treeHeight=v);
                    number("От, %",s.forestMin,y+99,50,125,5,v->s.forestMin=v);
                    number("До, %",s.forestMax,y+128,s.forestMin,150,5,v->s.forestMax=v);
                    number("В группе",s.rowCount,y+157,1,5,1,v->s.rowCount=v);
                    number("Групп",s.density+1,y+186,1,4,1,v->s.density=v-1);
                    number("Интервал",s.clearX,y+215,0,24,1,v->s.clearX=v);
                    number("До зданий",s.forestMargin,y+244,0,10,1,v->s.forestMargin=v);
                    toggle("Серия",s.repeated,y+275,()->s.repeated=!s.repeated);
                    text("V меняет состав и повороты.",x,y+303,MUTED);return;
                }
                button("1:1",x+span-42,y+21,42,18,0,()->{s.treeHeight=s.treeSpan=0;rebuild();});
                number("Высота",height,y+47,3,tree.maxHeight(),1,v->s.treeHeight=v);
                number("Размах",diameter,y+80,3,tree.maxSpan(),1,v->s.treeSpan=v);
                toggle("Пропорции",s.treeSpan==0,y+115,()->{s.treeSpan=s.treeSpan==0?diameter:0;rebuild();});
                number("В ряду",s.rowCount,y+146,1,5,1,v->s.rowCount=v);
                number("Рядов",s.density+1,y+179,1,4,1,v->s.density=v-1);
                number("Интервал",s.clearX,y+212,0,24,1,v->s.clearX=v);
                toggle("Серия",s.repeated,y+246,()->s.repeated=!s.repeated);
                text("Оригинал   "+tree.dimensions(),x,y+277,PALE);
                text("Колесо меняет высоту.",x,y+295,MUTED);
                if(plan!=null)text("На участке   "+s.rowCount*(s.density+1)+" шт.",x,y+313,MINT);
                return;
            }
            text(crop(Catalog.label(s),span),x,y+25,TEXT);
            number("Размер",s.detail+1,y+48,1,3,1,v->s.detail=v-1);
            number("В ряду",s.rowCount,y+83,1,5,1,v->s.rowCount=v);
            number("Рядов",s.density+1,y+118,1,4,1,v->s.density=v-1);
            number("Интервал",s.clearX,y+153,0,24,1,v->s.clearX=v);
            toggle("Серия",s.repeated,y+193,()->s.repeated=!s.repeated);
            text("В мире колесо меняет размер.",x,y+228,PALE);
            text("R поворачивает всю посадку.",x,y+243,PALE);
            text("Режим «Серия» позволяет",x,y+268,MUTED);
            text("ставить объект повторно.",x,y+283,MUTED);
            if(plan!=null)text("На участке   "+s.rowCount*(s.density+1)+" шт.",x,y+311,MINT);
            return;
        }
        String[] tabs=s.mode==1?new String[]{"Дорога","Тротуар","Детали","Блоки"}:
            s.mode==3?new String[]{"Размер","Фасад","Детали","Блоки"}:
            s.mode==4?new String[]{"Размер","Декор","Наборы","Блоки"}:
            s.mode==2?new String[]{"Участки","Улицы","Детали","Блоки"}:new String[]{"Форма","Фасад","Детали","Блоки"};
        if(s.special())tabs=new String[]{"Размер","Декор","Стройка","Блоки"};
        if(s.group())tabs=new String[]{"Группа","Секции","Детали","Блоки"};
        if(s.mode==0||s.mode==2){
            int part=span/3;
            button(s.mode==2?"Проекты":"Варианты",x,y-4,part+6,17,1,()->{if(s.mode==2)chooser=2;else choose(s.style);});
            button("Двор",x+part+8,y-4,part-12,17,s.court==0?0:1,()->chooser=1);
            if(s.group())button("Секции",x+part*2-2,y-4,span-part*2+2,17,0,()->tab=1);
            else button(tab==4?"‹ Назад":"Отступы",x+part*2-2,y-4,span-part*2+2,17,tab==4?1:0,()->tab=tab==4?0:4);
        }else{
            button("Варианты   ›",x,y-4,span/2-2,17,1,()->choose(Catalog.current(s)));
            if(s.mode==1)button(Transport.name(s),x+span/2,y-4,span/2,17,0,()->chooser=9);
            else if(s.lots())button(tab==4?"‹ Назад":"Расстояния",x+span/2,y-4,span/2,17,tab==4?1:0,()->tab=tab==4?0:4);
            else button("Вариант   V",x+span/2,y-4,span/2,17,0,this::newVariant);
        }
        y+=20;
        for(int i=0;i<tabs.length;i++){
            int t=i,b=span/tabs.length;
            button(tabs[i],x+b*i,y,b-1,18,tab==i?1:0,()->{tab=t;rolePage=0;});
        }
        y+=30;
        if(s.group()&&tab==0){groupPanel(s,x,y,span);return;}
        if(s.group()&&tab==1||s.mode==2&&tab==5){sectionPanel(s,x,y,span);return;}
        if(tab==4){
            if(s.lots()||s.mode==0||s.mode==2){spacingProperties(s,x,y,span);return;}
            tab=0;
        }
        if(tab==3){
            int pages=s.mode==2?3:s.mode==1?1:2;
            if(pages>1){
                String[] section=s.mode==2?new String[]{"Основные","Детали","Улица"}:s.mode>=3?new String[]{"Основные","Мощение"}:new String[]{"Основные","Детали"};
                for(int i=0;i<pages;i++){
                    int a=i;button(section[a],x+i*(span/pages),y,span/pages-2,18,rolePage==i?1:0,()->rolePage=a);
                }
                y+=25;
            }
            int dy=Math.clamp((h-FOOT-y-56)/6,25,38);
            int start=s.mode==1||s.mode>=3&&rolePage==1?12:rolePage*6;
            for(int i=start;i<Math.min(16,start+6);i++){
                int slot=i;
                Block b=BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(palette[i]));
                rect(x,y,span,dy-3,hover(x,y,span,dy-3)?HOVER:FIELD);
                g.item(b.asItem().getDefaultInstance(),x+3,y+(dy-19)/2);
                text(s.river()?new String[]{"Берег","Стена","Край","Линия"}[i-12]:s.byRail()&&i==13?"Насыпь":PARTS[i],x+24,y+(dy-11)/2,TEXT);
                text(crop(b.getName().getString(),span-82),x+77,y+(dy-11)/2,s.materials[i].isEmpty()?MUTED:MINT);
                actions.add(new Hit(x,y,span,dy-3,()->selectPart(slot),()->{s.materials[slot]="";rebuild();}));
                y+=dy;
            }
            button("Восстановить палитру",x,y+2,span,20,0,()->{Arrays.fill(s.materials,"");rebuild();});
            text("ПКМ сбрасывает один материал",x,y+29,MUTED);
            return;
        }
        if(s.special()){transportProperties(s,x,y,span);return;}
        if(s.mode==4||s.mode==3&&tab!=2||s.mode==2&&tab==0){urbanProperties(s,x,y,span);return;}
        if(s.mode==1||s.mode==2&&tab==1){
            if(tab==0||s.mode==2){
                text("Полосы",x,y+5,PALE);
                int cell=(span-75)/3;
                for(int i=1;i<=3;i++){
                    int n=i*2;
                    button(""+n,x+75+cell*(i-1),y,cell-2,18,s.lanes==n?1:0,()->{s.lanes=n;rebuild();});
                }
                y+=25;
                text("Ширина",x,y,PALE);text(Streets.width(s)+" бл.",x+78,y,MINT);y+=18;
                number("Число полос",s.lanes,y,1,6,1,v->s.lanes=v);y+=30;
                if(s.mode==1){
                    number(s.bend==4?"Образец":"Длина",s.length,y,12,320,1,v->s.length=v);y+=30;
                    if(s.bend==1||s.bend==2||s.bend==4){
                        number("Радиус",s.radius,y,5,50,1,v->s.radius=v);y+=31;
                    }
                }
                select("Осевая",MARKINGS,s.marking,y,v->s.marking=v);y+=23;
                select("Разделитель",DIVIDE,s.divider,y,v->s.divider=v);y+=23;
                toggle("Пешеходные переходы",s.crosswalk,y,()->s.crosswalk=!s.crosswalk);y+=30;
                if(s.mode==2){
                    select("Тротуар",PAVING,s.sidewalk,y,v->s.sidewalk=v);y+=23;
                    number("Ширина тротуара",s.walk,y,0,Math.max(6,Frontage.room(s)),1,v->s.walk=v);y+=30;
                    select("Фонари",LAMPS,s.lamp,y,v->s.lamp=v);y+=22;
                    toggle("Фонари вдоль улиц",s.fixtures,y,()->s.fixtures=!s.fixtures);
                }else if(s.bend==4){
                    select("Маршрут",new String[]{"Открытый","Кольцо по точкам","Круг по радиусу"},s.loop,y,v->{s.loop=v;s.route=new int[0];});y+=25;
                    text(s.loop==2?"ЛКМ центр, ПКМ край круга.":s.loop==1?"ЛКМ точки, ПКМ замкнуть.":"ЛКМ точки, ПКМ построить.",x,y,MUTED);
                }else if(s.bend==0){
                    text("ЛКМ ставит начало, ПКМ — конец.",x,y,MUTED);
                    button("Вставить перекрёсток",x,y+15,span,21,2,()->{minecraft.gui.setScreen(null);GorodClient.startInsertion();});
                    text("Наведи на готовую дорогу.",x,y+43,MINT);
                }else if(s.bend==3||s.bend==5){
                    text(s.bend==5?"Подведи дороги к трём сторонам.":"Съезды откроются при стыковке.",x,y,PALE);
                    button("Вставить перекрёсток",x,y+16,span,21,2,()->{minecraft.gui.setScreen(null);GorodClient.startInsertion();});
                    text("Ширина по готовым улицам.",x,y+44,MINT);
                }
            }else if(tab==1){
                select("Тротуар",PAVING,s.sidewalk,y,v->{s.sidewalk=v;s.materials[12]="";});y+=24;
                number("Ширина тротуара",s.walk,y,0,6,1,v->s.walk=v);y+=31;
                select("Газон у дороги",new String[]{"Нет","Полоса 1","Полоса 2"},s.grass,y,v->s.grass=v);y+=27;
                toggle("Фонари",s.fixtures,y,()->s.fixtures=!s.fixtures);y+=25;
                select("Тип фонаря",LAMPS,s.lamp,y,v->{s.lamp=v;s.fixtures=true;});y+=23;
                number("Шаг фонарей",s.spacing,y,6,32,1,v->s.spacing=v);y+=30;
                toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=25;
                select("Порода",TREES,s.tree,y,v->{s.tree=v;s.trees=true;});y+=23;
                number("Шаг посадки",s.planting,y,4,26,1,v->s.planting=v);y+=32;
                if(s.walk==0)text("Нужен тротуар шириной от 1 блока",x,y,0xffffbf99);
            }else{
                text("ОСНАЩЕНИЕ УЛИЦЫ",x,y,MUTED);y+=17;
                toggle("Озеленение",s.trees,y,()->s.trees=!s.trees);y+=26;
                toggle("Уличное освещение",s.fixtures,y,()->s.fixtures=!s.fixtures);y+=26;
                toggle("Пешеходные переходы",s.crosswalk,y,()->s.crosswalk=!s.crosswalk);y+=30;
                select("Разметка",MARKINGS,s.marking,y,v->s.marking=v);y+=24;
                select("Разделитель",DIVIDE,s.divider,y,v->s.divider=v);y+=32;
                select("Наполнение",DETAIL,s.detail,y,v->s.detail=v);y+=27;
                text("БЫСТРЫЕ НАБОРЫ",x,y,MUTED);y+=16;
                String[] presets={"Жилая улица","Бульвар","Проспект","Шоссе"};
                for(int i=0;i<4;i++){int j=i;button(presets[i],x+(i%2)*(span/2),y+i/2*23,span/2-2,21,0,()->streetPreset(j));}
            }
            return;
        }
        if(tab==0){
            String name=STYLES[s.style];
            text(crop(name,span),x,y,TEXT);y+=16;
            number("Этажи",s.floors,y,1,s.maxFloors(),1,v->s.floors=v);y+=28;
            number("Ширина",s.width,y,15,s.maxWidth(),2,v->s.width=v);y+=28;
            number("Глубина",s.depth,y,13,s.maxDepth(),2,v->s.depth=v);y+=33;
            text("ФОРМА",x,y,MUTED);y+=14;
            for(int i=0;i<SHAPES.length;i++){
                int cell=span/4,xx=x+(i%4)*cell,yy=y+(i/4)*27,t=i;
                boolean selected=s.shape==i;
                rect(xx,yy,cell-2,25,selected?0xff4555c1:hover(xx,yy,cell-2,25)?HOVER:FIELD);
                shapeIcon(xx+cell/2-1,yy+7,i,selected?TEXT:PALE);
                center(SHAPES[i],xx+cell/2-1,yy+15,selected?TEXT:PALE);
                action(xx,yy,cell-2,25,()->{s.shape=t;rebuild();});
            }
            y+=109;
            text("Число домов",x,y+4,PALE);
            for(int i=0;i<5;i++){
                int n=i+1,unit=(span-74)/5;
                button(""+n,x+74+unit*i,y,unit-2,18,s.rowCount==n?1:0,()->{s.rowCount=n;rebuild();});
            }
            if(s.rowCount>1)number("Между домами",s.gap,y+23,6,32,1,v->s.gap=v);
            if(s.court!=0)number("Глубина двора",s.courtDepth,y+(s.rowCount>1?51:25),13,41,2,v->s.courtDepth=v);
            else button("Добавить двор   ›",x,y+(s.rowCount>1?52:26),span,18,0,()->chooser=1);
        }else if(tab==1){
            select("Ритм",new String[]{"Авто","Частый","Средний","Редкий","Широкий"},s.pitch,y,v->s.pitch=v);y+=24;
            select("Окна",new String[]{"Авто","Узкие","Широкие","Панорамные"},s.windows,y,v->s.windows=v);y+=24;
            select("Рама фасада",new String[]{"Авто","Нет","Пилястры","По углам"},s.frame,y,v->s.frame=v);y+=24;
            select("Углы",new String[]{"Авто","Плоские","Выступы","Акцентные"},s.corners,y,v->s.corners=v);y+=24;
            select("Карниз",new String[]{"Авто","Нет","Каждый этаж","Через два этажа"},s.cornice,y,v->s.cornice=v);y+=24;
            select("Вход",new String[]{"Авто","Простой","Стеклянный","Портал"},s.porch,y,v->s.porch=v);y+=24;
            select("Ограждение",new String[]{"Авто","Металл","Стекло","Дерево"},s.rail,y,v->s.rail=v);y+=24;
            select("Торец",MURALS,s.mural,y,v->s.mural=v);y+=24;
            select("Крыша",ROOFS,s.roof,y,v->s.roof=v);y+=26;
            toggle("Балконы",s.balconies,y,()->s.balconies=!s.balconies);y+=24;
            toggle("Освещение",s.lights,y,()->s.lights=!s.lights);
        }else{
            text("СТРОИТЕЛЬСТВО",x,y,MUTED);y+=16;
            select("Скорость",SPEED,s.speed,y,v->s.speed=v);y+=24;
            button("Техника, леса и ограждения   ›",x,y,span,20,0,this::constructionOptions);y+=25;
            if(tape!=null&&tape.animate){
                button(previewing?"Остановить показ":"▶  Показать стройку   "+String.format(Locale.ROOT,"%.1f",tape.end/20.0)+" с",x,y,span,20,1,this::play);
            }else text("Быстрая установка без анимации",x,y+5,MUTED);
            y+=35;
            if(s.mode==3){
                text("ОТДЕЛКА",x,y,MUTED);y+=16;
                select("Палитра",Catalog.THEMES,s.theme,y,v->s.theme=v);y+=25;
                toggle("Обстановка помещений",s.interior,y,()->s.interior=!s.interior);y+=23;
                toggle("Лестничные марши",s.stairs,y,()->s.stairs=!s.stairs);y+=23;
                toggle("Показывать входы",markers,y,()->markers=!markers);y+=31;
                select("Наполнение",DETAIL,s.detail,y,v->s.detail=v);y+=29;
                text("Для просмотра этажей потяни",x,y,PALE);
                text("ползунок на модели справа.",x,y+14,PALE);
                return;
            }
            if(s.mode==0){
                select("Палитра",Catalog.THEMES,s.theme,y,v->s.theme=v);y+=23;
                select("Первый этаж",new String[]{"Как в стиле","Витрины","Колонны","Палисадник"},s.ground,y,v->s.ground=v);y+=23;
                select("На крыше",new String[]{"Как в стиле","Панели","Вентиляция","Пергола"},s.attic,y,v->{s.attic=v;if(v>0)s.roof=1;});y+=23;
                select("Террасы",new String[]{"Как в стиле","Кусты","Стекло","Подсветка"},s.terrace,y,v->s.terrace=v);y+=23;
                select("Балконы",new String[]{"Как в стиле","Каждый этаж","Каждый 2-й","Каждый 3-й","Каждый 4-й"},s.balconyStep,y,v->{s.balconyStep=v;s.balconies=true;});y+=23;
                toggle("Обстановка комнат",s.interior,y,()->s.interior=!s.interior);y+=23;
                toggle("Лестничные марши",s.stairs,y,()->s.stairs=!s.stairs);y+=23;
                select("Наполнение",DETAIL,s.detail,y,v->s.detail=v);y+=23;
                planting(s,x,y,span);
                return;
            }
            select("Палитра",Catalog.THEMES,s.theme,y,v->s.theme=v);y+=24;
            select("Крыша",ROOFS,s.roof,y,v->s.roof=v);y+=24;
            select("Торец",MURALS,s.mural,y,v->s.mural=v);y+=24;
            toggle("Балконы",s.balconies,y,()->s.balconies=!s.balconies);y+=24;
            toggle("Освещение",s.lights,y,()->s.lights=!s.lights);y+=26;
            text("Озеленение улиц",x,y+5,PALE);y+=21;
            planting(s,x,y,span);
        }
    }
    private int gapLimit(Settings s,boolean depth){
        if(!keepCounts||!s.repeatGrid())return 24;
        var axis=Yard.axis(s,s.space,depth?s.depth:s.width,depth);
        if(axis.count()==1)return 24;
        int maximum=(depth?s.maxDepth():s.maxWidth())-2-axis.size();
        return Math.clamp(maximum/(axis.count()-1)-axis.size(),1,24);
    }
    private void changeSpacing(Settings s,int val,boolean vertical){
        boolean preserve=keepCounts&&s.repeatGrid()&&val>0;
        int nx=0,nz=0;
        if(preserve){
            nx=Yard.axis(s,s.space,s.width,false).count();
            nz=Yard.axis(s,s.space,s.depth,true).count();
            int bound=s.separate?gapLimit(s,vertical):Math.min(gapLimit(s,false),gapLimit(s,true));
            val=Math.min(val,bound);
        }
        if(vertical)s.clearZ=val;
        else{s.clearX=val;if(!s.separate||s.oneAxis())s.clearZ=val;}
        if(preserve){
            int size=Yard.axis(s,s.space,s.width,false).size();
            if(!vertical)s.width=Math.min(s.maxWidth(),(size+2+(nx-1)*(size+val))|1);
            if(vertical||!s.separate)s.depth=Math.min(s.maxDepth(),(size+2+(nz-1)*(size+val))|1);
        }
    }
    private void spacingProperties(Settings s,int x,int y,int span){
        if(s.mode==0){
            text("РЯД ДОМОВ",x,y,MUTED);y+=16;
            number("Число домов",s.rowCount,y,1,5,1,v->s.rowCount=v);y+=32;
            number("Между домами",s.gap,y,6,32,1,v->s.gap=v);y+=36;
            if(s.rowCount==1){text("Выбери два дома или больше,",x,y,PALE);text("чтобы увидеть разрыв в ряду.",x,y+13,PALE);y+=36;}
            if(s.towers()){
                text("БАШНИ В ОДНОМ ДОМЕ",x,y,MUTED);y+=18;
                if(s.maxTowerGap()>=4){
                    number("Между башнями",Math.max(3,s.towerGap()),y,3,s.maxTowerGap(),1,v->s.clearX=v);y+=34;
                    button("Автоматический разрыв",x,y,span,20,s.gx()==0?1:0,()->{s.clearX=0;rebuild();});y+=28;
                }
                text("Чем шире дом, тем больше",x,y,MUTED);text("допустимый разрыв.",x,y+14,MUTED);
            }else{
                text("Здесь также можно настроить",x,y,MUTED);
                text("зазор у форм «2 башни» и «3 башни».",x,y+14,MUTED);
            }
            return;
        }
        boolean quarter=s.mode==2,one=s.oneAxis();
        int lo=quarter?4:1,hi=quarter?16:24;
        text(quarter?"ОТСТУПЫ ОТ УЛИЦЫ":"МЕЖДУ ОБЪЕКТАМИ",x,y,MUTED);y+=17;
        int half=span/2;
        button("Авто",x,y,half-1,20,s.gx()==0?1:0,()->{
            s.clearX=s.clearZ=0;s.separate=false;keepCounts=false;rebuild();
        });
        button("Вручную",x+half,y,half,20,s.gx()>0?1:0,()->{
            if(s.gx()==0){changeSpacing(s,quarter?5:3,false);rebuild();}
        });y+=28;
        int current=s.gx()>0?s.gx():(quarter?5:Math.max(1,Yard.cellSize(s.space,s.detail)-(s.space==14||s.space==23||s.space==38?5:7)));
        if(!one){
            toggle("Раздельно по осям",s.separate,y,()->{
                if(s.separate){
                    int nx=s.repeatGrid()?Yard.axis(s,s.space,s.width,false).count():0;
                    int nz=s.repeatGrid()?Yard.axis(s,s.space,s.depth,true).count():0;
                    int gap=Math.min(current,Math.min(gapLimit(s,false),gapLimit(s,true)));
                    s.separate=false;s.clearX=s.clearZ=gap;
                    if(keepCounts&&s.repeatGrid()){
                        int size=Yard.axis(s,s.space,s.width,false).size();
                        s.width=(size+2+(nx-1)*(size+gap))|1;
                        s.depth=(size+2+(nz-1)*(size+gap))|1;
                    }
                }else{
                    if(s.gx()==0)changeSpacing(s,current,false);
                    s.clearZ=s.clearX;s.separate=true;
                }
            });y+=26;
        }
        int cap=Math.min(hi,s.separate?gapLimit(s,false):Math.min(gapLimit(s,false),gapLimit(s,true)));
        number(s.separate&&!one?"По ширине":quarter?"Отступ":"Расстояние",Math.min(current,cap),y,lo,cap,1,v->changeSpacing(s,v,false));y+=34;
        if(s.separate&&!one){
            number("По глубине",s.gz(),y,lo,Math.min(hi,gapLimit(s,true)),1,v->changeSpacing(s,v,true));y+=34;
        }
        if(quarter){
            text("Отступы измеряются в блоках.",x,y,PALE);
            text("Размер квартала меняется,",x,y+14,PALE);
            text("дома растут вместе с участком.",x,y+28,PALE);y+=51;
            text("Между фасадами",x,y,MUTED);
            text((Streets.width(s)+2*s.setbackX())+" × "+(Streets.width(s)+2*s.setbackZ())+" бл.",x+103,y,MINT);y+=24;
        }else if(s.repeatGrid()){
            toggle("Сохранять число рядов",keepCounts,y,()->keepCounts=!keepCounts);y+=28;
            var a=Yard.axis(s,s.space,s.width,false);
            var b=Yard.axis(s,s.space,s.depth,true);
            text("Сетка   "+a.count()+" × "+b.count()+"     /     "+s.width+" × "+s.depth+" бл.",x,y,MINT);y+=17;
            if(keepCounts){
                text("Участок меняется вместе с шагом.",x,y,PALE);
                text("Предел размера — 81 × 81 блок.",x,y+14,PALE);
            }else{
                text("Зазор между краями площадок",x,y,PALE);
                text("задаётся в блоках. На том же",x,y+14,PALE);
                text("участке поместится меньше рядов",x,y+28,PALE);
                text("при увеличении расстояния.",x,y+42,PALE);
            }
            y+=60;
        }else{
            text(s.space==20?"Ширина островка между группами":"Настрой интервал в блоках между",x,y,PALE);
            text(s.space==20?"мест задаётся в блоках.":"повторяющимися объектами.",x,y+14,PALE);
            text(s.space==20?"На узком участке помещается":"На небольшом участке может",x,y+33,PALE);
            text(s.space==20?"одна группа без островка.":"поместиться только один.",x,y+47,PALE);y+=68;
        }
        button("К размерам   ›",x,y,span,20,0,()->tab=0);
    }
    private void urbanProperties(Settings s,int x,int y,int span){
        if(s.mode==2){
            button("Готовые кварталы   ›",x,y,span,20,1,()->chooser=2);y+=26;
            button("Здания и дворы по участкам   ›",x,y,span,20,0,()->tab=5);y+=26;
            for(int i=0;i<4;i++){
                int j=i;
                select("Участок "+(i+1),Catalog.ZONES,s.plots[i],y,v->{s.plots[j]=v;s.heights[j]=0;if(v==22){section=j;tab=5;servicePage=0;chooser=6;}});y+=22;
            }
            number("Этажи до",s.floors,y,1,s.maxFloors(),1,v->{s.floors=v;Arrays.fill(s.heights,0);});y+=29;
            number("Ширина домов",s.width,y,s.minWidth(),s.maxWidth(),2,v->s.width=v);y+=29;
            number("Глубина домов",s.depth,y,s.minDepth(),s.maxDepth(),2,v->s.depth=v);y+=32;
            toggle("Разные стили жилья",s.mix,y,()->{s.mix=!s.mix;Arrays.fill(s.fronts,0);});y+=25;
            button("Отступы участков   ›",x,y,span,20,0,()->tab=4);
            return;
        }
        var item=Catalog.items(s.mode)[Catalog.current(s)];
        text(crop(item.name(),span),x,y,TEXT);y+=16;
        if(tab==0){
            number("Ширина",s.width,y,s.minWidth(),s.maxWidth(),2,v->s.width=v);y+=31;
            if(s.ribbon()&&plan!=null){
                text((s.curves?"Габарит по X   ":"С декором и бордюром   ")+(plan.maxX()-plan.minX()+1)+" бл.",x,y,MINT);y+=17;
            }
            number(s.ribbon()?"Длина":"Глубина",s.depth,y,s.minDepth(),s.maxDepth(),s.ribbon()?1:2,v->s.depth=v);y+=31;
        }
        if(s.mode==3){
            if(tab==0){
                number("Этажи",s.floors,y,1,s.maxFloors(),1,v->s.floors=v);y+=34;
                select("Корпус",new String[]{"Как в проекте","Прямой","С крыльями","Ступенями"},s.layout,y,v->s.layout=v);y+=24;
                select("Палитра",Catalog.THEMES,s.theme,y,v->s.theme=v);y+=27;
                toggle("Вывеска и символика",s.signs,y,()->s.signs=!s.signs);y+=25;
                toggle(s.service==62?"Солнечные навесы":"Козырёк у входа",s.canopy,y,()->s.canopy=!s.canopy);y+=25;
                if(s.service>=60&&s.service<=62){
                    toggle("Припаркованные машины",s.cars,y,()->s.cars=!s.cars);y+=28;
                }else{
                    if(s.service>=42&&s.service<=44){
                        toggle("Самолёты на перроне",s.cars,y,()->s.cars=!s.cars);y+=25;
                    }
                    if(s.service!=44){toggle("Обстановка помещений",s.interior,y,()->s.interior=!s.interior);y+=27;}
                }
                text(crop(item.hint(),span),x,y,MUTED);
            }else{
                select("Окна",new String[]{"Авто","Узкие","Широкие","Панорамные"},s.windows,y,v->s.windows=v);y+=26;
                toggle("Подсветка",s.lights,y,()->s.lights=!s.lights);y+=27;
                toggle("Вывеска и символика",s.signs,y,()->s.signs=!s.signs);y+=27;
                toggle("Навес над входом",s.canopy,y,()->s.canopy=!s.canopy);y+=33;
                text("ПЕРЕД ЗДАНИЕМ",x,y,MUTED);y+=16;
                if(s.width>=25){
                    toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=26;
                    select("Порода",TREES,s.tree,y,v->{s.tree=v;s.trees=true;});y+=26;
                }else{text("Деревья при ширине от 25 блоков",x,y,PALE);y+=20;}
                if(s.service!=15&&s.service!=22){
                    if(s.width>=27)toggle("Скамейки",s.benches,y,()->s.benches=!s.benches);
                    else text("Скамейки при ширине от 27 блоков",x,y,PALE);
                }
            }
            return;
        }
        int id=s.space;
        if(tab==0){
            select("Покрытие",new String[]{"Гладкий камень","Кам. кирпичи","Кирпичи","Андезит","Песчаник","Доски","Сланец"},s.paving,y,v->{s.paving=v;s.materials[12]="";});y+=24;
            select("Рисунок",new String[]{"Авто","Однотонный","Полосы","Сетка","Шахматы"},s.pattern,y,v->s.pattern=v);y+=26;
            toggle("Бордюр",s.edge,y,()->s.edge=!s.edge);y+=26;
            if(id==2||id>=5&&id<=11){
                number(id==2?"Полоса газона":"Ширина тропы",s.pathWidth,y,1,7,2,v->s.pathWidth=v);y+=32;
            }
            if(id==6||id==8||id==12||id==13){
                select("В центре",new String[]{"Авто","Фонтан","Монумент","Клумба","Пусто"},s.amenity,y,v->s.amenity=v);y+=26;
            }
            if(s.ribbon()){
                toggle("Плавные повороты",s.curves,y,()->s.curves=!s.curves);y+=26;
                if(s.curves){number("Радиус",s.radius,y,5,50,1,v->s.radius=v);y+=32;}
                text(s.curves?"ЛКМ добавляет точки маршрута.":"ЛКМ ставит начало по прямой.",x,y+3,PALE);
                text("ПКМ завершает участок.",x,y+16,PALE);
            }else{
                select("Наполнение",DETAIL,s.detail,y,v->s.detail=v);y+=25;
                if(plan!=null&&!plan.features.isEmpty()){
                    button(inventoryTitle(),x,y,span,21,1,this::contents);y+=26;
                }
                if(s.lots()&&y+24<h-FOOT){
                    String distance=s.gx()==0?"Авто":s.separate&&!s.oneAxis()?s.gx()+" × "+s.gz():s.gx()+" бл.";
                    button("Между объектами   "+distance+"   ›",x,y,span,19,0,()->tab=4);y+=23;
                }
                if(s.repeatGrid()){
                    int nextW=Yard.axis(s,id,s.width,false).next(),nextD=Yard.axis(s,id,s.depth,true).next();
                    text("Добавить ряд по размеру",x,y+3,MUTED);y+=17;
                    int half=span/2;
                    if(nextW<=s.maxWidth())button("Ширина   "+nextW,x,y,half-2,19,0,()->{s.width=nextW;rebuild();});
                    else center("Максимум",x+half/2,y+5,MUTED);
                    if(nextD<=s.maxDepth())button("Глубина   "+nextD,x+half,y,half,19,0,()->{s.depth=nextD;rebuild();});
                    else center("Максимум",x+half+half/2,y+5,MUTED);
                }else if(y+16<=h-FOOT)text(crop(item.hint(),span),x,y+3,PALE);
            }
            return;
        }
        if(tab==1){
            if(s.ribbon()&&s.width<5){text("Для декора нужна ширина от 5.",x,y,PALE);button("Расширить до 5 блоков",x,y+20,span,20,1,()->{s.width=5;rebuild();});return;}
            toggle(s.arena()?"Прожекторы":"Фонари",s.fixtures,y,()->s.fixtures=!s.fixtures);y+=24;
            if(s.arena()){
                select("Наполнение",DETAIL,s.detail,y,v->s.detail=v);y+=28;
                if(id==44)toggle("Кольцевая крыша",s.canopy,y,()->s.canopy=!s.canopy);
                else if(id!=27){
                    text("Размер арены влияет на число",x,y,PALE);
                    text("рядов, ярусов и лож.",x,y+14,PALE);
                    text("Для навесов выбери «Обычно»",x,y+34,MUTED);
                    text("или «Плотно».",x,y+48,MUTED);
                }
                button("Состав арены",x,y+80,span,21,1,this::contents);return;
            }
            select("Тип фонаря",LAMPS,s.lamp,y,v->{s.lamp=v;s.fixtures=true;});y+=23;
            number("Шаг фонарей",s.spacing,y,6,32,1,v->s.spacing=v);y+=30;
            if(id==15||id>=28&&id<=35&&id!=34){
                toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=25;
                if(id!=31&&id!=30){toggle("Озеленение",s.beds,y,()->s.beds=!s.beds);y+=25;}
            }
            if(id==21||id==22||id==39){
                toggle(id==22?"Машины у колонок":"Автобусы",s.cars,y,()->s.cars=!s.cars);y+=24;
            }
            if(id==20){
                toggle("Припаркованные машины",s.cars,y,()->s.cars=!s.cars);y+=24;
                toggle("Солнечные навесы",s.canopy,y,()->s.canopy=!s.canopy);y+=24;
            }
            if(id<13||id==20){
                toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=24;
                if(id!=20){
                    select("Порода",TREES,s.tree,y,v->{s.tree=v;s.trees=true;});y+=23;
                    number("Шаг посадки",s.planting,y,s.ribbon()?6:4,26,1,v->s.planting=v);y+=30;
                    if(!s.ribbon()){
                        select("Густота",new String[]{"Редко","Низкая","Средняя","Густо"},s.density,y,v->s.density=v);y+=23;
                    }
                    if(id!=12&&(!s.ribbon()||s.width>=9||id==2)){
                        toggle("Цветы и кусты",s.beds,y,()->s.beds=!s.beds);y+=24;
                    }
                }
            }
            if(id==20||id==21||id==39||id==23){
                if(id!=20){toggle("Деревья",s.trees,y,()->s.trees=!s.trees);y+=24;}
                if(id==20||id==23){toggle("Клумбы и кусты",s.beds,y,()->s.beds=!s.beds);y+=24;}
            }
            if(s.ribbon()?s.width>=9:id!=11&&id!=14&&id!=20&&id!=22&&id!=23&&id!=34&&id!=38&&id!=41&&id!=43)
                toggle("Скамейки",s.benches,y,()->s.benches=!s.benches);
            return;
        }
        text("МОЩЕНИЕ И ДЕКОР",x,y,MUTED);y+=16;
        String[] preset={"Светлый камень","Старый город","Зелёный проспект","Контрастная плитка","Деревянный настил","Без декора"};
        for(int i=0;i<preset.length;i++){
            int t=i;
            button(preset[i],x,y,span,21,0,()->{
                s.materials[12]=s.materials[14]="";
                s.paving=new int[]{0,2,1,6,5,0}[t];s.pattern=new int[]{1,3,2,4,1,1}[t];
                s.edge=t!=5;s.trees=s.benches=s.beds=t!=5&&t!=3;
                s.fixtures=t!=5;s.planting=t==2?7:13;s.density=t==2?3:2;
                s.tree=t==1?2:t==2?0:1;s.lamp=t==1?5:t==2?2:0;
                s.amenity=t==5?4:0;rebuild();
            });y+=25;
        }
        text("Наборы меняют покрытие и декор,",x,y+9,PALE);
        text("сохраняя размеры участка.",x,y+22,PALE);
    }
    private void streetPreset(int i){
        var s=settings;
        s.lanes=new int[]{2,4,6,6}[i];s.walk=new int[]{3,5,4,0}[i];
        s.marking=new int[]{0,3,1,3}[i];s.divider=new int[]{0,3,2,1}[i];
        s.grass=i==1?2:0;s.sidewalk=i==0?4:3;s.lamp=i==1?2:4;
        s.trees=i!=3;s.crosswalk=i!=3;s.fixtures=true;
        s.spacing=14;s.planting=i==1?7:14;s.materials[12]="";rebuild();
    }
    private static final String[] ICONS={"010101010","111101111","111111111","101101111","100100111","101101101","010111010","111010010","111101101","101111101","010111111","111101111","010111010","010111111","011111110","110111011"};
    private void shapeIcon(int x,int y,int i,int c){
        if(i==0){center("А",x,y-4,c);return;}
        if(i==5){for(int j=-1;j<=1;j++)rect(x+j*5-1,y-5,3,10,c);return;}
        if(i==12){rect(x-4,y-5,8,11,c);rect(x-6,y-3,12,7,c);return;}
        if(i==13){for(int j=0;j<3;j++)rect(x-2-j*2,y-5+j*4,4+j*4,3,c);return;}
        if(i==11){rect(x-8,y-5,16,10,c);rect(x-5,y-3,10,6,FIELD);return;}
        for(int p=0;p<9;p++)if(ICONS[i].charAt(p)=='1')rect(x+p%3*4-6,y+p/3*4-6,4,4,c);
        if(i==2){rect(x-4,y-4,8,8,FIELD);rect(x-2,y-2,4,4,c);}
    }
    private void select(String label,String[] choices,int value,int y,IntConsumer change){
        int x=right+10,l=w-10-x-83;
        text(label,x,y+5,PALE);x+=83;
        rect(x,y,l,18,hover(x,y,l,18)?HOVER:0xff080c13);
        text(crop(choices[value],l-23),x+5,y+5,TEXT);
        line(x+l-13,y+7,x+l-10,y+10,MUTED);line(x+l-10,y+10,x+l-7,y+7,MUTED);
        int start=x;
        action(x,y,l,18,()->drop=new Drop(start,y,l,choices,value,change));
    }
    private void dropdown(){
        Drop d=drop;
        int step=Math.min(19,(h-16)/d.choices.length);
        int height=d.choices.length*step+6,yy=Math.clamp(d.y+19,4,h-height-4);
        int x=d.x,l=d.width;
        rect(x-2,yy-2,l+4,height+4,BORDER);rect(x-1,yy-1,l+2,height+2,0xff0a0e17);
        for(int i=0;i<d.choices.length;i++){
            int y=yy+3+i*step,a=i;
            if(hover(x,y,l,step)||d.value==i)rect(x+2,y,l-4,step,d.value==i?0xff233154:HOVER);
            if(d.value==i)text("✓",x+5,y+5,MINT);
            text(crop(d.choices[i],l-21),x+16,y+5,TEXT);
            action(x,y,l,step,()->{d.change.accept(a);drop=null;rebuild();});
        }
    }
    private void number(String name,int value,int y,int lo,int hi,int step,IntConsumer set){
        int x=right+10,span=pane-20;
        text(name,x,y+5,PALE);
        int start=w-95;
        button("−",start,y,20,18,0,()->{set.accept(Math.max(lo,value-step));rebuild();});
        center(""+value,start+42,y+5,TEXT);
        button("+",start+64,y,20,18,0,()->{set.accept(Math.min(hi,value+step));rebuild();});
        rect(x,y+21,span,2,BORDER);
        int pos=(value-lo)*(span-3)/Math.max(1,hi-lo);
        rect(x,y+21,pos,2,0xff5463dd);rect(x+pos,y+20,3,4,MINT);
        action(x,y+18,span,8,()->{
            slider=new IntConsumer(){
                int last=value;
                public void accept(int cursor){
                    int v=lo+step*(int)Math.round((double)(cursor-x)*(hi-lo)/(step*(span-1)));
                    v=Math.clamp(v,lo,hi);
                    if(v!=last){last=v;set.accept(v);rebuild();}
                }
            };
            slider.accept(mx);
        });
    }
    private void toggle(String title,boolean value,int y,Runnable change){
        int x=right+10,span=pane-20;
        rect(x,y,span,21,hover(x,y,span,21)?HOVER:FIELD);
        text(title,x+6,y+6,TEXT);
        rect(x+span-29,y+5,23,11,value?MINT:0xff40556b);
        rect(x+span-(value?15:27),y+7,7,7,value?INK:TEXT);
        action(x,y,span,21,()->{change.run();rebuild();});
    }
    static final class PaletteChoice {
        int tab,color=-1,family=-1;
        String query="";
        int[] rows=new int[5];
    }
    static PaletteChoice choice=new PaletteChoice();
    static void restoreChoice(PaletteChoice value){
        if(value==null)return;
        value.tab=Math.clamp(value.tab,0,4);value.color=Math.clamp(value.color,-1,15);value.family=Math.clamp(value.family,-1,7);
        if(value.rows==null||value.rows.length!=5)value.rows=new int[5];
        if(value.query==null||value.query.length()>40)value.query="";
        choice=value;
    }
    private void rememberPalette(){
        if(part<0)return;
        choice.tab=filterTab;choice.query=filter;choice.rows[filterTab]=matRow;
        if(filterTab==1)choice.color=group;
        if(filterTab==2)choice.family=group;
    }
    private void paletteTab(int t){
        filterTab=t;group=t==1?choice.color:t==2?choice.family:-1;
        int pos=choice.rows[t];search();matRow=pos;rememberPalette();
    }
    private void selectPart(int i){
        if(i<0||i>=PARTS.length)return;
        part=i;filter=choice.query;paletteTab(choice.tab);
    }
    private static String key(Block b){return BuiltInRegistries.BLOCK.getKey(b).getPath();}
    private static final String[] DYES={"white","light_gray","gray","black","brown","red","orange","yellow","lime","green","cyan","light_blue","blue","purple","magenta","pink"};
    private static int dye(Block b){
        String id=key(b);
        for(int i=0;i<DYES.length;i++)if(id.startsWith(DYES[i]+"_"))return i;
        return DYES.length;
    }
    private static final int[] SWATCHES={0xf2f5f5,0xa0a5a4,0x555963,0x1c1c25,0x845d43,0xc73a32,0xfa8738,0xf5c54b,0x88ce35,0x4c842e,0x21989c,0x77c8fc,0x3f57bb,0x8744c4,0xc346bf,0xf395b2};
    private static final String[] FAMILIES={"Камень","Бетон","Кирпич","Дерево","Стекло","Керамика","Металл","Шерсть"};
    private static int family(Block b){
        String id=key(b);
        if(id.contains("concrete"))return 1;
        if(id.contains("bricks")||id.endsWith("_tiles"))return 2;
        if(id.endsWith("_planks")||id.endsWith("_log")||id.contains("wood")||id.endsWith("hyphae")||id.contains("bamboo"))return 3;
        if(id.contains("glass"))return 4;
        if(id.contains("terracotta"))return 5;
        if(id.contains("copper")||id.contains("iron")||id.contains("gold")||id.contains("netherite"))return 6;
        if(id.endsWith("_wool"))return 7;
        return 0;
    }
    private void search(){
        String q=filter.toLowerCase(Locale.ROOT);
        var matches=catalog.stream().filter(b->b.getName().getString().toLowerCase(Locale.ROOT).contains(q)||key(b).contains(q));
        blocks=switch(filterTab){
            case 1->matches.filter(b->group<0||dye(b)==group).sorted(java.util.Comparator.comparingInt(EditorScreen::dye)).toList();
            case 2->matches.filter(b->group<0||family(b)==group).sorted(java.util.Comparator.comparing(EditorScreen::family)).toList();
            case 3->matches.filter(b->recent.contains(key(b))).sorted(java.util.Comparator.comparingInt(b->recent.indexOf(key(b)))).toList();
            case 4->matches.filter(b->favorites.contains(key(b))).toList();
            default->matches.toList();
        };
        matRow=0;rememberPalette();
    }
    private void materials(){
        matCols=Math.min(20,(w-128)/24);
        matRows=Math.min(12,(h-158)/24);
        boolean option=filterTab==1||filterTab==2;
        int span=matCols*24+28,height=matRows*24+119;
        if(option)matRows--;int top=option?105:81;
        modalX=(w-span)/2;modalY=(h-height)/2;
        int x=modalX,y=modalY;
        rect(0,0,w,h,0xc0060d14);
        rect(x-1,y-1,span+2,height+2,0xff5463dd);rect(x,y,span,height,PANEL);
        text(PARTS[part].toUpperCase(Locale.ROOT)+"   /   "+blocks.size(),x+13,y+13,MINT);
        button("×",x+span-28,y+7,19,18,0,()->part=-1);
        rect(x+12,y+31,span-24,20,BASE);
        text(filter.isEmpty()?"Начни вводить название или ID блока…":filter+"_",x+18,y+37,filter.isEmpty()?MUTED:TEXT);
        if(!filter.isEmpty())button("×",x+span-32,y+32,19,18,0,()->{filter="";search();});
        button("Сбросить фильтры",x+span-164,y+6,127,19,0,()->{choice=new PaletteChoice();filter="";paletteTab(0);});
        int unit=(span-24)/PAINT_FILTER.length;
        for(int i=0;i<PAINT_FILTER.length;i++){
            int t=i;
            button(PAINT_FILTER[i],x+12+i*unit,y+55,unit-2,19,filterTab==i?1:0,()->{rememberPalette();paletteTab(t);});
        }
        if(option){
            button("Все",x+12,y+79,30,18,group<0?1:0,()->{group=-1;search();});
            boolean color=filterTab==1;
            int n=color?DYES.length:FAMILIES.length,cell=(span-56)/n;
            for(int i=0;i<n;i++){
                int a=i,xx=x+44+i*cell,yy=y+79;
                if(color){
                    rect(xx,yy,cell-2,18,hover(xx,yy,cell-2,18)||group==a?MINT:FIELD);
                    rect(xx+2,yy+2,cell-6,14,0xff000000|SWATCHES[a]);
                    action(xx,yy,cell-2,18,()->{group=a;search();});
                }else button(FAMILIES[i],xx,yy,cell-2,18,group==i?1:0,()->{group=a;search();});
            }
        }
        String label="ЛКМ выбрать   /   ПКМ в избранное   /   Колесо прокрутить";
        int maxRow=Math.max(0,(blocks.size()+matCols-1)/matCols-matRows);
        matRow=Math.clamp(matRow,0,maxRow);rememberPalette();
        int start=matRow*matCols;
        for(int i=0;i<matCols*matRows && i+start<blocks.size();i++){
            Block b=blocks.get(start+i);
            int xx=x+12+(i%matCols)*24,yy=y+top+(i/matCols)*24;
            String name=BuiltInRegistries.BLOCK.getKey(b).getPath();
            boolean over=hover(xx,yy,22,22);
            if(over)label=b.getName().getString()+"  /  "+name;
            rect(xx,yy,22,22,over?HOVER:name.equals(palette[part])?ON:BASE);
            g.item(b.asItem().getDefaultInstance(),xx+3,yy+3);
            if(favorites.contains(name))rect(xx+17,yy+1,4,4,0xffffd063);
            actions.add(new Hit(xx,yy,22,22,()->{
                recent.remove(name);recent.add(0,name);if(recent.size()>40)recent.remove(40);
                settings.materials[part]=name;part=-1;rebuild();
            },()->{
                if(!favorites.add(name))favorites.remove(name);
                if(filterTab==4)search();
            }));
        }
        if(blocks.isEmpty())center(filterTab==4&&filter.isEmpty()?"Нажми ПКМ по блоку, чтобы добавить его сюда":"Ничего не найдено",w/2,h/2,MUTED);
        if(maxRow>0){
            int bh=matRows*24-2,thumb=bh*matRows/(maxRow+matRows);
            rect(x+span-10,y+top,2,bh,BORDER);
            rect(x+span-10,y+top+(bh-thumb)*matRow/maxRow,2,thumb,MINT);
        }
        text(crop(label,span-123),x+12,y+height-21,PALE);
        button("Как в стиле",x+span-99,y+height-27,86,19,0,()->{settings.materials[part]="";part=-1;rebuild();});
    }
    private Layout layout;
    private final class Layout {
        private record Cell(int x,int z){}
        private record Top(int y,String id){}
        private final int[] original=settings.edits.clone();
        private final java.util.ArrayDeque<int[]> redo=new java.util.ArrayDeque<>();
        private int[] heights;
        private int stride;
        private boolean flat,libraryOpen,insert;
        private double angle=27,tilt=48,magnify=1,slideX,slideY;
        private int addMode=4,page,addIndex=-1,turn,targetX,targetZ,addW,addD,addH;
        private Settings partSettings;
        private Plan addition;
        private double units,sinY,cosY,sinP,cosP,midY,midX;
        private int baseX,baseZ;
        int x,z,dx,dz,bx,bz,bw,bd,anchorX,anchorZ,dragMode,panX,panZ,hi;
        int x0,z0,x1,z1;
        double step,ox,oz;
        boolean selected,copy;
        int layer=settings.mode==1||settings.ribbon()?2:0;
        String note="";
        Layout(){refresh();fit();}
        void refresh(){
            x0=plan.minX();z0=plan.minZ();x1=plan.maxX();z1=plan.maxZ();stride=x1-x0+1;
            heights=new int[stride*(z1-z0+1)];
            plan.forEach((xx,y,zz,b)->{
                if(y<=0||b.equals("cave_air"))return;
                int idx=(zz-z0)*stride+xx-x0;
                if(y>heights[idx])heights[idx]=y;
            });
            selectionHeight();
        }
        int heightAt(int u,int v){return u<x0||u>x1||v<z0||v>z1?0:heights[(v-z0)*stride+u-x0];}
        void fit(){magnify=1;slideX=slideY=0;angle=27;tilt=48;}
        int baseY(){return layer==0?1:0;}
        boolean hasParts;
        void selectionHeight(){
            hi=baseY();hasParts=false;
            if(selected&&layer!=2){
                for(int u=Math.max(x,x0);u<=Math.min(x+dx-1,x1);u++)for(int v=Math.max(z,z0);v<=Math.min(z+dz-1,z1);v++){
                    int hh=heightAt(u,v);if(hh>0){hasParts=true;hi=Math.max(hi,hh);}
                }
            }
        }
        Plan initial=original.length==0?plan:null;
        boolean update(int[] ops){
            try{
                if(initial==null){
                    var fresh=settings.copy();fresh.edits=new int[0];fresh.speed=3;initial=Projects.generate(fresh);
                }
                var cfg=settings.copy();
                boolean append=ops.length==settings.edits.length+Parts.N&&Arrays.equals(ops,0,settings.edits.length,settings.edits,0,settings.edits.length);
                cfg.edits=append?Arrays.copyOfRange(ops,settings.edits.length,ops.length):ops;
                var result=(append?plan:initial).fork();Parts.apply(result,cfg);
                if(result.size()==0||result.size()>260000){note="Измени размер участка";return false;}
                plan=result;settings.edits=ops;
                refresh();return true;
            }catch(IllegalArgumentException ex){note=ex.getMessage();return false;}
        }
        void undoStep(){
            if(settings.edits.length==0)return;
            int[] a=settings.edits;
            if(update(Arrays.copyOf(a,a.length-Parts.N))){
                redo.push(a);selected=false;note="Правка отменена";
            }
        }
        void redoStep(){
            if(!redo.isEmpty()&&update(redo.peek())){redo.pop();selected=false;note="Правка возвращена";}
        }
        void finish(boolean keep){
            if(originalSettings!=null){
                if(keep&&settings.edits.length>0)GorodClient.replace(base);
                minecraft.gui.setScreen(null);return;
            }
            if(!keep)settings.edits=original;
            layout=null;drag=false;slider=vertical=null;handle=-1;rebuild();
        }
        void transform(int X,int Z,int W,int D,int H,int op,int r){
            if(!selected)return;
            if(W<=0||D<=0||H<=0){note="Минимальный размер — 1 блок";return;}
            if(op!=Parts.TILE&&layer==0&&!hasParts){
                note="Выбери слой «Покрытие» для тротуара";return;
            }
            try{
                if(update(Parts.add(settings.edits,x,z,dx,dz,baseY(),hi-baseY()+1,X,Z,W,D,H,op,r))){
                    redo.clear();
                    x=X;z=Z;dx=r%2==0?W:D;dz=r%2==0?D:W;
                    if(op==Parts.REMOVE)selected=false;
                    selectionHeight();note=switch(op){case 1->"Копия размещена";case 2->"Удалено";case 3->"Плитка уложена";default->"";};
                    copy=false;
                }
            }catch(IllegalArgumentException ex){note=ex.getMessage();}
        }
        void move(int X,int Z){if(X!=x||Z!=z)transform(X,Z,dx,dz,hi-baseY()+1,copy?1:0,0);}
        void scalePart(int a,int b,int c){transform(x,z,dx+a,dz+b,hi-baseY()+1+c,0,0);}
        int decoSize=2,decoColor;
        int salt(){return 1+settings.edits.length/Parts.N;}
        int itemCount(){return addMode>=5?Props.count(addMode):Catalog.items(addMode).length;}
        String itemLabel(int k){return addMode>=5?Props.label(addMode,k):Catalog.items(addMode)[k].name();}
        int perPage(){return Math.clamp((h-167)/33,6,14);}
        void page(int d){
            if(!insert)page=Math.clamp(page+d,0,(itemCount()-1)/perPage());
        }
        void choose(int k){
            if(addMode<5){choiceId=k;chooser=5;return;}
            choosePart(k,0);
        }
        void choosePart(int k,int variant){
            addIndex=k;turn=0;note="";insert=true;decoColor=0;decoSize=addMode==8?Forest.model(k).h():2;
            if(addMode<5){
                partSettings=Catalog.fresh(addMode,settings.seed+salt());
                Designs.select(partSettings,k,variant);partSettings.speed=3;
            }
            partSize();
        }
        void partSize(){
            try{
                if(addMode>=5)addition=Props.create(addMode,addIndex,decoSize,decoColor);
                else {partSettings.clamp();addition=Projects.generate(partSettings);}
                int u=addition.maxX()-addition.minX()+1,v=addition.maxZ()-addition.minZ()+1;
                addW=(turn&1)==0?u:v;addD=(turn&1)==0?v:u;addH=addition.maxY();note="";
            }catch(IllegalArgumentException ex){insert=false;note=ex.getMessage();}
        }
        void placePart(boolean repeat){
            try{
                Cell aim=floor(mx,my);
                targetX=aim.x-addW/2;targetZ=aim.z-addD/2;
                int a=addMode>=5?decoSize:addMode==1?partSettings.lanes:partSettings.width;
                int b=addMode>=5?decoColor:addMode==1?partSettings.length:partSettings.depth;
                if(update(Parts.add(settings.edits,targetX,targetZ,a,b,addMode,addIndex,addMode>=5?1:partSettings.floors,salt(),addMode>=5?0:1+partSettings.design,0,0,Parts.ADD,turn))){
                    redo.clear();copy=false;selected=true;layer=addMode>=5?0:1;
                    libraryOpen=insert=repeat&&settings.edits.length<Parts.MAX;
                    if(insert&&partSettings!=null&&addMode<5){partSettings.seed=settings.seed+salt();partSize();}
                    x=targetX;z=targetZ;dx=addW;dz=addD;selectionHeight();
                    note=insert?"ЛКМ  закончить серию    Shift + ЛКМ  продолжить    R  повернуть":"Добавлено  ·  "+itemLabel(addIndex)+"    Ctrl+Z   отменить";
                }
            }catch(IllegalArgumentException ex){note=ex.getMessage();}
        }
        void dimension(int sx,int y,String title,int value,java.util.function.IntConsumer change){
            text(title,sx,y+6,PALE);
            button("−",w-97,y,22,19,0,()->{change.accept(-1);partSize();});
            center(""+value,w-54,y+6,MINT);
            button("+",w-34,y,22,19,0,()->{change.accept(1);partSize();});
        }
        void library(int sx,int span){
            text("ДОБАВИТЬ НА УЧАСТОК",sx,14,MINT);
            button("×",w-35,7,23,20,0,()->{libraryOpen=insert=false;note="";});
            text(crop(!note.isEmpty()?note:insert?"ЛКМ  поставить    R  повернуть    ПКМ  вращать вид":"Выбери объект в каталоге справа",right-15),10,h-18,note.isEmpty()?PALE:0xffffcf7d);
            if(!insert){
                int[] modes={4,3,0,1,5,6,7,8};
                String[] labels={"Среда","Здания","Жильё","Дороги","Деревья","Зелень","Декор","Exsilit"};
                for(int i=0;i<modes.length;i++){
                    int k=modes[i],n=4,u=i>=4?i-4:i;
                    button(labels[i],sx+u*span/n,i>=4?56:33,span/n-2,20,addMode==k?1:0,()->{if(k==8){showTrees();return;}addMode=k;page=0;note="";});
                }
                page(0);int rows=perPage(),start=page*rows;
                for(int i=0;i<rows&&i+start<itemCount();i++){
                    int k=i+start,py=87+i*33;
                    if(addMode<5)StyleIcons.draw(g,Catalog.icon(addMode,k),sx,py+1,28);
                    else if(addMode==8)StyleIcons.draw(g,Forest.ICON+k,sx,py+1,28);
                    else if(addMode<=6)StyleIcons.draw(g,122+(addMode==5?0:Props.count(5))+k,sx,py+1,28);
                    else{
                        rect(sx,py,27,29,FIELD);
                        center(""+(k+1),sx+13,py+11,MINT);
                    }
                    button(itemLabel(k),sx+30,py,span-30,29,0,()->choose(k));
                }
                button("<",sx,h-72,35,20,0,()->page(-1));
                button(">",sx+span-35,h-72,35,20,0,()->page(1));
                center((page+1)+" / "+(1+(itemCount()-1)/rows),sx+span/2,h-66,PALE);
                button("К выделению",sx,h-39,span,24,1,()->libraryOpen=false);
                return;
            }
            text(crop(itemLabel(addIndex),span),sx,40,TEXT);
            int py=Math.min(245,h-266);
            inset.draw(g,addition,sx,56,span,py-56,30+turn*90,37,1,null,-1,Integer.MAX_VALUE);
            center(addW+" × "+addD+" × "+(addMode==8?addH:addH+1)+" бл.",sx+span/2,py+8,MINT);
            button("Повернуть  ·  "+(90*turn)+"°    R",sx,py+24,span,21,1,()->{turn=(turn+1)&3;partSize();});
            if(addMode==8){
                var tree=Forest.model(addIndex);
                dimension(sx,py+55,"Высота",decoSize,v->decoSize=Math.clamp(decoSize+v,3,tree.maxHeight()));
                dimension(sx,py+79,"Размах",tree.breadth(decoSize,decoColor),v->decoColor=Math.clamp(tree.breadth(decoSize,decoColor)+v,3,tree.maxSpan()));
                button("Исходный размер",sx,py+106,span,19,0,()->{decoSize=tree.h();decoColor=0;partSize();});
            }else if(addMode>=5){
                if(addMode!=7||switch(addIndex){case 0,2,7,13,18->true;default->false;})
                    dimension(sx,py+55,"Размер",decoSize,v->decoSize=Math.clamp(decoSize+v,1,3));
                if(addMode==7&&switch(addIndex){case 3,4,5,6,8,16,19->true;default->false;}){
                    text("Цвет",sx,py+55,PALE);
                    int[] colors={0xff158f92,0xffc83731,0xffffcc39,0xff4367be,0xff92bd4a,0xfff6903c,0xffffa7be,0xff8a59bc};
                    for(int i=0;i<8;i++){int k=i;int a=sx+i*span/8;
                        rect(a,py+72,span/8-2,21,i==decoColor?TEXT:FIELD);
                        rect(a+2,py+74,span/8-6,17,colors[i]);
                        action(a,py+72,span/8-2,21,()->{decoColor=k;partSize();});
                    }
                }
            }else if(addMode==1){
                dimension(sx,py+55,"Полосы",partSettings.lanes,v->partSettings.lanes+=v);
                dimension(sx,py+79,"Длина",partSettings.length,v->partSettings.length+=v*2);
            }else{
                dimension(sx,py+55,"Ширина",partSettings.width,v->partSettings.width+=v*2);
                dimension(sx,py+79,"Глубина",partSettings.depth,v->partSettings.depth+=v*2);
                if(addMode!=4)dimension(sx,py+103,"Этажи",partSettings.floors,v->partSettings.floors+=v);
            }
            text("ЛКМ по плану для установки.",sx,py+143,TEXT);
            text("Shift + ЛКМ для серии объектов.",sx,py+177,MINT);
            text(addMode>=5?"Выбери свободное место.":"Заменит объекты внутри рамки.",sx,py+160,0xffffcf7d);
            button("Выбрать другой объект",sx,h-45,span,26,1,()->{insert=false;note="";});
        }
        // Render once into a transparent texture. While moving the mouse, only
        // translate the texture and outline, even over a large district.
        void ghostPart(){
            double sx=addW*Math.abs(cosY)+addD*Math.abs(sinY);
            int minY=addition.minY();double height=addH-minY+1;
            double sy=height*cosP+(addW*Math.abs(sinY)+addD*Math.abs(cosY))*sinP;
            Cell c=project(targetX+addW*.5,targetZ+addD*.5,minY+height*.5);
            int side=Math.clamp((int)Math.ceil(Math.max(sx,sy)*units*1.25),24,1550);
            double f=units/Math.min(side*.86/sx,side*.805/sy);
            overlayPart.draw(g,addition,c.x-side/2,c.z-(int)(side*.49),side,side,(flat?0:angle)+turn*90,flat?89.9:tilt,f,null,-3,Integer.MAX_VALUE);
        }
        void projection(){
            double yaw=flat?0:angle,pitch=flat?89.9:tilt;
            sinY=Math.sin(Math.toRadians(yaw));cosY=Math.cos(Math.toRadians(yaw));
            sinP=Math.sin(Math.toRadians(pitch));cosP=Math.cos(Math.toRadians(pitch));
            int sx=x1-x0+1,sz=z1-z0+1,sy=plan.maxY()-plan.minY()+1;
            double span=sx*Math.abs(cosY)+sz*Math.abs(sinY),rise=sy*cosP+(sx*Math.abs(sinY)+sz*Math.abs(cosY))*sinP;
            units=Math.min(right*.86/span,(h-62)*.805/rise)*magnify;
            midX=right*.5+slideX;midY=32+(h-62)*.49+sy*cosP*units*.5+slideY;
            g.enableScissor(0,32,right,h-30);
            preview.draw(g,plan,(int)slideX,32+(int)slideY,right,h-62,yaw,pitch,magnify,null,-2,layer==2?0:Integer.MAX_VALUE);
        }
        Cell project(double u,double v,double lift){
            double a=(x0+x1+1)*.5-u,b=v-(z0+z1+1)*.5;
            return new Cell((int)Math.round(midX+units*(cosY*a+sinY*b)),
                (int)Math.round(midY+units*(sinP*(sinY*a-cosY*b)-cosP*lift)));
        }
        Cell floor(int px,int py){
            double a=(px-midX)/units,b=((py-midY)/units+cosP)/sinP;
            return new Cell((int)Math.floor((x0+x1+1)*.5-(cosY*a+sinY*b)),(int)Math.floor((z0+z1+1)*.5+sinY*a-cosY*b));
        }
        Cell pick(int px,int py){
            int id=preview.column(px,py,plan);
            return id<0?floor(px,py):new Cell((id>>10)-512,(id&1023)-512);
        }
        void zoom(int px,int py,double factor){
            double old=magnify;magnify=Math.clamp(magnify*factor,.38,6);
            slideX+=(px-right*.5-slideX)*(1-magnify/old);
            slideY+=(py-h*.5-slideY)*(1-magnify/old);
        }
        void join(Cell a,Cell b,int color){
            int du=b.x-a.x,dv=b.z-a.z,n=Math.max(Math.abs(du),Math.abs(dv));
            if(n==0||Math.min(a.x,b.x)>=right||Math.max(a.x,b.x)<0||Math.min(a.z,b.z)>=h-30||Math.max(a.z,b.z)<32)return;
            if(du==0||dv==0){rect(Math.min(a.x,b.x),Math.min(a.z,b.z),1+Math.abs(du),1+Math.abs(dv),color);return;}
            int start=0;
            boolean horizontal=Math.abs(du)>Math.abs(dv);
            int k=horizontal?dv:du;
            for(int i=1;i<=n+1;i++)if(i>n||k*i/n!=k*start/n){
                int f=horizontal&&du<0||!horizontal&&dv<0?i-1:start;
                int u=a.x+du*f/n,v=a.z+dv*f/n;
                if(u+i-start>=0&&u<right&&v+i-start>=32&&v<h-30)rect(u,v,horizontal?i-start:1,horizontal?1:i-start,color);
                start=i;
            }
        }
        void outline(int a,int b,int u,int v,int high,int color){
            Cell[] base={project(a,b,1.05),project(a+u,b,1.05),project(a+u,b+v,1.05),project(a,b+v,1.05)};
            Cell[] cap={project(a,b,high+1.1),project(a+u,b,high+1.1),project(a+u,b+v,high+1.1),project(a,b+v,high+1.1)};
            for(int i=0;i<4;i++){
                join(base[i],base[(i+1)%4],color);
                if(!flat&&high>0){join(cap[i],cap[(i+1)%4],color);join(base[i],cap[i],color);}
            }
            if(u>1||v>1)rect(base[2].x-3,base[2].z-3,7,7,color);
        }
        void rowControl(String title,int v,int y,int index){
            int a=right+13;
            text(title,a,y+6,PALE);
            button("−",w-93,y,21,19,0,()->adjust(index,-1));
            center(""+v,w-52,y+6,TEXT);
            button("+",w-33,y,21,19,0,()->adjust(index,1));
        }
        void adjust(int i,int delta){
            if(i<2)move(x+(i==0?delta:0),z+(i==1?delta:0));
            else scalePart(i==2?delta:0,i==3?delta:0,i==4?delta:0);
        }
        void draw(){
            int sx=right+12,span=pane-24;
            rect(0,0,right,h,0xff121823);
            projection();
            boolean over=mx<right&&mx>=0&&my>=32&&my<h-30;
            Cell loc=over?pick(mx,my):new Cell(0,0);
            if(insert&&over){
                Cell aim=floor(mx,my);
                targetX=aim.x-addW/2;targetZ=aim.z-addD/2;
                ghostPart();
                outline(targetX,targetZ,addW,addD,addH,0xffffbf63);
            }else if(selected){
                if(dragMode==2||dragMode==3)outline(x,z,dx,dz,hi,0x93899fff);
                outline(dragMode==2?bx:x,dragMode==2?bz:z,dragMode==3?bw:dx,dragMode==3?bd:dz,hi,0xff3df2c6);
            }
            if(over&&dragMode==0&&!insert)outline(loc.x,loc.z,1,1,layer==2?0:heightAt(loc.x,loc.z),0xfffdd47b);
            g.disableScissor();
            rect(0,0,w,32,BASE);rect(0,h-30,w,30,BASE);
            button("3D",7,6,32,20,!flat?1:0,()->{flat=false;slideX=slideY=0;});
            button("План",42,6,43,20,flat?1:0,()->{flat=true;slideX=slideY=0;});
            button("+ Добавить",90,6,86,20,libraryOpen?2:1,()->{libraryOpen=!libraryOpen;insert=false;addIndex=-1;note="";});
            if(right>585)text("ПРАВКА",186,13,MINT);
            button("Отменить",right-286,6,62,20,0,this::undoStep);
            button("Вернуть",right-220,6,60,20,0,this::redoStep);
            button("−",right-154,6,24,20,0,()->zoom(right/2,h/2,.8));
            button("Вписать",right-126,6,83,20,0,this::fit);
            button("+",right-39,6,24,20,0,()->zoom(right/2,h/2,1.25));
            rect(right,0,pane,h,PANEL);rect(right,0,1,h,BORDER);
            if(libraryOpen){library(sx,span);return;}
            text("СЛОЙ",sx,14,MINT);text("Правок  "+settings.edits.length/Parts.N+" / 64",w-111,14,MUTED);
            int third=span/3;
            for(int i=0;i<3;i++){int j=i;
                button(new String[]{"Объекты","Всё","Покрытие"}[i],sx+third*i,31,third-2,20,layer==i?1:0,()->{layer=j;note="";refresh();});
            }
            if(selected){
                text(copy?"КОПИЯ  /  Перетащи на план":"ВЫДЕЛЕНО  ·  "+dx+" × "+dz+" бл.",sx,65,copy?0xff3df2c6:MINT);
                rowControl("Координата X",x,82,0);rowControl("Координата Z",z,105,1);
                rowControl("Ширина",dx,131,2);rowControl("Глубина",dz,154,3);
                if(layer!=2)rowControl("Высота",hi-baseY()+1,177,4);
                int hw=span/2;
                button("Повернуть",sx,204,hw-2,20,0,()->transform(x,z,dx,dz,hi-baseY()+1,0,1));
                button("Копировать",sx+hw,204,hw,20,copy?1:0,()->copy=!copy);
                button("Замостить",sx,228,hw-2,20,0,()->transform(x,z,dx,dz,1,Parts.TILE,0));
                button("Удалить",sx+hw,228,hw,20,0,()->transform(x,z,dx,dz,1,Parts.REMOVE,0));
                button("Снять выделение",sx,252,span,19,0,()->{selected=copy=false;note="";});
                text("Тяни за угол, чтобы растянуть.",sx,287,PALE);
                text("Стрелки сдвигают на блок.",sx,301,PALE);
                text("Shift + стрелки сдвигают на 5.",sx,315,PALE);
            }else{
                text("КАК РЕДАКТИРОВАТЬ",sx,76,MINT);
                String[] lines={"ЛКМ по объекту выделяет его.","Можно обвести участок рамкой.","Перетащи выделение мышью.","Квадрат на рамке меняет","длину и ширину.","","«Объекты» оставляют плитку","на месте. «Всё» захватывает","и основание, и постройку.","","«Покрытие» меняет только пол.","Для новой дорожки выдели","прямоугольник и нажми","«Замостить»."};
                for(int i=0;i<lines.length;i++)text(lines[i],sx,98+i*14,PALE);
            }
            text("Ctrl+Z   Отменить     Ctrl+Y   Вернуть",sx,h-87,MUTED);
            button("Сбросить правки",sx,h-68,span,20,0,()->{if(update(new int[0])){selected=copy=false;redo.clear();fit();note="";}});
            button("Отмена",sx,h-40,span/2-3,26,0,()->finish(false));
            button(originalSettings!=null?"Обновить":"Готово",sx+span/2,h-40,span-span/2,26,2,()->finish(true));
            text(note.isEmpty()?"ЛКМ  выделить и сдвинуть    ПКМ  вращать    СКМ  двигать":note,10,h-18,note.isEmpty()?PALE:0xffffcf7d);
            if(mx<right)text("X "+loc.x+"   Z "+loc.z,right-102,h-18,MINT);
        }
        boolean down(int button,int mods){
            if(mx>=right||my<=32||my>=h-30)return true;
            if(button!=0){dragMode=button==1&&!flat?5:4;panX=mx;panZ=my;return true;}
            if(insert){placePart((mods&InputConstants.MOD_SHIFT)!=0);return true;}
            if(libraryOpen)return true;
            Cell a=pick(mx,my),g=floor(mx,my);
            anchorX=a.x;anchorZ=a.z;baseX=g.x;baseZ=g.z;note="";
            Cell handle=project(x+dx,z+dz,1.05);
            if(selected&&Math.abs(mx-handle.x)<=6&&Math.abs(my-handle.z)<=6){
                dragMode=3;bw=dx;bd=dz;
            }else if(selected&&anchorX>=x&&anchorZ>=z&&anchorX<x+dx&&anchorZ<z+dz){
                dragMode=2;bx=x;bz=z;
            }else{
                selected=true;dragMode=1;x=anchorX;z=anchorZ;dx=dz=1;copy=false;
            }
            return true;
        }
        void drag(int px,int py){
            Cell diff=floor(px,py);
            int u=anchorX+diff.x-baseX,v=anchorZ+diff.z-baseZ;
            if(dragMode==5){angle+=(px-panX)*.53;tilt=Math.clamp(tilt+(py-panZ)*.38,12,88);panX=px;panZ=py;}
            if(dragMode==4){slideX+=px-panX;slideY+=py-panZ;panX=px;panZ=py;}
            if(dragMode==1){x=Math.min(anchorX,u);z=Math.min(anchorZ,v);dx=Math.abs(u-anchorX)+1;dz=Math.abs(v-anchorZ)+1;selectionHeight();}
            if(dragMode==2){bx=x+u-anchorX;bz=z+v-anchorZ;}
            if(dragMode==3){bw=Math.max(1,dx+u-anchorX);bd=Math.max(1,dz+v-anchorZ);}
        }
        void up(){
            if(dragMode==1){
                if(dx==1&&dz==1&&layer!=2)pickObject();
                selectionHeight();
            }
            if(dragMode==2)move(bx,bz);
            if(dragMode==3&&(bw!=dx||bd!=dz))scalePart(bw-dx,bd-dz,0);
            dragMode=0;
        }
        void pickObject(){
            var open=new java.util.ArrayDeque<Cell>();var seen=new java.util.HashSet<Cell>();
            open.add(new Cell(x,z));int r=x,b=z;
            while(!open.isEmpty()){
                var c=open.poll();
                if(heightAt(c.x,c.z)==0||!seen.add(c))continue;
                x=Math.min(x,c.x);z=Math.min(z,c.z);r=Math.max(r,c.x);b=Math.max(b,c.z);
                for(int a:new int[]{-1,1}){open.add(new Cell(c.x+a,c.z));open.add(new Cell(c.x,c.z+a));}
            }
            dx=r-x+1;dz=b-z+1;
        }
        void key(int k,int mods){
            if(k==InputConstants.KEY_ESCAPE){if(libraryOpen){libraryOpen=insert=false;return;}finish(false);return;}
            if(libraryOpen){if(k==InputConstants.KEY_R&&insert){turn=(turn+1)&3;partSize();}return;}
            if(k==InputConstants.KEY_RETURN){finish(true);return;}
            boolean shift=(mods&InputConstants.MOD_SHIFT)!=0;
            if((mods&InputConstants.MOD_CONTROL)!=0){
                if(k==InputConstants.KEY_Y||shift&&k==InputConstants.KEY_Z)redoStep();
                else if(k==InputConstants.KEY_Z)undoStep();
                return;
            }
            if(!selected)return;
            int n=shift?5:1;
            int view=flat?0:(int)Math.round(angle/90.0);
            int a=Plan.rx(n,0,-view),b=Plan.rz(n,0,-view);
            switch(k){
                case InputConstants.KEY_LEFT->move(x+a,z+b);case InputConstants.KEY_RIGHT->move(x-a,z-b);
                case InputConstants.KEY_UP->move(x-b,z+a);case InputConstants.KEY_DOWN->move(x+b,z-a);
                case InputConstants.KEY_DELETE->transform(x,z,dx,dz,1,Parts.REMOVE,0);
                case InputConstants.KEY_R->transform(x,z,dx,dz,hi-baseY()+1,0,1);
            }
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent click,boolean twice){
        if(binding){
            if(click.button()>1)menuKey(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(click.button()));
            else binding=false;
            return true;
        }
        double x=click.x()/scale,y=click.y()/scale;
        mx=(int)x;my=(int)y;
        for(Hit hit:actions)if(hit.has(x,y)){
            if(click.button()==0)hit.click.run();
            else if(click.button()==1&&hit.other!=null)hit.other.run();
            return true;
        }
        if(history!=null||gallery||chooser>=0)return true;
        if(layout!=null)return layout.down(click.button(),click.modifiers());
        if(drop!=null){drop=null;return true;}
        if(part>=0||help||editSeed){
            if(x<modalX||x>w-modalX||y<modalY||y>h-modalY){part=-1;help=false;editSeed=false;}
            return true;
        }
        if(click.button()==0&&x>left&&x<right&&y>=TOP&&y<h-FOOT){drag=true;dragged=false;hx=mx;hy=my;}
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent click){
        if(layout!=null){layout.up();return true;}
        if(drag&&!dragged&&!previewing&&paint&&click.button()==0)
            selectPart(preview.pick((int)(click.x()/scale),(int)(click.y()/scale),plan));
        drag=false;slider=null;vertical=null;handle=-1;return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent click,double dx,double dy){
        if(layout!=null){layout.drag((int)(click.x()/scale),(int)(click.y()/scale));return true;}
        if(slider!=null)slider.accept((int)(click.x()/scale));
        else if(vertical!=null)vertical.accept((int)(click.y()/scale));
        else if(handle>=0){
            int d=(int)Math.round(((click.x()/scale-hx)*axisX+(click.y()/scale-hy)*axisY)/5);
            Settings s=settings;
            int value=hv+d*(handle==0||s.mode==1?1:2);
            if(handle==0){if(value==s.floors)return true;s.floors=value;}
            else if(handle==1){
                if(s.mode==1){int diff=value-Transport.gauge(s);if(diff==0)return true;Transport.resize(s,s.river()?Integer.signum(diff):diff);}
                else {if(value==s.width)return true;s.width=value;}
            }else if(s.mode==1){if(value==s.length)return true;s.length=value;}
            else {if(value==s.depth)return true;s.depth=value;}
            rebuild();
        }else if(drag){
            if(Math.hypot(click.x()/scale-hx,click.y()/scale-hy)>1.5)dragged=true;
            if(dragged){yaw+=dx/scale*.65;pitch=Math.clamp(pitch+dy/scale*.48,3,89);}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double amount){
        if(chooser>=0){if(chooser==6)turnServices(amount<0?1:-1);return true;}
        if(gallery){treePage(amount<0?1:-1);return true;}
        if(history!=null){historyStep(amount<0?1:-1);return true;}
        if(layout!=null){if(layout.libraryOpen&&x/scale>=right)layout.page(amount<0?1:-1);else layout.zoom((int)(x/scale),(int)(y/scale),Math.pow(1.18,amount));return true;}
        if(help||editSeed||drop!=null||amount==0)return true;
        int step=amount<0?1:-1;
        if(part>=0){matRow+=step*2;rememberPalette();}
        else if(x/scale<left)first+=step*2;
        else if(x/scale<right)zoom=Math.clamp(zoom*Math.pow(1.13,amount),.35,4);
        else{
            if(settings.mode==1)settings.length-=step*4;
            else if(settings.mode==5)Forest.resize(settings,-step);
            else if(settings.mode==4)settings.depth-=step*(settings.ribbon()?4:2);
            else settings.floors-=step;
            rebuild();
        }
        return true;
    }
    @Override public boolean keyPressed(KeyEvent key){
        int k=key.key();
        if(binding){
            if(k==InputConstants.KEY_ESCAPE)binding=false;
            else menuKey(com.mojang.blaze3d.platform.InputConstants.getKey(key));
            return true;
        }
        if(chooser>=0){
            if(k==InputConstants.KEY_ESCAPE)chooser=chooser==7?6:-1;
            if(chooser==6&&k==InputConstants.KEY_LEFT)turnServices(-1);
            if(chooser==6&&k==InputConstants.KEY_RIGHT)turnServices(1);
            return true;
        }
        if(gallery){
            if(k==InputConstants.KEY_ESCAPE)gallery=planting=false;
            if(k==InputConstants.KEY_LEFT||k==InputConstants.KEY_RIGHT)treePage(k==InputConstants.KEY_LEFT?-1:1);
            return true;
        }
        if(history!=null){
            if(typing){
                if(k==InputConstants.KEY_ESCAPE){typing=false;rename=0;searchText=history.query();}
                if(k==InputConstants.KEY_BACKSPACE&&!searchText.isEmpty())searchText=searchText.substring(0,searchText.offsetByCodePoints(searchText.length(),-1));
                if(k==InputConstants.KEY_RETURN||k==InputConstants.KEY_NUMPADENTER)runSearch();
                return true;
            }
            if(k==InputConstants.KEY_ESCAPE)onClose();
            if(k==InputConstants.KEY_LEFT||k==InputConstants.KEY_RIGHT)historyStep(k==InputConstants.KEY_LEFT?-1:1);
            return true;
        }
        if(layout!=null){layout.key(k,key.modifiers());return true;}
        if(drop!=null){if(k==InputConstants.KEY_ESCAPE)drop=null;return true;}
        if(help||editSeed){
            if(k==InputConstants.KEY_ESCAPE){help=false;editSeed=false;}
            else if(editSeed&&(k==InputConstants.KEY_RETURN||k==InputConstants.KEY_NUMPADENTER))applySeed();
            else if(editSeed&&k==InputConstants.KEY_BACKSPACE&&!seedText.isEmpty())seedText=seedText.substring(0,seedText.length()-1);
            return true;
        }
        if(part>=0){
            if(k==InputConstants.KEY_ESCAPE)part=-1;
            if(k==InputConstants.KEY_BACKSPACE&&!filter.isEmpty()){
                filter=filter.substring(0,filter.offsetByCodePoints(filter.length(),-1));search();
            }
            return true;
        }
        switch(k){
            case InputConstants.KEY_V -> newVariant();
            case InputConstants.KEY_SPACE -> play();
            case InputConstants.KEY_RETURN,InputConstants.KEY_NUMPADENTER -> prepare();
            case InputConstants.KEY_Z -> {if((key.modifiers()&InputConstants.MOD_CONTROL)!=0){
                if((key.modifiers()&InputConstants.MOD_SHIFT)!=0){minecraft.gui.setScreen(null);GorodClient.redo();}else undo();}}
            case InputConstants.KEY_Y -> {if((key.modifiers()&InputConstants.MOD_CONTROL)!=0){minecraft.gui.setScreen(null);GorodClient.redo();}}
            case InputConstants.KEY_R -> resetView();
            default -> {return super.keyPressed(key);}
        }
        return true;
    }
    @Override public boolean charTyped(CharacterEvent ch){
        if(history!=null){
            if(typing&&searchText.length()+ch.codepointAsString().length()<=64&&!Character.isISOControl(ch.codepoint())&&ch.codepoint()!=167)searchText+=ch.codepointAsString();
            return true;
        }
        if(editSeed && seedText.length()<6 && ch.codepointAsString().matches("[A-Fa-f0-9]"))seedText+=ch.codepointAsString().toUpperCase(Locale.ROOT);
        if(part>=0 && filter.length()<38 && !Character.isISOControl(ch.codepoint())){filter+=ch.codepointAsString();search();}
        return true;
    }
}
