package ru.gorod;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/** Interpolate server progress rather than advancing while the integrated server is paused. */
final class PlantRenderer implements Equipment.Mesh {
    static PlantRenderer current;
    final PlantPacket info;
    final Object world;
    float start,goal;
    long last;
    MatrixStack.Entry pose;
    VertexConsumer vertices;
    PlantRenderer(PlantPacket p){
        info=p;world=MinecraftClient.getInstance().world;
        start=goal=p.time();last=System.nanoTime();
    }
    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(PlantPacket.ID,(packet,ctx)->{
            if(packet.time()<0){if(current!=null&&current.info.job()==packet.job())current=null;return;}
            if(packet.plant()!=null)current=new PlantRenderer(packet);
            if(current!=null&&current.info.job()==packet.job()){
                current.start=current.time();current.goal=packet.time();current.last=System.nanoTime();
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(ctx->{if(current!=null)current.render(ctx);});
    }
    static void check(MinecraftClient c){
        if(current!=null&&(current.world!=c.world||!c.isPaused()&&System.nanoTime()-current.last>15_000_000_000L))current=null;
    }
    float time(){return Plant.lerp(start,goal,Plant.sat((System.nanoTime()-last)/50_000_000f));}
    void render(WorldRenderContext ctx){
        var m=ctx.matrices();var eye=ctx.worldState().cameraRenderState.pos;var at=info.at();
        if(m==null||eye==null||MinecraftClient.getInstance().world!=world)return;
        m.push();
        try{
            m.translate(at.getX()+.5-eye.x,at.getY()-eye.y,at.getZ()+.5-eye.z);
            m.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(90*info.turn()));
            m.translate(-.5,0,-.5);
            pose=m.peek();vertices=ctx.consumers().getBuffer(RenderLayers.debugFilledBox());
            Equipment.render(info.plant(),time(),this);
        }finally{pose=null;vertices=null;m.pop();}
    }
    void vertex(Equipment.V v,int rgb){vertices.vertex(pose,v.x(),v.y(),v.z()).color(rgb|0xff000000);}
    public void face(Equipment.V a,Equipment.V b,Equipment.V c,Equipment.V d,int rgb){
        vertex(a,rgb);vertex(b,rgb);vertex(c,rgb);vertex(d,rgb);
    }
}