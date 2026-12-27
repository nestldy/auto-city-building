package ru.gorod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;

import java.util.*;
import it.unimi.dsi.fastutil.shorts.ShortList;

/** Extend shallow superflat worlds by complete sections. Neither the saved flat
 * preset nor any surface, player, entity or project coordinate is rewritten. */
public final class DeepFlat {
    public static final ResourceKey<DimensionType> TYPE=ResourceKey.create(Registries.DIMENSION_TYPE,Identifier.fromNamespaceAndPath("gorod","deep_flat"));

    public static LevelStem extend(MinecraftServer server,ResourceKey<Level> key,LevelStem src){
        if(!key.equals(Level.OVERWORLD)||!src.type().is(BuiltinDimensionTypes.OVERWORLD)
            ||!(src.generator() instanceof FlatLevelSource flat))return src;
        var normal=src.type().value();
        if(normal.minY()!=-64||normal.height()!=384)return src;
        var cfg=flat.settings();
        var original=cfg.getLayersInfo();
        int n=original.stream().mapToInt(FlatLayerInfo::getHeight).sum();
        if(n<1||n>=20||original.stream().noneMatch(l->l.getHeight()>0&&l.getBlockState().isRedstoneConductor(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,net.minecraft.core.BlockPos.ZERO)))return src;
        var type=server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).get(TYPE);
        if(type.isEmpty()||type.get().value().minY()!=-96||type.get().value().height()!=416)return src;
        var layers=new ArrayList<FlatLayerInfo>();
        layers.add(new FlatLayerInfo(1,Blocks.BEDROCK));
        layers.add(new FlatLayerInfo(31,Blocks.STONE));
        for(var l:original){
            if(l==original.getFirst()&&l.getBlockState().is(Blocks.BEDROCK)&&n>l.getHeight()&&l.getHeight()==1)
                layers.add(new FlatLayerInfo(l.getHeight(),Blocks.STONE));
            else layers.add(l);
        }
        var copy=cfg.withBiomeAndLayers(layers,cfg.structureOverrides(),cfg.getBiome());
        return new LevelStem(type.get(),new FlatLevelSource(copy));
    }

    /** fromNbt already reads absolute section coordinates. Rebase only the
     * arrays indexed relative to the old floor and let vanilla relight. */
    public static SerializableChunkData extendChunk(ServerLevel world,SerializableChunkData c){
        if(c==null||!c.chunkStatus().isOrAfter(ChunkStatus.NOISE)||c.belowZeroRetrogen()!=null||
            !(world.getChunkSource().getGenerator() instanceof FlatLevelSource flat))return c;
        var sections=new ArrayList<SerializableChunkData.SectionData>();
        for(var d:c.sectionData())if(d.y() < -4&&d.chunkSection()!=null&&!d.chunkSection().hasOnlyAir())return c;
        var biome=flat.settings().getBiome();
        var bottom=flat.settings().getLayersInfo();
        int replace=bottom.size()>=3&&bottom.get(2).getBlockState().is(Blocks.STONE)?1:0;
        var stone=Blocks.STONE.defaultBlockState();
        for(int y=-6;y<=-5;y++){
            var section=new LevelChunkSection(c.containerFactory());
            section.fillBiomesFromNoise((x,b,z,climate)->biome,null,0,y*4,0);
            var blocks=section.getStates();
            for(int i=0;i<16;i++){
                var fill=y==-6&&i==0?Blocks.BEDROCK.defaultBlockState():stone;
                for(int x=0;x<16;x++)for(int z=0;z<16;z++)blocks.getAndSetUnchecked(x,i,z,fill);
            }
            section.recalcBlockCounts();
            sections.add(new SerializableChunkData.SectionData(y,section,null,null));
        }
        for(var d:c.sectionData()){
            var old=d.chunkSection();
            if(d.y()< -4||old==null)continue;
            if(d.y()==-4)for(int i=0;i<replace;i++)for(int x=0;x<16;x++)for(int z=0;z<16;z++)
                if(old.getBlockState(x,i,z).is(Blocks.BEDROCK))old.setBlockState(x,i,z,stone,false);
            sections.add(new SerializableChunkData.SectionData(d.y(),old,null,null));
        }
        var post=new ShortList[26];
        System.arraycopy(c.postProcessingSections(),0,post,2,Math.min(24,c.postProcessingSections().length));
        var mask=c.carvingMask();
        if(mask!=null&&mask.length>0){
            var padded=new long[mask.length+128];
            System.arraycopy(mask,0,padded,128,mask.length);mask=padded;
        }
        return new SerializableChunkData(c.containerFactory(),c.chunkPos(),-6,c.lastUpdateTime(),c.inhabitedTime(),
            c.chunkStatus(),c.blendingData(),c.belowZeroRetrogen(),c.upgradeData(),mask,Map.of(),c.packedTicks(),
            post,false,sections,c.entities(),c.blockEntities(),c.structureData());
    }
}
