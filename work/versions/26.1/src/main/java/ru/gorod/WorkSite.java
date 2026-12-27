package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ScaffoldingBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.List;
import java.util.ArrayList;

/** Real, temporary scaffolding. Never replace a project block or a neighbour.
 * Suppress placement physics for the duration of a deck's assembly/removal. */
final class WorkSite {
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS|Block.UPDATE_SKIP_ON_PLACE;
    private static final BlockState POST=Blocks.SCAFFOLDING.defaultBlockState().setValue(ScaffoldingBlock.DISTANCE,0).setValue(ScaffoldingBlock.BOTTOM,false);
    private static final BlockState WALK=POST.setValue(ScaffoldingBlock.DISTANCE,1).setValue(ScaffoldingBlock.BOTTOM,true);
    private record Piece(BlockPos pos,int height,BlockState scaffold,BlockState prior){}
    private final ServerLevel world;
    private final List<Piece> pieces=new ArrayList<>();
    private int count;
    WorkSite(ServerLevel world,BlockPos origin,int r,List<Plan.Run> runs,long[] occupied,int clearance){
        this.world=world;
        var reserved=new HashSet<Long>();
        for(long point:occupied)if(BlockPos.getY(point)>origin.getY())reserved.add(point);
        var cells=new Rig(runs).cells;
        var blocked=new HashSet<Long>();
        for(var b:cells){
            var at=origin.offset(Plan.rx(b.x(),b.z(),r),b.y(),Plan.rz(b.x(),b.z(),r));
            long column=at.atY(0).asLong();
            if(blocked.contains(column))continue;
            if(reserved.contains(at.asLong())||!world.hasChunkAt(at)||!world.isInWorldBounds(at)||!world.getWorldBorder().isWithinBounds(at)||
                !world.getBlockState(at).isAir()||b.y()==1&&world.getBlockState(at.below()).isAir()){
                blocked.add(column);continue;
            }
            for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++){
                BlockPos near=at.offset(u,0,v);
                if(!world.hasChunkAt(near)||!world.getBlockState(near).isAir()&&!world.getBlockState(near).canBeReplaced())
                    blocked.add(column);
            }
        }
        for(var b:cells){
            var at=origin.offset(Plan.rx(b.x(),b.z(),r),b.y(),Plan.rz(b.x(),b.z(),r));
            if(blocked.contains(at.atY(0).asLong()))continue;
            BlockState prior=world.getBlockState(at);
            if(prior.isAir())pieces.add(new Piece(at,b.y(),b.deck()?WALK:POST,prior));
        }
    }
    private final java.util.BitSet placed=new java.util.BitSet();
    void show(float h){
        while(count<pieces.size()&&pieces.get(count).height<=h){
            Piece b=pieces.get(count);
            if(world.hasChunkAt(b.pos)&&world.getBlockState(b.pos)==b.prior&&world.setBlock(b.pos,b.scaffold,FLAGS))placed.set(count);
            count++;
        }
        while(count>0&&pieces.get(count-1).height>h){
            Piece b=pieces.get(--count);
            if(placed.get(count)&&world.getBlockState(b.pos).is(Blocks.SCAFFOLDING))
                world.setBlock(b.pos,b.prior,FLAGS);
            placed.clear(count);
        }
    }
}