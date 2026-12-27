package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Clear only authored columns, never a rectangular bounding box around a curved street. */
final class Clearance {
    static boolean enabled(Settings s){
        return s.replace&&supports(s);
    }
    static boolean supports(Settings s){
        return s.building()||s.mode==1||s.arena()||s.lots();
    }
    // Adjacent logs schedule an update of leaf distance. That property can
    // change between validation and placement without any player editing a block.
    static boolean unchanged(BlockState now,BlockState expected){
        if(now==expected)return true;
        if(expected==null||now.getBlock()!=expected.getBlock()||!(now.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock))return false;
        var distance=net.minecraft.world.level.block.LeavesBlock.DISTANCE;
        return now.setValue(distance,expected.getValue(distance))==expected;
    }
    static boolean keep(BlockState state){
        return state.hasBlockEntity()||state.is(Blocks.BEDROCK)||state.is(Blocks.BARRIER)
            ||state.is(Blocks.END_PORTAL)||state.is(Blocks.END_PORTAL_FRAME);
    }
    static void prepare(ServerLevel world,Request req,Plan p,Map<Long,BlockState> edits){
        Settings s=req.settings();
        int half=s.bridge()?Streets.width(s)/2:0;
        var heights=new HashMap<RoadCut.Cell,Integer>();
        if(s.bridge()){
            for(int z=0;z<s.length;z++){
                int level=Bridges.level(s,z);
                for(int x=-half;x<=half;x++)clear(world,req,p,edits,x,z,level+1,level+6);
            }
            return;
        }
        p.forEach((x,y,z,b)->{
            if(y<0||b.equals("cave_air"))return;
            if(y==0&&s.mode==1&&!s.special()&&!RoadCut.road(b)&&!b.equals("moss_block")&&!b.equals("red_terracotta"))return;
            // Redevelop keeps a street tree when its planting bed stays on
            // the pavement. Don't clear just the centre of its crown later.
            if(y==0&&s.mode==1&&!s.special()&&b.equals("moss_block")&&p.get(x,1,z).equals("air")){
                var at=AutoWalk.at(req.origin(),req.rotation(),x,z);
                if(LampRepair.kind(world,at).equals("moss_block")&&LampRepair.kind(world,at.above()).endsWith("_log"))return;
            }
            int h=y==0?(s.river()?3:s.mode==1?6:s.mode==2&&RoadCut.road(b)?5:2):y;
            heights.merge(new RoadCut.Cell(x,z),h,Math::max);
        });
        heights.forEach((c,h)->{
            if(p.get(c.x(),0,c.z()).equals("air"))return;
            // A setback can expose the ceiling of a lower floor as a terrace.
            int top=s.building()&&h>=4&&h%4==0?h+2:h;
            clear(world,req,p,edits,c.x(),c.z(),1,top);
        });
    }
    static void clear(ServerLevel world,Request req,Plan p,Map<Long,BlockState> edits,int x,int z,int low,int high){
        var at=AutoWalk.at(req.origin(),req.rotation(),x,z);
        if(!world.hasChunkAt(at))return;
        for(int y=low;y<=high;y++){
            if(!p.get(x,y,z).equals("air"))continue;
            BlockPos b=at.above(y);
            var state=world.getBlockState(b);
            if(state.isAir()||keep(state))continue;
            edits.put(b.asLong(),state);p.set(x,y,z,"cave_air");
        }
    }
}
