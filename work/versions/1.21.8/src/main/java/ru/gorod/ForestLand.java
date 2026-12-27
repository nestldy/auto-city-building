package ru.gorod;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/** Both ends of the connection check the same actual tree volume and root support. */
final class ForestLand {
    private final World world;
    private final BlockPos origin;
    private final int margin;
    ForestLand(World world,BlockPos origin,int margin){
        this.world=world;this.origin=origin;this.margin=margin;
    }
    static boolean clear(BlockState b){
        return b.isAir()||b.isOf(Blocks.SHORT_GRASS)||b.isOf(Blocks.FERN)||b.isOf(Blocks.SNOW)
               ||b.isOf(Blocks.DEAD_BUSH)||b.isOf(Blocks.SHORT_DRY_GRASS)||b.isOf(Blocks.TALL_GRASS)||b.isOf(Blocks.LARGE_FERN);
    }
    static boolean soil(BlockState b){
        return b.isOf(Blocks.GRASS_BLOCK)||b.isOf(Blocks.DIRT)||b.isOf(Blocks.MOSS_BLOCK)||b.isOf(Blocks.PODZOL)
            ||b.isOf(Blocks.COARSE_DIRT)||b.isOf(Blocks.ROOTED_DIRT)||b.isOf(Blocks.MYCELIUM)||b.isOf(Blocks.MUD)
            ||b.isOf(Blocks.SAND)||b.isOf(Blocks.RED_SAND)||b.isOf(Blocks.SNOW_BLOCK);
    }
    // Never request a new chunk to resolve a brush stroke.
    static BlockPos ground(World world,int x,int z){
        if(!world.isChunkLoaded(x>>4,z>>4))return null;
        int y=world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(!world.isInHeightLimit(y))return null;
        BlockPos at=new BlockPos(x,y,z);
        for(int i=0;i<3&&clear(world.getBlockState(at));i++)at=at.down();
        return at;
    }
    boolean fits(Woodland.Tree tree,Plan model){
        var c=tree.base();
        BlockPos at=origin.add(c.x(),c.y(),c.z());
        if(!world.isInBuildLimit(at)||!world.isChunkLoaded(at)||!soil(world.getBlockState(at)))return false;
        for(int u=-margin;u<=margin;u++)for(int v=-margin;v<=margin;v++){
            if(u*u+v*v>margin*margin)continue;
            var near=ground(world,at.getX()+u,at.getZ()+v);
            if(near==null||!soil(world.getBlockState(near))||!clear(world.getBlockState(near.up())))return false;
        }
        var pos=new BlockPos.Mutable();
        boolean[] valid={true};
        model.forEach((u,y,v,id)->{
            if(!valid[0])return;
            pos.set(at.getX()+Plan.rx(u,v,tree.turn()),at.getY()+y,at.getZ()+Plan.rz(u,v,tree.turn()));
            if(!world.isInBuildLimit(pos)||!world.isChunkLoaded(pos)){valid[0]=false;return;}
            var state=world.getBlockState(pos);
            if(y==0?!soil(state):!clear(state))valid[0]=false;
        });
        return valid[0];
    }
}
