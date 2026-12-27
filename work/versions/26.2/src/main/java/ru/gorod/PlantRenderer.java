package ru.gorod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

/** Interpolate server progress rather than advancing while the integrated server is paused. */
final class PlantRenderer implements Equipment.Mesh {
    static final java.util.Map<Long,PlantRenderer> jobs=new java.util.HashMap<>();
    final PlantPacket info;
    final Object world;
    float start,goal;
    long last;
    PoseStack.Pose pose;
    VertexConsumer vertices;
    PlantRenderer(PlantPacket p){
        info=p;world=Minecraft.getInstance().level;
        start=goal=p.time();last=System.nanoTime();
    }
    static void init(){
        ClientPlayNetworking.registerGlobalReceiver(PlantPacket.ID,(packet,ctx)->{
            if(packet.time()<0){jobs.remove(packet.job());return;}
            if(packet.plant()!=null)jobs.put(packet.job(),new PlantRenderer(packet));
            var current=jobs.get(packet.job());
            if(current!=null){
                current.start=current.time();current.goal=packet.time();current.last=System.nanoTime();
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->jobs.values().forEach(job->job.render(ctx)));
    }
    static void check(Minecraft c){
        jobs.values().removeIf(job->job.world!=c.level||!c.isPaused()&&System.nanoTime()-job.last>15_000_000_000L);
    }
    float time(){return Plant.lerp(start,goal,Plant.sat((System.nanoTime()-last)/50_000_000f));}
    void render(LevelRenderContext ctx){
        var m=ctx.poseStack();var eye=ctx.levelState().cameraRenderState.pos;var at=info.at();
        if(m==null||eye==null||Minecraft.getInstance().level!=world)return;
        m.pushPose();
        try{
            m.translate(at.getX()+.5-eye.x,at.getY()-eye.y,at.getZ()+.5-eye.z);
            m.mulPose(Axis.YN.rotationDegrees(90*info.turn()));
            m.translate(-.5,0,-.5);
            float timeNow=time();
            ctx.submitNodeCollector().submitCustomGeometry(m,RenderTypes.debugFilledBox(),(transform,out)->{
                pose=transform;
                vertices=out;
                try { Equipment.render(info.plant(),timeNow,this); }
                finally { pose=null; vertices=null; }
            });
        }finally{m.popPose();}
    }
    void vertex(Equipment.V v,int rgb){vertices.addVertex(pose,v.x(),v.y(),v.z()).setColor(rgb|0xff000000);}
    public void face(Equipment.V a,Equipment.V b,Equipment.V c,Equipment.V d,int rgb){
        vertex(a,rgb);vertex(b,rgb);vertex(c,rgb);vertex(d,rgb);
    }
}