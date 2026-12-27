package ru.gorod;

import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;

/** Match parking gates with a real street. Do this before sidewalk filling.
 * The preview and the server use the same search in site coordinates. */
final class Driveways {
    private final World world;
    private final Plan p;
    private final BlockPos origin;
    private final int rotation;
    private final Redevelop survey;

    Driveways(World world,Plan p,BlockPos origin,int r,Redevelop survey){
        this.world=world;this.p=p;this.origin=origin;this.rotation=r;this.survey=survey;
    }
    int connect(){
        int n=0;
        for(var gate:p.gates)if(link(gate))n++;
        return n;
    }
    private BlockPos at(int x,int z){return AutoWalk.at(origin,rotation,x,z);}
    private String ground(Plan.Gate g,int u,int v){
        int x=g.x(u,v),z=g.z(u,v);
        if(Math.abs(x)>510||Math.abs(z)>510)return "";
        String b=p.get(x,0,z);
        if(!b.equals("air"))return b;
        var pos=at(x,z);
        if(!world.isChunkLoaded(pos))return "";
        var state=world.getBlockState(pos);
        if(state.hasBlockEntity()||!state.getFluidState().isEmpty())return "";
        return RoadLinks.name(state);
    }
    private boolean passable(String name){
        return RoadCut.surface(name)||name.equals("grass_block")||name.equals("dirt")||name.equals("dirt_path")||
            name.equals("gravel")||name.equals("coarse_dirt")||name.equals("stone")||name.equals("sand");
    }
    private boolean lane(Plan.Gate g,int distance){
        int dark=0;
        for(int x=-g.half();x<=g.half();x++){
            String a=ground(g,x,distance);
            if(!RoadCut.road(a))return false;
            for(int j=1;j<=2;j++){
                String b=ground(g,x,distance+j);
                if(RoadCut.asphalt(b))dark++;
            }
        }
        return dark>=g.half()*2;
    }
    boolean link(Plan.Gate g){
        if(!ground(g,0,0).equals(g.asphalt()))return false;
        if(p.gates.isEmpty()&&RoadCut.asphalt(ground(g,0,1))&&lane(g,1))return false;
        int v=1;
        for(;v<=24;v++){
            if(lane(g,v))break;
            if(!passable(ground(g,0,v)))return false;
        }
        if(v>24)return false;
        for(int i=1;i<=v;i++)for(int u=-g.half();u<=g.half();u++){
            int x=g.x(u,i),z=g.z(u,i);
            if(!passable(ground(g,u,i)))return false;
            var a=at(x,z);
            for(int h=1;h<=4;h++){
                String local=p.get(x,h,z);
                if(!local.equals("air")&&!local.equals("cave_air"))return false;
                var state=world.getBlockState(a.up(h));
                if(state.isAir()||state.isReplaceable())continue;
                String b=RoadLinks.name(state);
                if(state.hasBlockEntity()||!state.getFluidState().isEmpty()||!(LampRepair.pole(b)||LampRepair.head(b)||
                    b.endsWith("_leaves")||b.endsWith("_log")||b.equals("polished_andesite")||b.equals("iron_trapdoor")))return false;
            }
        }
        for(int i=1;i<=v;i++)for(int u=-g.half();u<=g.half();u++){
            int x=g.x(u,i),z=g.z(u,i);
            var pos=at(x,z);
            if(survey!=null){
                var old=world.getBlockState(pos);
                if(RoadCut.surface(RoadLinks.name(old)))survey.edits.putIfAbsent(pos.asLong(),old);
                survey.removeStreetObjects(pos);
                survey.clearParkLamp(pos);
            }
            p.set(x,0,z,u==0&&i<v-1&&i%5<2?g.paint():g.asphalt());
        }
        p.note("Выезды на улицу");
        return true;
    }
}
