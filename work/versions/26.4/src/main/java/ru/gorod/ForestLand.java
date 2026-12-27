package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Both ends of the connection check the same actual tree volume and root support. */
final class ForestLand {
    private final Level world;
    private final BlockPos origin;
    private final int margin;
    ForestLand(Level world,BlockPos origin,int margin){
        this.world=world;this.origin=origin;this.margin=margin;
    }
    static boolean clear(BlockState b){
        return b.isAir()||b.is(Blocks.SHORT_GRASS)||b.is(Blocks.FERN)||b.is(Blocks.SNOW)
               ||b.is(Blocks.DEAD_BUSH)||b.is(Blocks.SHORT_DRY_GRASS)||b.is(Blocks.TALL_GRASS)||b.is(Blocks.LARGE_FERN);
    }
    static boolean soil(BlockState b){
        return b.is(Blocks.GRASS_BLOCK)||b.is(Blocks.DIRT)||b.is(Blocks.MOSS_BLOCK)||b.is(Blocks.PODZOL)
            ||b.is(Blocks.COARSE_DIRT)||b.is(Blocks.ROOTED_DIRT)||b.is(Blocks.MYCELIUM)||b.is(Blocks.MUD)
            ||b.is(Blocks.SAND)||b.is(Blocks.RED_SAND)||b.is(Blocks.SNOW_BLOCK);
    }
    // Never request a new chunk to resolve a brush stroke.
    static BlockPos ground(Level world,int x,int z){
        if(!world.hasChunk(x>>4,z>>4))return null;
        int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        if(!world.isInsideBuildHeight(y))return null;
        BlockPos at=new BlockPos(x,y,z);
        for(int i=0;i<3&&clear(world.getBlockState(at));i++)at=at.below();
        return at;
    }
    boolean fits(Woodland.Tree tree,Plan model){
        var c=tree.base();
        BlockPos at=origin.offset(c.x(),c.y(),c.z());
        if(!world.isInWorldBounds(at)||!world.hasChunkAt(at)||!soil(world.getBlockState(at)))return false;
        for(int u=-margin;u<=margin;u++)for(int v=-margin;v<=margin;v++){
            if(u*u+v*v>margin*margin)continue;
            var near=ground(world,at.getX()+u,at.getZ()+v);
            if(near==null||!soil(world.getBlockState(near))||!clear(world.getBlockState(near.above())))return false;
        }
        var pos=new BlockPos.MutableBlockPos();
        boolean[] valid={true};
        model.forEach((u,y,v,id)->{
            if(!valid[0])return;
            pos.set(at.getX()+Plan.rx(u,v,tree.turn()),at.getY()+y,at.getZ()+Plan.rz(u,v,tree.turn()));
            if(!world.isInWorldBounds(pos)||!world.hasChunkAt(pos)){valid[0]=false;return;}
            var state=world.getBlockState(pos);
            if(y==0?!soil(state):!clear(state))valid[0]=false;
        });
        return valid[0];
    }
}
