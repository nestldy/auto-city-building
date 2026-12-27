package ru.gorod;
import net.minecraft.resources.Identifier;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import ru.gorod.Gorod.Build;

/** Legacy lots can be enrolled without guessing their original random seed.
 * Read a bounded box on the server. No terrain is written during enrolment. */
final class Regions {
    static String name(BlockState state){
        String text=BlockStateParser.serialize(state);
        return text.startsWith("minecraft:")?text.substring(10):text;
    }
    static boolean eligible(BlockState state,int level){
        if(state.isAir()||state.hasBlockEntity()||!state.getFluidState().isEmpty())return false;
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(!id.getNamespace().equals("minecraft"))return false;
        String t=id.getPath();
        if(level==0&&t.equals("stone"))return false;
        return Materials.allowed(t)||t.endsWith("_wall")||t.endsWith("_slab")||t.endsWith("_stairs")||
            t.endsWith("_fence")||t.endsWith("_fence_gate")||t.endsWith("_door")||t.endsWith("_trapdoor")||
            t.endsWith("_pane")||t.endsWith("_leaves")||t.endsWith("_carpet")||t.endsWith("_froglight")||
            t.endsWith("_pressure_plate")||t.endsWith("_tulip")||switch(t){
                case "moss_block","iron_bars","ladder","lantern","soul_lantern","scaffolding","lightning_rod",
                     "end_rod","chain","iron_chain","melon","allium","bookshelf","water_cauldron","cauldron",
                     "azalea","flowering_azalea","poppy","dandelion","blue_orchid","oxeye_daisy"->true;
                default->false;
            };
    }
    static Build capture(ServerPlayer player,BlockPos a,BlockPos b){
        var world=player.level();
        if(!player.blockPosition().closerThan(a,512)||!player.blockPosition().closerThan(b,156)
                ||!world.isInWorldBounds(a)||!world.isInWorldBounds(b)||!world.getWorldBorder().isWithinBounds(a)||!world.getWorldBorder().isWithinBounds(b))
            throw new IllegalArgumentException("Оба угла должны быть рядом и в пределах мира.");
        int w=Math.abs(a.getX()-b.getX())+1,d=Math.abs(a.getZ()-b.getZ())+1,h=Math.abs(a.getY()-b.getY())+1;
        if(w>360||d>360||h>350||w*d>70000)throw new IllegalArgumentException("Выдели участок поменьше.");
        var site=new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ()));
        for(int x=site.getX()>>4;x<=(site.getX()+w-1)>>4;x++)
            for(int z=site.getZ()>>4;z<=(site.getZ()+d-1)>>4;z++)
                if(!world.hasChunkAt(new BlockPos(x*16,site.getY(),z*16)))throw new IllegalArgumentException("Часть участка ещё не загружена.");
        var symbols=new IdentityHashMap<BlockState,String>();
        Plan area=new Plan();
        int gray=0,stripes=0,empty=0;
        int layers=h==1?Math.min(world.getMaxY()-site.getY()+1,350):h;
        for(int y=0;y<layers;y++){
            if((long)(y+1)*w*d>5000000L)throw new IllegalArgumentException("Слишком большой объём. Сократи выделение.");
            int old=area.size();
            for(int z=0;z<d;z++)for(int x=0;x<w;x++){
                var state=world.getBlockState(site.offset(x,y,z));
                if(!eligible(state,y))continue;
                area.set(x,y,z,symbols.computeIfAbsent(state,Regions::name));
                if(y==0){
                    if(state.is(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("gray_concrete"))))gray++;
                    if(state.is(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_concrete")))||state.is(BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("yellow_concrete"))))stripes++;
                }
                if(area.size()>260000)throw new IllegalArgumentException("Больше 260 000 блоков. Сократи выделение.");
            }
            empty=old==area.size()?empty+1:0;
            if(h==1&&empty>=3)break;
        }
        if(area.size()==0)throw new IllegalArgumentException("Не нашёл строительных блоков между углами.");
        Settings cfg=Catalog.fresh(gray>20&&stripes>=3&&area.maxY()<13?1:0,1);
        cfg.speed=3;cfg.paveGap=0;cfg.scaffold=cfg.safety=cfg.machines=false;
        var data=new Build(player,area,new Request(false,site,0,cfg),Map.of());
        data.imported=true;data.steps=data.pos.length;
        data.sources=new HashMap<>();
        for(int i=0;i<data.steps;i++){
            long key=data.pos[i];
            data.before[i]=data.after[i];
            data.sources.put(key,BlockPos.getY(key)==site.getY()?Blocks.GRASS_BLOCK.defaultBlockState():Blocks.AIR.defaultBlockState());
        }
        return data;
    }
    static Plan plan(Build b,boolean animation){
        var plan=new Plan();var names=new IdentityHashMap<BlockState,String>();
        for(int i=0;i<b.pos.length;i++){
            if(!animation&&!b.present(i))continue;
            var at=BlockPos.of(b.pos[i]);
            int u=at.getX()-b.site.getX(),v=at.getZ()-b.site.getZ();
            String block=b.after[i].isAir()?"cave_air":names.computeIfAbsent(b.after[i],Regions::name);
            plan.set(Plan.rx(u,v,-b.turn),at.getY()-b.y0,Plan.rz(u,v,-b.turn),block);
        }
        return plan;
    }
    static void protect(Plan p,Build b,Set<Long> columns){
        p.forEach((x,y,z,block)->{
            long col=AutoWalk.at(b.site,b.turn,x,z).atY(0).asLong();
            if(columns.contains(col))p.set(x,y,z,"air");
        });
        StreetLights.prune(p);
    }
    static void send(ServerPlayer player,Build b){
        int[] body=new int[RegionPiece.LIMIT];int part=0,count=0;
        for(int i=0;i<b.pos.length;i++){
            if(!b.present(i))continue;
            int x=BlockPos.getX(b.pos[i])-b.site.getX();
            int y=BlockPos.getY(b.pos[i])-b.y0;
            int z=BlockPos.getZ(b.pos[i])-b.site.getZ();
            body[count++]=((x+512)<<20)|((z+512)<<10)|(y+512);
            body[count++]=Block.getId(b.after[i]);
            if(count==body.length){
                ServerPlayNetworking.send(player,new RegionPiece(b.id,part++,body));
                body=new int[RegionPiece.LIMIT];count=0;
            }
        }
        if(count>0)ServerPlayNetworking.send(player,new RegionPiece(b.id,part,Arrays.copyOf(body,count)));
    }
}