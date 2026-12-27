package ru.gorod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

import com.mojang.blaze3d.platform.InputConstants;

/** Reuses the editor's textured model renderer on the current brush footprint. */
final class ForestScreen extends Screen {
    private static final int BASE=0xff0a1018,PANEL=0xff111a25,FIELD=0xff1a2735,HOVER=0xff2b4052,
        EDGE=0xff2c3b4b,INK=0xffebf2ff,MUTED=0xffa1b4c9,MINT=0xff7be3bd,ON=0xff1a453e;
    private static final int[] ICONS={4,74,223,144,133,255,111,88,78};
    private final ForestBrush brush;
    private final Woodland.Options o=ForestBrush.options;
    private final Preview preview=new Preview();
    private record Button(int x,int y,int w,int h,Runnable run){}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private boolean models,drag;
    private int filter=-1,page,w,h,left,right,mx,my;
    private float scale;
    private double yaw=34,pitch=31,zoom=1;
    private GuiGraphicsExtractor g;
    private String note="";
    ForestScreen(ForestBrush brush){
        super(Component.literal("Город • Кисть леса"));this.brush=brush;models=o.models.length!=0;
        if(models)page=o.models[0]/12;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor ctx,int x,int y,float delta){}
    @Override public void removed(){preview.close();GorodClient.save();}
    @Override public void onClose(){brush.back();}
    private void fill(int x,int y,int ww,int hh,int color){g.fill(x,y,x+ww,y+hh,color);}
    private void label(String s,int x,int y,int color){g.text(font,s,x,y,color,false);}
    private String fit(String s,int width){return font.width(s)<=width?s:font.plainSubstrByWidth(s,width-7)+"…";}
    private void center(String s,int x,int y,int color){label(s,x-font.width(s)/2,y,color);}
    private boolean over(int x,int y,int a,int b){return mx>=x&&my>=y&&mx<x+a&&my<y+b;}
    private void button(String t,int x,int y,int a,int b,int type,Runnable run){
        boolean hot=over(x,y,a,b);
        fill(x,y,a,b,type==2?(hot?0xffa2f6d5:MINT):hot?HOVER:type==1?ON:FIELD);
        if(type==1)fill(x,y+b-2,a,2,MINT);
        center(fit(t,a-6),x+a/2,y+(b-8)/2,type==2?BASE:type==1?MINT:INK);
        buttons.add(new Button(x,y,a,b,run));
    }
    private void refresh(){note="";brush.refresh();}
    private void adjust(String name,String unit,int value,int min,int max,int step,int y,IntConsumer change){
        int x=right+13,a=w-x-13;
        label(name,x,y,MUTED);
        String n=value+unit;label(n,x+a-font.width(n),y,INK);
        IntConsumer update=v->{v=Math.clamp(v,min,max);if(v==value)return;change.accept(v);if(!name.equals("Радиус кисти"))refresh();};
        button("−",x,y+13,20,19,0,()->update.accept(value-step));
        button("+",x+a-20,y+13,20,19,0,()->update.accept(value+step));
        int width=a-58,at=width*(value-min)/(max-min);
        fill(x+29,y+21,width,3,EDGE);fill(x+29,y+21,at,3,MINT);
        fill(x+26+at,y+17,6,11,MINT);
        buttons.add(new Button(x+22,y+12,a-44,20,()->update.accept(min+(int)Math.round((double)(mx-x-29)*(max-min)/width))));
    }
    private void species(int id){
        if(o.models.length>0){o.models=new int[0];o.mix=1<<id;}
        else if(o.mix!=(1<<id))o.mix^=1<<id;
        refresh();
    }
    private void choose(int id){
        if(Arrays.stream(o.models).anyMatch(i->i==id))o.models=Arrays.stream(o.models).filter(i->i!=id).toArray();
        else if(o.models.length<12)o.models=IntStream.concat(Arrays.stream(o.models),IntStream.of(id)).toArray();
        else{note="Уже выбрано 12 моделей";return;}
        refresh();
    }
    private int[] ids(){return IntStream.range(0,Forest.COUNT).filter(i->filter<0||Forest.species(i)==filter).toArray();}
    private void flip(int step){page=Math.floorMod(page+step,(ids().length+11)/12);}
    private void filter(int step){filter=Math.floorMod(filter+1+step,Forest.species.length+1)-1;page=0;}
    private void library(){
        int unit=(left-22)/2;
        button("Породы",9,45,unit,22,models?0:1,()->models=false);
        button("Модели · 370",12+unit,45,unit,22,models?1:0,()->models=true);
        int[] list=models?ids():ICONS;
        int from=0,y=78;
        if(models){
            int pages=(list.length+11)/12;page=Math.clamp(page,0,pages-1);from=12*page;
            button("‹",9,74,23,19,0,()->filter(-1));
            button(filter<0?"Все породы":Forest.species[filter],35,74,left-70,19,0,()->filter(1));
            button("›",left-32,74,23,19,0,()->filter(1));y=99;
            button("←",9,h-90,36,19,0,()->flip(-1));
            center((page+1)+" / "+pages,left/2,h-84,MUTED);
            button("→",left-45,h-90,36,19,0,()->flip(1));
        }
        int cols=(left-15)/3,rows=(h-y-(models?94:104))/(models?4:3);
        String hint="";
        for(int i=0;i<(models?12:9)&&i+from<list.length;i++){
            int id=list[from+i],k=i,x=9+(i%3)*cols,top=y+(i/3)*rows;
            boolean hot=over(x,top,cols-4,rows-4);
            boolean picked=models?Arrays.stream(o.models).anyMatch(j->j==id):o.models.length==0&&(o.mix&(1<<i))!=0;
            fill(x,top,cols-4,rows-4,picked?ON:hot?HOVER:FIELD);
            if(picked){fill(x,top+rows-6,cols-4,2,MINT);label("+",x+4,top+3,MINT);}
            int side=Math.min(rows-21,cols-9);
            StyleIcons.draw(g,Forest.ICON+id,x+(cols-4-side)/2,top+1+(rows-21-side)/2,side);
            String title=models?"№ "+(id+1):Forest.species[i];
            center(fit(title,cols-7),x+(cols-4)/2,top+rows-17,picked?MINT:INK);
            if(hot)hint=models?Forest.model(id).name()+"  ·  "+Forest.model(id).dimensions():title;
            buttons.add(new Button(x,top,cols-4,rows-4,()->{if(models)choose(id);else species(k);}));
        }
        if(!models){
            button("Смешанный",9,h-98,unit,22,0,()->{o.models=new int[0];o.mix=7;refresh();});
            button("Все породы",12+unit,h-98,unit,22,0,()->{o.models=new int[0];o.mix=(1<<Forest.species.length)-1;refresh();});
        }
        center(fit(!hint.isEmpty()?hint:o.models.length>0?"Свои модели · "+o.models.length+" из 12":"Выбрано пород · "+Integer.bitCount(o.mix),left-12),left/2,h-62,MUTED);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor ctx,int mouseX,int mouseY,float delta){
        g=ctx;scale=Math.min(1f,Math.min(width/800f,height/450f));
        w=Math.round(width/scale);h=Math.round(height/scale);
        left=Math.clamp(w*28/100,225,282);right=w-Math.clamp(w/4,204,248);
        mx=(int)(mouseX/scale);my=(int)(mouseY/scale);
        buttons.clear();var matrix=g.pose();matrix.pushMatrix();matrix.scale(scale,scale);
        fill(0,0,w+1,h+1,BASE);fill(0,36,left,h-80,PANEL);fill(right,36,w-right,h-80,PANEL);
        fill(0,35,w,1,EDGE);fill(0,h-45,w,1,EDGE);
        fill(12,10,3,15,MINT);label("КИСТЬ ЛЕСА",22,14,MINT);
        boolean sample=brush.cells()==0;
        label(sample?"Образец леса":"Выделено в мире  ·  "+brush.cells()+" бл.",left+12,14,INK);
        button("Другой вариант",right-112,7,103,21,0,()->{brush.variant();note="";});
        button(sample?"Вернуться в редактор":"Вернуться на участок",right+10,7,w-right-20,21,0,this::onClose);
        library();
        int a=right-left;
        preview.draw(ctx,brush.preview,left,36,a,h-80,yaw,pitch,zoom,null,-1,Integer.MAX_VALUE);
        button("3D",left+9,45,32,20,pitch<80?1:0,()->{pitch=31;yaw=34;zoom=1;});
        button("План",left+44,45,43,20,pitch>=80?1:0,()->{pitch=89;yaw=0;zoom=1;});
        button("−",right-84,45,22,20,0,()->zoom=Math.max(.4,zoom/1.17));
        button("1:1",right-59,45,25,20,0,()->zoom=1);
        button("+",right-31,45,22,20,0,()->zoom=Math.min(4,zoom*1.17));
        center("ЛКМ вращать    ·    Колесо масштаб",left+a/2,h-62,MUTED);
        int step=Math.clamp((h-208)/5,46,62);
        label("ПОСАДКА",right+13,51,MINT);
        adjust("Радиус кисти"," бл.",o.radius,2,32,1,73,v->o.radius=v);
        adjust("Густота"," %",o.density,5,100,5,73+step,v->o.density=v);
        adjust("Высота"," бл.",o.height,5,36,1,73+2*step,v->o.height=v);
        adjust("Разброс высоты"," %",o.variation,0,45,5,73+3*step,v->o.variation=v);
        adjust("До построек"," бл.",o.margin,0,10,1,73+4*step,v->o.margin=v);
        int y=73+5*step;
        fill(right+12,y-2,w-right-24,1,EDGE);
        label("Деревьев  "+brush.count(),right+13,y+10,INK);
        label("Блоков  "+brush.layout.plan().size(),right+13,y+25,MUTED);
        String status=!note.isEmpty()?note:brush.layout.full()?"Лимит · уменьши участок":brush.count()==0?"Уменьши высоту или отступ":sample?"Рельеф учтём на участке":"Посадка по предпросмотру";
        label(fit(status,w-right-24),right+13,y+43,brush.count()==0||brush.layout.full()||!note.isEmpty()?0xffffb685:MINT);
        label(sample?"Зажми ЛКМ и веди кистью по земле. Отпусти, чтобы увидеть деревья.":"Меняй деревья на выделенной земле. Tab вернёт к кисти.",12,h-26,MUTED);
        if(!sample&&brush.count()>0)button("К кисти",right-96,h-35,85,25,0,brush::draw);
        button(sample?"Рисовать в мире  →":brush.count()==0?"Изменить участок":"Посадить лес  →",right+10,h-35,w-right-20,25,2,
            sample||brush.count()==0?brush::draw:brush::plant);
        matrix.popMatrix();g=null;
    }
    @Override public boolean mouseClicked(MouseButtonEvent click,boolean twice){
        if(click.button()!=0)return true;
        mx=(int)(click.x()/scale);my=(int)(click.y()/scale);
        for(var button:buttons)if(over(button.x,button.y,button.w,button.h)){button.run.run();return true;}
        drag=mx>=left&&mx<right&&my>=36&&my<h-45;
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent click){drag=false;return true;}
    @Override public boolean mouseDragged(MouseButtonEvent click,double dx,double dy){
        if(drag){yaw+=dx/scale*.65;pitch=Math.clamp(pitch+dy/scale*.48,4,89);}return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double amount){
        if(x/scale<left&&models)flip(amount<0?1:-1);
        else zoom=Math.clamp(zoom*Math.pow(1.13,amount),.4,4);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent key){
        switch(key.key()){
            case InputConstants.KEY_ESCAPE->onClose();
            case InputConstants.KEY_TAB->brush.draw();
            case InputConstants.KEY_V->brush.variant();
            case InputConstants.KEY_LEFT->flip(-1);
            case InputConstants.KEY_RIGHT->flip(1);
            default->{if(GorodClient.open.matches(key))brush.draw();}
        }
        return true;
    }
}
