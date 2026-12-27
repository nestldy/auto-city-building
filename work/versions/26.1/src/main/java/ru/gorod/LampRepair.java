package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Extend a road edit to the end of each cut arm, even if it overhangs another lane. */
final class LampRepair {
    static boolean pole(String b){return b.equals("andesite_wall")||b.equals("polished_blackstone_wall");}
    static boolean lamp(String b){return b.equals("sea_lantern")||b.equals("ochre_froglight");}
    static boolean slab(String b){return b.equals("smooth_stone_slab")||b.equals("polished_blackstone_slab");}
    static boolean head(String b){
        return lamp(b)||slab(b)||b.equals("light_gray_concrete")||b.equals("polished_blackstone")||b.equals("iron_bars");
    }
    static String kind(ServerLevel w,BlockPos pos){
        if(!w.hasChunkAt(pos)||!w.isInWorldBounds(pos))return "";
        var b=w.getBlockState(pos);
        if(b.hasBlockEntity()||!b.getFluidState().isEmpty())return "";
        var id=BuiltInRegistries.BLOCK.getKey(b.getBlock());return id.getNamespace().equals("minecraft")?id.getPath():"";
    }
    static final int RANGE=96;
    // Search only loaded palettes. A facade light has no matching bracket
    // and post, so this never puts stone on arbitrary sea lanterns.
    static Plan caps(ServerLevel w,BlockPos origin){
        var work=new Plan();
        int ox=origin.getX(),oy=origin.getY(),oz=origin.getZ();
        for(int cx=(ox-RANGE)>>4;cx<=(ox+RANGE)>>4;cx++)for(int cz=(oz-RANGE)>>4;cz<=(oz+RANGE)>>4;cz++){
            var chunk=w.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null)continue;
            var sections=chunk.getSections();
            for(int i=0;i<sections.length;i++){
                var section=sections[i];
                int bottom=chunk.getSectionYFromSectionIndex(i)*16;
                if(bottom>oy+RANGE||bottom+15<oy-RANGE||section.hasOnlyAir()||
                    !section.maybeHas(b->b.is(net.minecraft.world.level.block.Blocks.SEA_LANTERN)))continue;
                for(int y=0;y<16;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                    if(!section.getBlockState(x,y,z).is(net.minecraft.world.level.block.Blocks.SEA_LANTERN))continue;
                    var bulb=new BlockPos((cx<<4)+x,bottom+y,(cz<<4)+z);
                    if(!bulb.closerThan(origin,RANGE)||!w.isInWorldBounds(bulb.above())||!w.getBlockState(bulb.above()).isAir())continue;
                    if(streetHead(w,bulb))work.set(bulb.getX()-ox,bulb.getY()+1-oy,bulb.getZ()-oz,"smooth_stone_slab[type=bottom]");
                }
            }
        }
        return work;
    }
    private static boolean streetHead(ServerLevel w,BlockPos light){
        for(Direction dir:Direction.Plane.HORIZONTAL)for(int distance=1;distance<=3;distance++){
            var top=light.relative(dir,distance);
            String center=kind(w,top);
            if(!center.equals("light_gray_concrete")&&!center.equals("polished_blackstone"))continue;
            if(!pole(kind(w,top.below()))||!pole(kind(w,top.below(2))))continue;
            var from=dir.getOpposite();
            if(distance==1&&center.equals("polished_blackstone")&&slab(kind(w,top.relative(from,2))))return true;
            if(!slab(kind(w,top.relative(from))))continue;
            if(distance==2&&slab(kind(w,top.relative(from,3))))return true;
            if(lamp(kind(w,top.relative(from,2)))&&lamp(kind(w,top.relative(from,3)))&&slab(kind(w,top.relative(from,4))))return true;
        }
        return false;
    }
    static void cut(ServerLevel w,Request req,Plan plan,Map<Long,BlockState> edits){
        StreetLights.prune(plan);
        var starts=new HashSet<BlockPos>();
        plan.forEach((x,y,z,b)->{
            if(y>=1&&y<=11){
                var at=AutoWalk.at(req.origin(),req.rotation(),x,z).above(y);
                if(edits.containsKey(at.asLong())&&w.getBlockState(at)==edits.get(at.asLong()))starts.add(at);
            }
        });
        var seen=new HashSet<BlockPos>();
        for(var start:starts){
            if(seen.contains(start))continue;
            String b=kind(w,start);
            if(!pole(b)&&!head(b))continue;
            var poleAt=start;
            if(!pole(b)){
                for(int d=0;d<=4;d++)for(Direction dir:Direction.Plane.HORIZONTAL){
                    var at=start.relative(dir,d);
                    if(pole(kind(w,at))||pole(kind(w,at.below()))||pole(kind(w,at.below(2))))poleAt=at;
                }
            }
            var base=new BlockPos(poleAt.getX(),req.origin().getY(),poleAt.getZ());
            if(!pole(kind(w,base.above(2))))continue;
            int h=2;
            while(h<=9&&pole(kind(w,base.above(h))))h++;
            if(h<4||h>9)continue;
            var top=base.above(h);
            for(Direction dir:Direction.Plane.HORIZONTAL){
                boolean match=false;
                for(int id:new int[]{6,4,1,2,3,5,0}){
                    var group=StreetLights.parts(0,0,dir.getStepX(),dir.getStepZ(),id,"polished_andesite");
                    boolean ok=true;
                    for(var a:group){
                        if(a.y()==1||a.id().equals("smooth_stone_slab[type=bottom]"))continue;
                        String expected=a.id().split("\\[",2)[0];
                        if(!kind(w,base.offset(a.x(),a.y(),a.z())).equals(expected)){ok=false;break;}
                    }
                    if(!ok)continue;
                    for(var a:group){
                        var pos=base.offset(a.x(),a.y(),a.z());
                        if(a.id().equals("smooth_stone_slab[type=bottom]")&&!kind(w,pos).equals("smooth_stone_slab"))continue;
                        if(a.y()==1&&!kind(w,pos).equals(a.id())&&!edits.containsKey(pos.asLong()))continue;
                        seen.add(pos);remove(w,req,plan,edits,pos);
                    }
                    if(plan.features.containsKey("Выезды на улицу"))
                        relocate(w,req,plan,base,dir,id);
                    match=true;break;
                }
                if(match)break;
            }
        }
        // A legacy or manually capped head may differ from the current templates.
        // Follow its remaining pieces only if the new road has removed the last support.
        for(var start:starts)if(!seen.contains(start)&&head(kind(w,start)))loose(w,req,plan,edits,start,false);
    }
    private static void relocate(ServerLevel w,Request req,Plan plan,BlockPos base,Direction arm,int id){
        int r=req.rotation(),dx=arm.getStepX(),dz=arm.getStepZ();
        // Keep the same line of poles. Never put a new base in a driveway,
        // under a crown or beside another light.
        search:for(int i=1;i<=16;i++){
            int step=(i+1)/2*(i%2==0?-1:1);
            var at=base.offset(-dz*step,0,dx*step);
            int x=Plan.rx(at.getX()-req.origin().getX(),at.getZ()-req.origin().getZ(),-r);
            int z=Plan.rz(at.getX()-req.origin().getX(),at.getZ()-req.origin().getZ(),-r);
            String ground=kind(w,at);
            if(!RoadCut.walk(ground)||ground.equals("red_terracotta")||RoadCut.road(plan.get(x,0,z)))continue;
            for(int j=-3;j<=3;j++){
                var near=at.offset(-dz*j,2,dx*j);
                if(near.equals(base.above(2)))continue; // This support is being removed.
                if(pole(kind(w,near))||kind(w,near).endsWith("_log"))continue search;
            }
            var parts=StreetLights.parts(x,z,Plan.rx(dx,dz,-r),Plan.rz(dx,dz,-r),id,"polished_andesite");
            for(var b:parts){
                var pos=AutoWalk.at(req.origin(),r,b.x(),b.z()).above(b.y());
                if(!w.hasChunkAt(pos)||!w.getBlockState(pos).isAir()||!plan.get(b.x(),b.y(),b.z()).equals("air"))continue search;
            }
            for(var b:parts)plan.set(b.x(),b.y(),b.z(),b.id());
            plan.note("Переносы фонарей");return;
        }
    }
    static boolean loose(ServerLevel w,Request req,Plan p,Map<Long,BlockState> edits,BlockPos start,boolean manual){
        var todo=new ArrayDeque<BlockPos>();var group=new HashSet<BlockPos>();
        int bulbs=0,slabs=0;
        if(!head(kind(w,start)))return false;
        todo.add(start);
        while(!todo.isEmpty()){
            var pos=todo.removeFirst();if(!group.add(pos))continue;
            if(group.size()>14||Math.abs(pos.getY()-start.getY())>2||Math.abs(pos.getX()-start.getX())>6||Math.abs(pos.getZ()-start.getZ())>6)return false;
            String b=kind(w,pos);if(lamp(b))bulbs++;if(slab(b))slabs++;
            for(var dir:Direction.values()){
                var n=pos.relative(dir);if(group.contains(n))continue;
                if(!w.hasChunkAt(n)||!w.isInWorldBounds(n))return false;
                String t=kind(w,n);
                if(head(t))todo.add(n);
                else if(!w.getBlockState(n).isAir()&&!(pole(t)&&edits.containsKey(n.asLong())&&!manual))return false;
            }
        }
        if(bulbs==0||bulbs>4||slabs==0&&group.size()>2)return false;
        for(var pos:group)remove(w,req,p,edits,pos);
        return true;
    }
    static void remove(ServerLevel w,Request req,Plan p,Map<Long,BlockState> edits,BlockPos pos){
        int dx=pos.getX()-req.origin().getX(),dz=pos.getZ()-req.origin().getZ();
        int x=Plan.rx(dx,dz,-req.rotation()),z=Plan.rz(dx,dz,-req.rotation()),y=pos.getY()-req.origin().getY();
        var state=w.getBlockState(pos);
        if(state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty())return;
        edits.putIfAbsent(pos.asLong(),state);
        if(p.get(x,y,z).equals("air"))p.set(x,y,z,"cave_air");
    }
}
