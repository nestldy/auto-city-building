package ru.gorod;

import java.util.*;
import it.unimi.dsi.fastutil.shorts.ShortList;
import net.minecraft.block.Blocks;
import net.minecraft.registry.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import net.minecraft.world.chunk.*;
import net.minecraft.world.dimension.*;
import net.minecraft.world.gen.chunk.*;

/** Extend shallow superflat worlds by complete sections. Neither the saved flat
 * preset nor any surface, player, entity or project coordinate is rewritten. */
public final class DeepFlat {
    public static final RegistryKey<DimensionType> TYPE=RegistryKey.of(RegistryKeys.DIMENSION_TYPE,Identifier.of("gorod","deep_flat"));

    public static DimensionOptions extend(MinecraftServer server,RegistryKey<World> key,DimensionOptions src){
        if(!key.equals(World.OVERWORLD)||!src.dimensionTypeEntry().matchesKey(DimensionTypes.OVERWORLD)
            ||!(src.chunkGenerator() instanceof FlatChunkGenerator flat))return src;
        var normal=src.dimensionTypeEntry().value();
        if(normal.minY()!=-64||normal.height()!=384)return src;
        var cfg=flat.getConfig();
        var original=cfg.getLayers();
        int n=original.stream().mapToInt(FlatChunkGeneratorLayer::getThickness).sum();
        if(n<1||n>=20||original.stream().noneMatch(l->l.getThickness()>0&&l.getBlockState().isSolidBlock(net.minecraft.world.EmptyBlockView.INSTANCE,net.minecraft.util.math.BlockPos.ORIGIN)))return src;
        var type=server.getRegistryManager().getOrThrow(RegistryKeys.DIMENSION_TYPE).getOptional(TYPE);
        if(type.isEmpty()||type.get().value().minY()!=-96||type.get().value().height()!=416)return src;
        var layers=new ArrayList<FlatChunkGeneratorLayer>();
        layers.add(new FlatChunkGeneratorLayer(1,Blocks.BEDROCK));
        layers.add(new FlatChunkGeneratorLayer(31,Blocks.STONE));
        for(var l:original){
            if(l==original.getFirst()&&l.getBlockState().isOf(Blocks.BEDROCK)&&n>l.getThickness()&&l.getThickness()==1)
                layers.add(new FlatChunkGeneratorLayer(l.getThickness(),Blocks.STONE));
            else layers.add(l);
        }
        var copy=cfg.with(layers,cfg.getStructureOverrides(),cfg.getBiome());
        return new DimensionOptions(type.get(),new FlatChunkGenerator(copy));
    }

    /** fromNbt already reads absolute section coordinates. Rebase only the
     * arrays indexed relative to the old floor and let vanilla relight. */
    public static SerializedChunk extendChunk(ServerWorld world,SerializedChunk c){
        if(c==null||!c.chunkStatus().isAtLeast(ChunkStatus.NOISE)||c.belowZeroRetrogen()!=null||
            !(world.getChunkManager().getChunkGenerator() instanceof FlatChunkGenerator flat))return c;
        var sections=new ArrayList<SerializedChunk.SectionData>();
        for(var d:c.sectionData())if(d.y() < -4&&d.chunkSection()!=null&&!d.chunkSection().isEmpty())return c;
        var biome=flat.getConfig().getBiome();
        var bottom=flat.getConfig().getLayers();
        int replace=bottom.size()>=3&&bottom.get(2).getBlockState().isOf(Blocks.STONE)?1:0;
        var stone=Blocks.STONE.getDefaultState();
        for(int y=-6;y<=-5;y++){
            var section=new ChunkSection(c.containerFactory());
            section.populateBiomes((x,b,z,climate)->biome,null,0,y*4,0);
            var blocks=section.getBlockStateContainer();
            for(int i=0;i<16;i++){
                var fill=y==-6&&i==0?Blocks.BEDROCK.getDefaultState():stone;
                for(int x=0;x<16;x++)for(int z=0;z<16;z++)blocks.swapUnsafe(x,i,z,fill);
            }
            section.calculateCounts();
            sections.add(new SerializedChunk.SectionData(y,section,null,null));
        }
        for(var d:c.sectionData()){
            var old=d.chunkSection();
            if(d.y()< -4||old==null)continue;
            if(d.y()==-4)for(int i=0;i<replace;i++)for(int x=0;x<16;x++)for(int z=0;z<16;z++)
                if(old.getBlockState(x,i,z).isOf(Blocks.BEDROCK))old.setBlockState(x,i,z,stone,false);
            sections.add(new SerializedChunk.SectionData(d.y(),old,null,null));
        }
        var post=new ShortList[26];
        System.arraycopy(c.postProcessingSections(),0,post,2,Math.min(24,c.postProcessingSections().length));
        var mask=c.carvingMask();
        if(mask!=null&&mask.length>0){
            var padded=new long[mask.length+128];
            System.arraycopy(mask,0,padded,128,mask.length);mask=padded;
        }
        return new SerializedChunk(c.containerFactory(),c.chunkPos(),-6,c.lastUpdateTime(),c.inhabitedTime(),
            c.chunkStatus(),c.blendingData(),c.belowZeroRetrogen(),c.upgradeData(),mask,Map.of(),c.packedTicks(),
            post,false,sections,c.entities(),c.blockEntities(),c.structureData());
    }
}
