package ru.gorod;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

final class WheelScreen extends Screen {
    private final String[] options=GorodClient.wheelOptions();
    private static final String[] SHORT={"G","V","+","R","Esc","ЛКМ","−","Ctrl Z"};
    private final int radius=94, core=48;
    private static final double STEP=Math.PI/4;
    private int selected=-1;
    WheelScreen(){super(Text.literal("Управление стройкой"));}
    @Override public boolean shouldPause(){return false;}
    @Override public void renderBackground(DrawContext ctx,int mouseX,int mouseY,float delta){}
    private static int sector(double x,double y){
        return ((int)Math.floor(Math.atan2(x,-y)/STEP+.5))&7;
    }
    private void choose(boolean click){
        int id=selected;close();
        if(id!=7||click)GorodClient.wheel(id);
    }
    @Override public boolean keyReleased(KeyInput key){
        if(key.key()==GLFW.GLFW_KEY_LEFT_ALT){choose(false);return true;}
        return super.keyReleased(key);
    }
    @Override public boolean mouseClicked(Click click,boolean twice){
        if(click.button()==0)choose(true);else close();
        return true;
    }
    @Override public void render(DrawContext g,int mouseX,int mouseY,float delta){
        int x=width/2,y=height/2;
        double d=Math.hypot(mouseX-x,mouseY-y);
        selected=d<core-5?-1:sector(mouseX-x,mouseY-y);
        g.fill(0,0,width,height,0x39030812);
        var m=g.getMatrices();m.pushMatrix();m.translate(x,y);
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
            g.drawCenteredTextWithShadow(textRenderer,key,xx,yy-5,i==selected?0xffffffff:0xffb6caff);
        }
        String title=selected<0?"ГОРОД":options[selected];
        g.drawCenteredTextWithShadow(textRenderer,title,0,-10,0xffffffff);
        g.drawCenteredTextWithShadow(textRenderer,selected==7?"Нажми ЛКМ":selected<0?"Выбери":"Отпусти Alt",0,3,0xffa4baff);
        m.popMatrix();
    }
}