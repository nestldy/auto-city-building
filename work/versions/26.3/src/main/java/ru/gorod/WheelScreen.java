package ru.gorod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import com.mojang.blaze3d.platform.InputConstants;

final class WheelScreen extends Screen {
    private final String[] options=GorodClient.wheelOptions();
    private static final String[] SHORT={"G","V","+","R","Esc","ЛКМ","−","Ctrl Z"};
    private final int radius=94, core=48;
    private static final double STEP=Math.PI/4;
    private int selected=-1;
    WheelScreen(){super(Component.literal("Управление стройкой"));}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractBackground(GuiGraphicsExtractor ctx,int mouseX,int mouseY,float delta){}
    private static int sector(double x,double y){
        return ((int)Math.floor(Math.atan2(x,-y)/STEP+.5))&7;
    }
    private void choose(boolean click){
        int id=selected;onClose();
        if(id!=7||click)GorodClient.wheel(id);
    }
    @Override public boolean keyReleased(KeyEvent key){
        if(key.key()==InputConstants.KEY_LALT){choose(false);return true;}
        return super.keyReleased(key);
    }
    @Override public boolean mouseClicked(MouseButtonEvent click,boolean twice){
        if(click.button()==0)choose(true);else onClose();
        return true;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        int x=width/2,y=height/2;
        double d=Math.hypot(mouseX-x,mouseY-y);
        selected=d<core-5?-1:sector(mouseX-x,mouseY-y);
        g.fill(0,0,width,height,0x39030812);
        var m=g.pose();m.pushMatrix();m.translate(x,y);
        for(int j=-radius;j<=radius;j++){
            int last=0,start=-radius;
            for(int i=-radius;i<=radius+1;i++){
                double r=Math.sqrt(i*i+j*j);
                int color=0;
                if(r<core-3)color=0xec0d1120;
                else if(r>=core&&r<=radius){
                    double angle=Math.atan2(i,-j)/STEP;
                    int k=((int)Math.floor(angle+.5))&7;
                    if(Math.abs(Math.rint(angle)-angle)<.482)
                        color=k==selected?(r>radius-3?0xffc1d9ff:0xf54859c3):(r>radius-1?0xff7482b2:0xec181e30);
                }
                if(color!=last){
                    if(last!=0)g.fill(start,j,i,j+1,last);
                    last=color;start=i;
                }
            }
        }
        for(int i=0;i<8;i++){
            int xx=(int)Math.round(71*Math.sin(i*STEP)),yy=(int)Math.round(-71*Math.cos(i*STEP));
            String key=i==3&&options[3].equals("Назад")?"←":SHORT[i];
            g.centeredText(font,key,xx,yy-5,i==selected?0xffffffff:0xffb6caff);
        }
        String title=selected<0?"ГОРОД":options[selected];
        g.centeredText(font,title,0,-10,0xffffffff);
        g.centeredText(font,selected==7?"Нажми ЛКМ":selected<0?"Выбери":"Отпусти Alt",0,3,0xffa4baff);
        m.popMatrix();
    }
}