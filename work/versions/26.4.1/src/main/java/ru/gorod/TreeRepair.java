package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Restore only missing air voxels of the old, compact, standard roadside crowns. */
final class TreeRepair {
    // Older road edits occasionally hollowed out the compact crown: the
    // vertical column was cleared up to y=6, leaving the ring and top.
    static void orphan(Redevelop edit,BlockPos base){
        if(!edit.name(base).equals("moss_block"))return;
        for(int y=1;y<=6;y++)if(!edit.world.getBlockState(base.above(y)).isAir())return;
        String leaf=edit.name(base.east().above(5));
        if(!leaf.endsWith("_leaves"))return;
        String species=leaf.substring(0,leaf.length()-7);
        if(!java.util.Set.of("oak","birch","spruce","cherry").contains(species))return;
        for(int h=5;h>=4;h--){
            var expected=new Plan();
            Streets.streetTree(expected,species,h);
            var parts=new java.util.ArrayList<BlockPos>();
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)for(int y=2;y<=h+3;y++){
                if(!expected.get(x,y,z).contains("_leaves"))continue;
                var at=base.offset(x,y,z);
                if(edit.name(at).equals(leaf)&&edit.world.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT))
                    parts.add(at);
            }
            // Require all four diagonal corners and avoid touching a nearby tree.
            if(parts.size()<12)continue;
            boolean ring=true;
            for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})if(!parts.contains(base.offset(x,h,z)))ring=false;
            if(!ring)continue;
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)
                if(edit.name(base.offset(x,3,z)).endsWith("_log"))return;
            parts.forEach(edit::clear);
            return;
        }
    }

    static Plan crowns(ServerLevel world,BlockPos origin){
        var plan=new Plan();
        int ox=origin.getX(),oy=origin.getY(),oz=origin.getZ(),range=64;
        for(int cx=(ox-range)>>4;cx<=(ox+range)>>4;cx++)for(int cz=(oz-range)>>4;cz<=(oz+range)>>4;cz++){
            var chunk=world.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null)continue;
            var sections=chunk.getSections();
            for(int i=0;i<sections.length;i++){
                var section=sections[i];int sy=chunk.getSectionYFromSectionIndex(i)*16;
                if(sy>oy+range||sy+15<oy-range||section.hasOnlyAir()||!section.maybeHas(b->b.is(Blocks.BIRCH_LOG)||
                    b.is(Blocks.OAK_LOG)||b.is(Blocks.SPRUCE_LOG)||b.is(Blocks.CHERRY_LOG)))continue;
                for(int y=0;y<16;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                    var b=section.getBlockState(x,y,z);
                    if(!b.is(Blocks.BIRCH_LOG)&&!b.is(Blocks.OAK_LOG)&&!b.is(Blocks.SPRUCE_LOG)&&!b.is(Blocks.CHERRY_LOG))continue;
                    var base=new BlockPos((cx<<4)+x,sy+y-1,(cz<<4)+z);
                    if(!base.closerThan(origin,range)||!RoadCut.walk(LampRepair.kind(world,base)))continue;
                    String log=LampRepair.kind(world,base.above());
                    if(!log.endsWith("_log"))continue;
                    String species=log.substring(0,log.length()-4);
                    int n=1;while(n<=6&&LampRepair.kind(world,base.above(n+1)).equals(log))n++;
                    if(n<4||n>5)continue;
                    boolean near=false;
                    for(int dir=0;dir<4;dir++)for(int step=1;step<=5;step++){
                        var a=base.offset(Plan.rx(0,step,dir),0,Plan.rz(0,step,dir));
                        if(LampRepair.kind(world,a).equals("gray_concrete"))near=true;
                    }
                    if(!near)continue;
                    int count=0;
                    for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++)for(int j=n-1;j<=n+2;j++){
                        var at=base.offset(u,j,v);
                        if(LampRepair.kind(world,at).equals(species+"_leaves")&&
                           world.getBlockState(at).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT))count++;
                    }
                    if(count<4)continue;
                    var tree=new Plan();Streets.streetTree(tree,species,n);
                    tree.forEach((u,j,v,id)->{
                        if(!id.contains("_leaves"))return;
                        var at=base.offset(u,j,v);
                        if(world.hasChunkAt(at)&&world.isInWorldBounds(at)&&world.getBlockState(at).isAir())
                            plan.set(at.getX()-ox,at.getY()-oy,at.getZ()-oz,id);
                    });
                }
            }
        }
        return plan;
    }
}
