package ru.gorod;

import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Real, temporary scaffolding. Never replace a project block or a neighbour.
 * Suppress placement physics for the duration of a deck's assembly/removal. */
final class WorkSite {
    private static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE|Block.SKIP_DROPS|Block.SKIP_BLOCK_ADDED_CALLBACK;
    private static final BlockState POST=Blocks.SCAFFOLDING.getDefaultState().with(ScaffoldingBlock.DISTANCE,0).with(ScaffoldingBlock.BOTTOM,false);
    private static final BlockState WALK=POST.with(ScaffoldingBlock.DISTANCE,1).with(ScaffoldingBlock.BOTTOM,true);
    private record Piece(BlockPos pos,int height,BlockState scaffold,BlockState prior){}
    private final ServerWorld world;
    private final List<Piece> pieces=new ArrayList<>();
    private int count;
    WorkSite(ServerWorld world,BlockPos origin,int r,List<Plan.Run> runs,long[] occupied,int clearance){
        this.world=world;
        var reserved=new HashSet<Long>();
        for(long point:occupied)if(BlockPos.unpackLongY(point)>origin.getY())reserved.add(point);
        var cells=new Rig(runs).cells;
        var blocked=new HashSet<Long>();
        for(var b:cells){
            var at=origin.add(Plan.rx(b.x(),b.z(),r),b.y(),Plan.rz(b.x(),b.z(),r));
            long column=at.withY(0).asLong();
            if(blocked.contains(column))continue;
            if(reserved.contains(at.asLong())||!world.isChunkLoaded(at)||!world.isInBuildLimit(at)||!world.getWorldBorder().contains(at)||
                !world.getBlockState(at).isAir()||b.y()==1&&world.getBlockState(at.down()).isAir()){
                blocked.add(column);continue;
            }
            for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++){
                BlockPos near=at.add(u,0,v);
                if(!world.isChunkLoaded(near)||!world.getBlockState(near).isAir()&&!world.getBlockState(near).isReplaceable())
                    blocked.add(column);
            }
        }
        for(var b:cells){
            var at=origin.add(Plan.rx(b.x(),b.z(),r),b.y(),Plan.rz(b.x(),b.z(),r));
            if(blocked.contains(at.withY(0).asLong()))continue;
            BlockState prior=world.getBlockState(at);
            if(prior.isAir())pieces.add(new Piece(at,b.y(),b.deck()?WALK:POST,prior));
        }
    }
    private final java.util.BitSet placed=new java.util.BitSet();
    void show(float h){
        while(count<pieces.size()&&pieces.get(count).height<=h){
            Piece b=pieces.get(count);
            if(world.isChunkLoaded(b.pos)&&world.getBlockState(b.pos)==b.prior&&world.setBlockState(b.pos,b.scaffold,FLAGS))placed.set(count);
            count++;
        }
        while(count>0&&pieces.get(count-1).height>h){
            Piece b=pieces.get(--count);
            if(placed.get(count)&&world.getBlockState(b.pos).isOf(Blocks.SCAFFOLDING))
                world.setBlockState(b.pos,b.prior,FLAGS);
            placed.clear(count);
        }
    }
}