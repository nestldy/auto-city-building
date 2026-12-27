package ru.gorod;

import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

/** The selection and preview are client-only. Only a separate confirmation starts a build. */
final class ForestBrush {
    static Woodland.Options options=new Woodland.Options();
    private static ForestBrush current;
    private static boolean requested;
    private final MinecraftClient client=MinecraftClient.getInstance();
    private final net.minecraft.world.World world=client.world;
    private final Map<Long,BlockPos> area=new HashMap<>();
    private final Deque<Stroke> undo=new ArrayDeque<>();
    private record Stroke(boolean erase,Map<Long,BlockPos> changed){}
    private Stroke stroke;
    private BlockPos last,hover,origin=BlockPos.ORIGIN;
    private boolean eraser;
    private String notice="";
    private int loX,hiX,loY,hiY,loZ,hiZ;
    private static final int CAP=24576;
    Woodland.Layout layout;
    Plan preview;
    int cells(){return area.size();}
    int count(){return layout==null?0:layout.count();}
    static boolean active(){return current!=null;}
    static boolean controlling(){return active()&&MinecraftClient.getInstance().currentScreen==null;}
    static void restore(Woodland.Options o){if(o!=null){o.clamp();options=o;}}
    static void clear(){current=null;requested=false;}
    static void requestMenu(){requested=true;}
    static void open(){
        if(!active()){GorodClient.cancel();current=new ForestBrush();}
        if(current.stroke!=null)current.release();
        current.menu();
    }
    private void menu(){
        Ghost.hide();
        if(preview==null)refresh();
        client.setScreen(new ForestScreen(this));
    }
    void back(){
        if(!area.isEmpty()){draw();return;}
        GorodClient.cancel();client.setScreen(new EditorScreen());
    }
    void draw(){
        if(!GorodClient.ready())return;
        client.setScreen(null);
        show();
        point();
    }
    static boolean tick(MinecraftClient client,boolean menuKey){
        if(active()&&(client.world!=current.world||!client.player.isCreative()&&client.currentScreen==null)){
            GorodClient.cancel();return true;
        }
        if(requested||menuKey&&active()){
            requested=false;open();return true;
        }
        if(!active())return false;
        if(client.currentScreen instanceof ForestScreen)return true;
        if(client.currentScreen!=null){GorodClient.cancel();return true;}
        if(!client.isWindowFocused()&&current.stroke!=null)current.release();
        current.point();return true;
    }
    private void point(){
        var hit=client.player.raycast(132,1f,false);
        BlockPos at=hit instanceof BlockHitResult bh&&hit.getType()==HitResult.Type.BLOCK?bh.getBlockPos():null;
        if(Objects.equals(at,hover))return;
        hover=at;
        if(at==null){last=null;Ghost.brush(null,0,false,world);return;}
        if(area.isEmpty()){
            origin=at;
            Ghost.forest(null,origin,area);
        }
        if(stroke!=null)paint(at);
        Ghost.brush(at,options.radius,eraser,world);
    }
    private void bounds(BlockPos p,boolean first){
        if(first){loX=hiX=p.getX();loY=hiY=p.getY();loZ=hiZ=p.getZ();return;}
        loX=Math.min(loX,p.getX());hiX=Math.max(hiX,p.getX());
        loY=Math.min(loY,p.getY());hiY=Math.max(hiY,p.getY());
        loZ=Math.min(loZ,p.getZ());hiZ=Math.max(hiZ,p.getZ());
    }
    private void stamp(int x,int z){
        int radius=options.radius;
        for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
            if(dx*dx+dz*dz>radius*radius)continue;
            int u=x+dx,v=z+dz;
            long k=BlockPos.asLong(u,0,v);
            if(stroke.erase){
                var old=area.remove(k);
                if(old!=null)stroke.changed.put(k,old);
                continue;
            }
            if(area.containsKey(k))continue;
            if(area.size()>=CAP){notice="Предел участка · 24 576 блоков";return;}
            var p=ForestLand.ground(world,u,v);
            if(p==null||!ForestLand.soil(world.getBlockState(p)))continue;
            if(!area.isEmpty()&&(u<hiX-2*Woodland.EDGE||u>loX+2*Woodland.EDGE||
                v<hiZ-2*Woodland.EDGE||v>loZ+2*Woodland.EDGE||p.getY()<hiY-Woodland.RISE||p.getY()>loY+Woodland.RISE)){
                notice="Дальний край за пределами кисти";continue;
            }
            bounds(p,area.isEmpty());area.put(k,p);stroke.changed.put(k,p);
        }
    }
    private void paint(BlockPos at){
        int oldSize=area.size();
        if(last!=null){
            int dx=at.getX()-last.getX(),dz=at.getZ()-last.getZ();
            int steps=(int)Math.ceil(Math.hypot(dx,dz)/Math.max(1,options.radius*.45));
            for(int i=1;i<steps;i++)stamp(last.getX()+Math.round(dx*i/(float)steps),last.getZ()+Math.round(dz*i/(float)steps));
        }
        stamp(at.getX(),at.getZ());last=at;
        if(area.size()!=oldSize)Ghost.forest(null,origin,area);
    }
    private void release(){
        if(stroke==null)return;
        if(!stroke.changed.isEmpty()){
            undo.addLast(stroke);
            if(undo.size()>16)undo.removeFirst();
        }
        stroke=null;last=null;
        refresh();show();
    }
    private void stepBack(){
        if(stroke!=null)release();
        if(undo.isEmpty())return;
        var s=undo.removeLast();
        if(s.erase)area.putAll(s.changed);
        else area.keySet().removeAll(s.changed.keySet());
        notice="";refresh();show();
    }
    void variant(){
        options.seed=java.util.concurrent.ThreadLocalRandom.current().nextInt();
        refresh();
    }
    void refresh(){
        var ground=new ArrayList<Woodland.Cell>();
        boolean sample=area.isEmpty();
        if(sample){
            int r=Math.clamp(options.height*2,17,34);
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                if(x*x+z*z<r*r)ground.add(new Woodland.Cell(x,0,z));
        }else{
            boolean first=true;
            for(var p:area.values()){bounds(p,first);first=false;}
            origin=new BlockPos(loX+(hiX-loX)/2,loY,loZ+(hiZ-loZ)/2);
            for(var p:area.values())ground.add(new Woodland.Cell(p.getX()-origin.getX(),p.getY()-loY,p.getZ()-origin.getZ()));
        }
        ForestLand land=new ForestLand(world,origin,options.margin);
        layout=Woodland.scatter(ground,options,sample?(t,m)->true:land::fits);
        // Only the editor gets a ground plane. The world and the build use the unmodified model.
        preview=layout.plan().fork();
        for(var c:ground)preview.set(c.x(),c.y(),c.z(),"grass_block");
    }
    private void show(){
        hover=null;
        Ghost.forest(area.isEmpty()?null:layout.plan(),origin,area);
    }
    void plant(){
        if(stroke!=null){release();return;}
        if(area.isEmpty()||count()==0){
            GorodClient.tell(area.isEmpty()?"Выдели землю левой кнопкой мыши.":"Нет места. Уменьши высоту деревьев или отступ.");
            return;
        }
        if(!GorodClient.ready())return;
        if(!client.player.getBlockPos().isWithinDistance(origin,156)){
            GorodClient.tell("Подлети к центру участка X "+origin.getX()+" Z "+origin.getZ()+".");return;
        }
        var s=Catalog.fresh(5,0);
        s.woodland=true;s.forestSites=layout.sites().clone();s.forestMargin=options.margin;
        ClientPlayNetworking.send(new Request(false,origin,0,s,false,Request.FOREST,0));
        GorodClient.save();GorodClient.cancel();client.setScreen(null);
    }
    static boolean click(int button,int action){
        var b=current;
        if(action==GLFW.GLFW_PRESS){
            if(button==1){b.plant();return true;}
            b.notice="";b.stroke=new Stroke(b.eraser,new HashMap<>());b.hover=b.last=null;
            b.point();
        }else if(button==0&&action==GLFW.GLFW_RELEASE&&b.stroke!=null){b.point();b.release();}
        return true;
    }
    static boolean scroll(double dy){
        if(dy!=0){options.radius=Math.clamp(options.radius+(dy>0?1:-1),2,32);current.hover=null;current.point();}
        return true;
    }
    static boolean key(int key,int action,int mods){
        if(action!=GLFW.GLFW_PRESS)return false;
        switch(key){
            case GLFW.GLFW_KEY_ESCAPE->{GorodClient.save();GorodClient.cancel();}
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->current.plant();
            case GLFW.GLFW_KEY_TAB->open();
            case GLFW.GLFW_KEY_BACKSPACE->current.stepBack();
            case GLFW.GLFW_KEY_X->{if(current.stroke==null){current.eraser=!current.eraser;current.hover=null;current.notice="";}}
            case GLFW.GLFW_KEY_V->{if(current.stroke==null){current.variant();current.show();}}
            default->{return false;}
        }
        return true;
    }
    static void hud(DrawContext ctx){
        var b=current;
        var font=b.client.textRenderer;
        int x=ctx.getScaledWindowWidth()/2,y=ctx.getScaledWindowHeight()-82;
        String stats=(b.eraser?"Ластик":"Кисть леса")+"  ·  радиус "+options.radius+"  ·  "+b.cells()+" бл.";
        if(b.stroke==null&&!b.area.isEmpty())stats+="  ·  деревьев "+b.count()+(b.layout.full()?"  ·  лимит":"");
        String hint=b.stroke!=null?"Отпусти ЛКМ для просмотра":b.area.isEmpty()?"Веди с зажатой ЛКМ по земле":
            b.count()>0?"ЛКМ рисовать    ПКМ посадить    V вариант":"Нет места · уменьши дерево или отступ";
        if(!b.notice.isEmpty())hint=b.notice;
        String keys="Колесо размер   X ластик   Tab деревья   Backspace назад   Esc выход";
        if(font.getWidth(keys)>x*2-12)keys="Колесо ±    X ластик    Tab меню    ⌫ назад    Esc выход";
        int h=Math.min(x-2,Math.max(font.getWidth(keys),Math.max(font.getWidth(stats),font.getWidth(hint)))/2+10);
        ctx.fill(x-h,y,x+h,y+41,0xe708121b);
        ctx.drawCenteredTextWithShadow(font,stats,x,y+5,b.eraser?0xffffba85:0xff76ffcf);
        ctx.drawCenteredTextWithShadow(font,hint,x,y+17,0xffffffff);
        ctx.drawCenteredTextWithShadow(font,keys,x,y+29,0xffb3c9e6);
    }
}
