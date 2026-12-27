package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

final class AutoWalk {
    private static boolean soft(BlockState s){
        return s.is(Blocks.SHORT_GRASS)||s.is(Blocks.FERN)||s.is(Blocks.SNOW)||s.is(Blocks.SHORT_DRY_GRASS);
    }
    private static boolean ground(BlockState s){
        return s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)||s.is(Blocks.COARSE_DIRT)||s.is(Blocks.ROOTED_DIRT)
            ||s.is(Blocks.GRAVEL)||s.is(Blocks.DIRT_PATH)||s.is(Blocks.SAND)||s.is(Blocks.RED_SAND)||s.is(Blocks.PODZOL);
    }
    private static boolean paved(BlockState state,String tile){
        if(state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty())return false;
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(!id.getNamespace().equals("minecraft"))return false;
        String t=id.getPath();
        return t.equals("smooth_stone")||t.equals("bricks")||t.equals("smooth_quartz")||t.equals("quartz_block")
            ||t.equals("smooth_sandstone")||t.equals("dark_prismarine")||t.equals("iron_block")
            ||t.equals("cut_sandstone")||t.equals("packed_mud")||t.equals("cobblestone")
            ||t.endsWith("_concrete")||t.startsWith("polished_")||t.endsWith("_tiles")
            ||t.endsWith("_bricks")||t.endsWith("_planks")||t.endsWith("_terracotta")
            ||t.equals(tile)&&!t.equals("stone")&&!t.equals("moss_block");
    }
    private static boolean facade(BlockState b){
        if(b.isAir()||b.hasBlockEntity()||!b.getFluidState().isEmpty())return false;
        String t=BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();
        return t.contains("glass")||t.equals("stone")||t.equals("andesite")||t.equals("deepslate")||t.equals("sea_lantern")
            ||t.equals("tuff")||t.contains("prismarine")||t.endsWith("_pillar")||t.endsWith("_wall")||paved(b,"");
    }
    static BlockPos at(BlockPos site,int r,int x,int z){
        return site.offset(Plan.rx(x,z,r),0,Plan.rz(x,z,r));
    }
    static Set<Seams.Cell> find(Level w,Plan plan,Settings s,BlockPos origin,int r,boolean repair){
        if(s.special()||!repair&&s.paveGap==0)return Set.of();
        String tile=Buildings.palette(s)[12];
        int distance=s.paveGap==0?8:s.paveGap;
        Seams scan=new Seams((x,z)->{
            BlockPos pos=at(origin,r,x,z);
            if(!w.isInWorldBounds(pos)||!w.hasChunkAt(pos)||!w.getWorldBorder().isWithinBounds(pos))return Seams.WALL;
            if(!repair&&!plan.get(x,0,z).equals("air"))return Seams.WALL;
            BlockState b=w.getBlockState(pos);
            var above=w.getBlockState(pos.above());
            if(!above.isAir()){
                if(facade(above)&&facade(w.getBlockState(pos.above(2))))return Seams.FACADE;
                if(b.is(Blocks.MOSS_BLOCK)){
                    String name=BuiltInRegistries.BLOCK.getKey(above.getBlock()).getPath();
                    if(name.endsWith("_leaves")||name.endsWith("_log"))return Seams.PAVED;
                }
            }
            if(!ground(b))return paved(b,tile)?Seams.PAVED:Seams.WALL;
            if(!above.isAir()&&!soft(above)||!w.getBlockState(pos.above(2)).isAir())return Seams.WALL;
            if(!repair&&(!plan.get(x,1,z).equals("air")||!plan.get(x,2,z).equals("air")))return Seams.WALL;
            return Seams.GROUND;
        },distance);
        return repair?scan.repair():scan.connect(plan);
    }
    static Set<Seams.Cell> selected(Level w,BlockPos start,int[] points){
        return PavingArea.select(points,(x,z)->{
            BlockPos pos=start.offset(x,0,z);
            if(!w.isInWorldBounds(pos)||!w.hasChunkAt(pos)||!w.getWorldBorder().isWithinBounds(pos)||!ground(w.getBlockState(pos)))return false;
            BlockState b=w.getBlockState(pos.above());
            return (b.isAir()||soft(b))&&w.getBlockState(pos.above(2)).isAir();
        });
    }
    static int expand(Level w,Plan plan,Request packet,Map<Long,BlockState> edits,Set<Long> sidewalks){
        var s=packet.settings();
        var tiles=packet.action()==Request.AREA?selected(w,packet.origin(),s.route):find(w,plan,s,packet.origin(),packet.rotation(),packet.repair());
        if(tiles.isEmpty())return 0;
        String tile=Buildings.palette(s)[12];
        for(var c:tiles){
            var pos=at(packet.origin(),packet.rotation(),c.x(),c.z());
            sidewalks.add(pos.asLong());
            var above=w.getBlockState(pos.above());
            if(soft(above)){
                edits.put(pos.above().asLong(),above);
                plan.set(c.x(),1,c.z(),"cave_air");
            }
            plan.set(c.x(),0,c.z(),tile);
        }
        return tiles.size();
    }
}