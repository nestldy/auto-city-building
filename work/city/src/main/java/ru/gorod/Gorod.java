package ru.gorod;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerConfigEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Gorod implements ModInitializer {
    static final Logger LOG=LoggerFactory.getLogger("gorod");
    private static Build active;
    public void onInitialize(){
        PayloadTypeRegistry.playS2C().register(Request.ID,Request.CODEC);
        PayloadTypeRegistry.playS2C().register(HistoryPage.ID,HistoryPage.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionPiece.ID,RegionPiece.CODEC);
        PayloadTypeRegistry.playS2C().register(PlantPacket.ID,PlantPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.ID,(packet,ctx)->request(ctx.player(),packet));
        ServerTickEvents.END_SERVER_TICK.register(Gorod::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            if(active!=null)active.rollbackPartial();
            active=null;CityLog.closeAll();
        });
    }
    static void message(ServerPlayerEntity player,String message){
        if(player!=null)player.sendMessage(Text.literal("§bГород  §f"+message),false);
    }
    private static void request(ServerPlayerEntity player,Request packet){
        ServerWorld world=player.getEntityWorld();
        MinecraftServer server=world.getServer();
        if(!player.isCreative() || !(server.isHost(new PlayerConfigEntry(player.getGameProfile())) || player.isCreativeLevelTwoOp())){
            message(player,"Нужен творческий режим и права владельца мира или оператора.");return;
        }
        if(active!=null&&packet.undo()&&!active.undo&&active.owner.equals(player.getUuid())){
            active.cancelled=true;
            message(player,"Останавливаю стройку и возвращаю участок.");return;
        }
        if(active!=null){message(player,"Дождись завершения текущего проекта.");return;}
        try{
            CityLog log=CityLog.of(player);
            if(packet.action()==Request.CAPTURED)return;
            if(packet.action()==Request.CAPS||packet.action()==Request.TREES){
                boolean trees=packet.action()==Request.TREES;
                BlockPos origin=player.getBlockPos();
                Plan work=trees?TreeRepair.crowns(world,origin):LampRepair.caps(world,origin);
                if(work.size()==0){message(player,trees?"В радиусе 64 блоков нет подходящих повреждённых крон.":"В радиусе 96 блоков нет открытых дорожных ламп со свободным верхом.");return;}
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                active=new Build(player,work,new Request(false,origin,0,quick,true),Map.of());
                message(player,(trees?"Восстанавливаю кроны. Блоков — ":"Устанавливаю плиты над лампами. Найдено — ")+work.size()+".");return;
            }
            if(packet.action()==Request.LIST){
                ServerPlayNetworking.send(player,HistoryPage.of(log,packet.rotation(),packet.target()));return;
            }
            if(packet.undo()||packet.action()==Request.REDO){
                boolean redo=!packet.undo();var item=log.latest(redo);
                if(item==null){message(player,redo?"Нечего возвращать в этом измерении.":"История в этом измерении пуста.");return;}
                var b=log.load(item);
                if(!b.loaded()||!player.getBlockPos().isWithinDistance(b.site,512)){
                    message(player,"Подойди к участку «"+item.title()+"» около "+b.site.toShortString()+".");return;
                }
                if(redo)b.resumeMotion();
                b.undo=!redo;b.redo=redo;b.restored=0;b.cancelled=false;b.check=b.time=0;
                b.steps=redo?0:b.pos.length;
                active=b;message(player,redo?"Проверяю место для возврата постройки…":"Отменяю последнюю постройку…");return;
            }
            if(packet.action()==Request.OPEN||packet.action()==Request.SELECT){
                Build found;
                if(packet.action()==Request.OPEN){
                    if(!player.getBlockPos().isWithinDistance(packet.origin(),156.0)||!world.isChunkLoaded(packet.origin())){
                        message(player,"Подойди ближе к постройке.");return;
                    }
                    found=log.at(packet.origin());
                }else found=log.active(packet.target());
                if(found==null){
                    message(player,"Нет записи об объекте. Для старых построек выбери два угла через /gorod import.");return;
                }
                if(!player.getBlockPos().isWithinDistance(found.site,512.0)){
                    message(player,"Подойди к постройке около "+found.site.toShortString()+".");return;
                }
                openEditor(player,found);return;
            }
            if(packet.action()==Request.IMPORT){
                Build imported=Regions.capture(player,packet.origin(),BlockPos.fromLong(packet.target()));
                log.commit(imported,false);
                message(player,"Участок добавлен в историю. Блоков — "+imported.pos.length+".");
                openEditor(player,imported);return;
            }
            if(!player.getBlockPos().isWithinDistance(packet.origin(),packet.action()==Request.UPDATE?512:156)){
                message(player,"Подойди ближе к участку.");return;
            }
            if(packet.action()==Request.PARKING){
                if(!world.isChunkLoaded(packet.origin()))return;
                Build parking=log.at(packet.origin());
                if(parking==null||parking.imported||parking.paving){
                    message(player,"Наведи прицел на асфальт внутри парковки из истории.");return;
                }
                var layout=Projects.generate(parking.street.copy());
                var patch=new Plan();
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                var req=new Request(false,parking.site,parking.turn,quick,true);
                Map<Long,BlockState> edits=new HashMap<>();
                var survey=new Redevelop(world,req,patch,edits);
                var exits=new Driveways(world,patch,parking.site,parking.turn,survey);
                var aim=packet.origin();
                var sorted=new java.util.ArrayList<>(layout.gates);
                sorted.sort(java.util.Comparator.comparingDouble(g->AutoWalk.at(parking.site,parking.turn,g.x(),g.z()).getSquaredDistance(aim)));
                for(var gate:sorted){
                    var at=AutoWalk.at(parking.site,parking.turn,gate.x(),gate.z());
                    if(!player.getBlockPos().isWithinDistance(at,156)||!world.isChunkLoaded(at))continue;
                    if(!LampRepair.kind(world,at).equals(gate.asphalt()))continue;
                    if(exits.link(gate))break;
                }
                if(patch.size()==0){message(player,"Нужен свободный проезд от края стоянки до улицы на одной высоте, до 24 блоков.");return;}
                LampRepair.cut(world,req,patch,edits);
                active=new Build(player,patch,req,edits);
                message(player,"Соединяю парковку с улицей. Доступна отмена.");return;
            }
            if(packet.action()==Request.CONNECT){
                var patch=RoadLinks.repair(world,packet.origin());
                if(patch==null){message(player,"Наведи прицел на разрыв между дорогами. Проверь высоту и ширину проезда.");return;}
                var road=patch.branch();var join=patch.link();var plan=patch.plan();
                var req=new Request(false,packet.origin(),0,road,true);
                Map<Long,BlockState> edits=new HashMap<>();
                if(join!=null)RoadLinks.permit(world,req.origin(),0,plan,road,join,edits);
                new Redevelop(world,req,plan,edits).survey();
                LampRepair.cut(world,req,plan,edits);
                active=new Build(player,plan,req,edits);
                message(player,"Соединяю выезд с дорогой. Доступна отмена.");return;
            }
            if(packet.action()==Request.LIGHTS){
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                var clean=new Request(false,packet.origin(),0,quick,true);
                Map<Long,BlockState> old=new HashMap<>();
                var work=new Plan();
                if(!LampRepair.loose(world,clean,work,old,packet.origin(),true)){
                    message(player,"Наведи прицел на висящий светильник без опоры.");return;
                }
                active=new Build(player,work,clean,old);
                message(player,"Убираю остатки фонаря. Доступна отмена.");return;
            }
            Settings s=packet.settings();
            if(packet.action()==Request.AREA&&(!packet.repair()||packet.rotation()!=0||s.mode!=1||s.bend!=4||s.edits.length>0))return;
            Build base=null;
            if(packet.action()==Request.UPDATE){
                base=log.active(packet.target());
                if(base==null||!base.site.equals(packet.origin())||base.turn!=packet.rotation()||packet.repair()||base.street.mode!=s.mode||s.mode!=0&&s.mode!=2&&s.mode!=3&&Catalog.current(base.street)!=Catalog.current(s))
                    throw new IllegalArgumentException("Заново выбери постройку командой /gorod edit.");
            }
            if(packet.action()==Request.BUILD&&!packet.repair()&&s.mode==1&&!s.special()){
                BlockPos snap=new StreetJoin(world,packet.origin(),packet.rotation()).snap(s);
                if(!snap.equals(packet.origin()))packet=new Request(false,snap,packet.rotation(),s);
            }
            Materials.validate(s);
            if(packet.repair())s.speed=3;
            boolean imported=base!=null&&base.imported;
            Plan plan;
            if(imported){
                int[] changes=s.edits;s=base.street.copy();s.edits=changes;
                packet=new Request(false,base.site,base.turn,s,false,Request.UPDATE,base.id);
                plan=Regions.plan(base,false);Parts.apply(plan,s);
                if(plan.size()==0)throw new IllegalArgumentException("Пустую постройку сохранить нельзя.");
            }else plan=packet.repair()?new Plan():Projects.generate(s);
            Map<Long,BlockState> joins=packet.repair()||imported?new HashMap<>():joinStreets(world,log,packet,plan);
            if(s.bridge()&&!packet.repair()&&!imported)BridgeSite.prepare(world,log,packet,plan,joins);
            if(!packet.repair()&&!imported&&s.mode==5){
                var site=packet.origin();int r=packet.rotation();
                plan.forEach((x,y,z,id)->{
                    if(y!=0)return;
                    var at=AutoWalk.at(site,r,x,z);
                    if(RoadCut.walk(LampRepair.kind(world,at)))joins.put(at.asLong(),world.getBlockState(at));
                });
            }
            if(!packet.repair()&&!imported&&s.mode!=5&&!s.special()){
                StreetLights.prune(plan);
                var survey=new Redevelop(world,packet,plan,joins);
                if(base!=null)for(int i=0;i<base.steps;i++)if(base.present(i)&&BlockPos.unpackLongY(base.pos[i])==base.y0){
                    var at=BlockPos.fromLong(base.pos[i]);
                    int u=at.getX()-base.site.getX(),v=at.getZ()-base.site.getZ();
                    survey.ground.put(new RoadCut.Cell(Plan.rx(u,v,-base.turn),Plan.rz(u,v,-base.turn)),"");
                }
                survey.survey();
                if(!plan.gates.isEmpty())new Driveways(world,plan,packet.origin(),packet.rotation(),survey).connect();
                survey.fitFurniture();
                if(!joins.isEmpty())LampRepair.cut(world,packet,plan,joins);
            }
            var sidewalks=new java.util.HashSet<Long>();
            int extra=s.special()&&!packet.repair()||imported||s.mode==5&&!packet.repair()?0:AutoWalk.expand(world,plan,packet,joins,sidewalks);
            Map<Long,BlockState> restore=new HashMap<>();
            Map<Long,BlockState> sources=new HashMap<>();
            if(base!=null){
                var reserved=log.later(base);
                if(!reserved.isEmpty())Regions.protect(plan,base,reserved);
                for(int i=0;i<base.steps;i++){
                    if(!base.present(i))continue;
                    long key=base.pos[i];BlockPos at=BlockPos.fromLong(key);
                    if(reserved.contains(at.withY(0).asLong()))continue;
                    if(!world.isChunkLoaded(at)||world.getBlockState(at)!=base.after[i])
                        throw new IllegalArgumentException("Участок изменён или выгружен. Проверь постройку около "+at.toShortString());
                    var original=base.sources.getOrDefault(key,base.before[i]);
                    int u=at.getX()-base.site.getX(),v=at.getZ()-base.site.getZ();
                    int x=Plan.rx(u,v,-base.turn),z=Plan.rz(u,v,-base.turn),y=at.getY()-base.y0;
                    joins.put(key,base.after[i]);
                    if(plan.get(x,y,z).equals("air")){
                        if(y==0&&base.extra.contains(key)){
                            plan.set(x,0,z,Buildings.palette(s)[12]);sidewalks.add(key);
                        }else{
                            restore.put(key,original);
                            plan.set(x,y,z,"cave_air");
                        }
                    }
                    if(!restore.containsKey(key))sources.put(key,original);
                }
            }
            if(packet.action()==Request.AREA&&extra==0)throw new IllegalArgumentException("В выделении нет свободной земли на высоте первой точки.");
            if(packet.repair()&&extra==0)throw new IllegalArgumentException("Наведи прицел на землю между фасадом и тротуаром или внутри двора. Ширина открытого зазора — до 24 блоков.");
            if(plan.size()==0)throw new IllegalArgumentException("Весь участок занят более поздними постройками.");
            if(plan.size()>260000)throw new IllegalArgumentException("Слишком много блоков. Уменьши размеры проекта.");
            Build b=new Build(player,plan,packet,joins);
            b.parent=base==null?0:base.id;b.imported=imported;
            b.sources=sources;b.extra=sidewalks;
            if(!restore.isEmpty())for(int i=0;i<b.pos.length;i++){
                var state=restore.get(b.pos[i]);
                if(state!=null){b.after[i]=state;b.removed.add(b.pos[i]);}
            }
            active=b;
            message(player,"Проверяю участок. Блоков в проекте — "+plan.size()+"."+(extra>0?" Тротуар — "+extra+" бл.":""));
        }catch(IllegalArgumentException ex){
            message(player,ex.getMessage());
        }catch(Exception ex){
            LOG.error("Project generation failed",ex);message(player,"Не удалось создать проект. Попробуй другой вариант.");
        }
    }
    static void openEditor(ServerPlayerEntity player,Build b){
        var settings=b.street.copy();
        if(b.imported){
            settings.edits=new int[0];
            Regions.send(player,b);
        }
        ServerPlayNetworking.send(player,new Request(false,b.site,b.turn,settings,false,b.imported?Request.CAPTURED:Request.UPDATE,b.id));
    }
    // Prefer the player's road history. A marked cross-section can also be
    // recognised in older worlds. Destructive edits require matching states.
    private static Map<Long,BlockState> joinStreets(ServerWorld world,CityLog log,Request packet,Plan p){
        Settings s=packet.settings();
        Map<Long,BlockState> edits=new HashMap<>();
        if(s.special()||(s.mode!=1&&s.mode!=2)||s.edits.length>0)return edits;
        var previous=log.roads(packet,p);
        int r=packet.rotation(),half=Streets.width(s)/2;
        var site=packet.origin();
        var scan=new StreetJoin(world,site,r);
        for(var e:RoadLinks.ends(s)){
            var bridge=scan.ahead(s,e);
            if(bridge!=null){scan.bridge(p,s,e,bridge,false);continue;}
            RoadLinks.Link best=null;
            for(Build old:previous){
                if(!old.road||old.street.bend!=0||old.street.edits.length>0||old.world!=world||old.y0!=site.getY()||((old.turn-r-e.r())&1)==0)continue;
                int dx=old.site.getX()-site.getX(),dz=old.site.getZ()-site.getZ();
                int ux=Plan.rx(dx,dz,-r)-e.x(),vz=Plan.rz(dx,dz,-r)-e.z();
                int x=Plan.rx(ux,vz,-e.r()),z=Plan.rz(ux,vz,-e.r());
                int k=-x*Plan.rx(0,1,old.turn-r-e.r());
                int w=Streets.width(old.street)/2;
                if(k<half-s.walk+6||k>=old.street.length-half+s.walk-6||z< -w||z>w+25)continue;
                if(best==null||Math.abs(z)<Math.abs(best.center()))best=new RoadLinks.Link(e,z,old.street);
            }
            boolean known=best!=null;
            if(!known)best=RoadLinks.probe(world,site,r,s,e);
            if(best==null)continue;
            int mid=best.center(),h=Streets.width(best.through())/2;
            if(s.mode==1&&s.bend==0&&s.length-1+mid<=h)continue;
            if(s.mode==2&&mid<h-best.through().walk)continue;
            RoadLinks.attach(p,s,best);
            if(!known)RoadLinks.permit(world,site,r,p,s,best,edits);
            for(Build old:previous){
                if(!old.road||old.world!=world||old.y0!=site.getY())continue;
                for(int i=0;i<old.pos.length;i++){
                    var bp=BlockPos.fromLong(old.pos[i]);
                    int ax=bp.getX()-site.getX(),az=bp.getZ()-site.getZ();
                    int X=Plan.rx(ax,az,-r),Z=Plan.rz(ax,az,-r);
                    int x=Plan.rx(X-e.x(),Z-e.z(),-e.r()),z=Plan.rz(X-e.x(),Z-e.z(),-e.r())-mid;
                    if(Math.abs(x)>half-s.walk+7||z< -h||z>h-best.through().walk||p.get(X,0,Z).equals("air"))continue;
                    if(old.after[i].isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||old.after[i].isIn(net.minecraft.registry.tag.BlockTags.LOGS))continue;
                    edits.putIfAbsent(old.pos[i],old.after[i]);
                    int y=bp.getY()-site.getY();
                    if(y>0&&Math.abs(x)<=half-s.walk+5&&!old.after[i].isAir()&&p.get(X,y,Z).equals("air"))p.set(X,y,Z,"cave_air");
                }
            }
        }
        if(s.mode!=1||s.bend!=0)return edits;
        for(var side:scan.sides(s)){
            RoadLinks.attach(p,side.branch(),side.link());
            RoadLinks.permit(world,site,r,p,side.branch(),side.link(),edits);
        }
        for(Build old:previous){
            if(!old.road||old.street.edits.length!=0||old.street.bend!=0||old.world!=world||old.y0!=site.getY()||((old.turn-r)&1)==0)continue;
            int dx=old.site.getX()-site.getX(),dz=old.site.getZ()-site.getZ();
            int x=Plan.rx(dx,dz,-r),z=Plan.rz(dx,dz,-r);
            int k=-x*Plan.rx(0,1,old.turn-r);
            int w=Streets.width(old.street)/2;
            if(k<half+7||k>=old.street.length-half-7||z<w+7||z>=s.length-w-7)continue;
            Streets.cross(p,s,old.street,z);
            for(int i=0;i<old.pos.length;i++){
                BlockPos bp=BlockPos.fromLong(old.pos[i]);
                int ax=bp.getX()-site.getX(),az=bp.getZ()-site.getZ();
                int u=Plan.rx(ax,az,-r),v=Plan.rz(ax,az,-r);
                if(Math.abs(u)>half-s.walk+7||Math.abs(v-z)>w-old.street.walk+7)continue;
                if(old.after[i].isIn(net.minecraft.registry.tag.BlockTags.LEAVES)||old.after[i].isIn(net.minecraft.registry.tag.BlockTags.LOGS))continue;
                    edits.putIfAbsent(old.pos[i],old.after[i]);
                int y=bp.getY()-site.getY();
                if(y>0&&!old.after[i].isAir()&&p.get(u,y,v).equals("air"))p.set(u,y,v,"cave_air");
            }
        }
        return edits;
    }
    static BlockState parse(String block){
        try{return BlockArgumentParser.block(Registries.BLOCK,block,false).blockState();}
        catch(CommandSyntaxException ex){throw new IllegalArgumentException("Неизвестный блок "+block);}
    }
    private static void tick(MinecraftServer server){
        Build b=active;if(b==null)return;
        ServerPlayerEntity player=server.getPlayerManager().getPlayer(b.owner);
        try{
            if(b.cancelled){
                b.rollbackPartial();
                if(!b.redo&&b.check==b.pos.length)b.log.commit(b,true);
                active=null;message(player,"Строительство отменено.");return;
            }
            if(!b.advance())return;
            b.stopRig();
            if(b.undo){
                b.log.commit(b,false);
                message(player,"Отменено. Восстановлено блоков — "+b.restored+". Вернуть — /gorod redo");
            }else if(b.steps>0){
                b.log.commit(b,false);
                message(player,(b.redo?"Постройка возвращена. ":"Готово. ")+"Установлено блоков — "+b.steps+".");
            }
        }catch(Exception ex){
            if(!(ex instanceof IllegalArgumentException))LOG.error("Placement failure",ex);
            b.rollbackPartial();
            message(player,ex instanceof IllegalArgumentException?ex.getMessage():"Строительство прервано.");
        }
        active=null;
    }
    static final class Build{
        final long id;
        final CityLog log;
        long parent;
        boolean imported;
        boolean redo,paving;
        Map<Long,BlockState> sources=Map.of();
        java.util.Set<Long> removed=new java.util.HashSet<>(),extra=java.util.Set.of();
        boolean present(int i){return !removed.contains(pos[i])&&!after[i].isAir();}
        final UUID owner;
        final ServerWorld world;
        final int y0;
        final long[] pos;
        final BlockState[] before,after;
        final boolean road;
        final BlockPos site;
        final Settings street;
        final Map<Long,BlockState> edits;
        final int turn;
        Sequence seq;
        int[] limits;
        int time;
        java.util.List<Plan.Run> runs;
        boolean cancelled;
        WorkSite scaffold;
        final java.util.Set<UUID> viewers=new java.util.HashSet<>();
        void machines(int tick){
            if(seq==null||seq.scene.tracks().isEmpty())return;
            for(var player:world.getPlayers()){
                if(!ServerPlayNetworking.canSend(player,PlantPacket.ID))continue;
                if(tick<0){if(viewers.contains(player.getUuid()))ServerPlayNetworking.send(player,new PlantPacket(id,site,turn,-1,null));}
                else if(player.getBlockPos().isWithinDistance(site,480.0))
                    ServerPlayNetworking.send(player,new PlantPacket(id,site,turn,tick,viewers.add(player.getUuid())?seq.scene:null));
            }
            if(tick<0)viewers.clear();
        }
        void show(float h){
            if(runs.isEmpty())return;
            if(scaffold==null)scaffold=new WorkSite(world,site,turn,runs,pos,street.clearance);
            scaffold.show(h);
        }
        void stopRig(){
            machines(-1);
            if(scaffold!=null)scaffold.show(0);
            scaffold=null;
        }
        int check,steps,restored;
        boolean undo;
        static final int FLAGS=Block.NOTIFY_LISTENERS|Block.FORCE_STATE|Block.SKIP_DROPS;
        Build(ServerPlayerEntity player,Plan p,Request packet,Map<Long,BlockState> edits){
            id=java.util.concurrent.ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE);
            log=CityLog.of(player);
            this.edits=edits;street=packet.settings();paving=packet.repair();
            owner=player.getUuid();world=player.getEntityWorld();
            BlockPos origin=packet.origin();y0=origin.getY();road=!packet.repair()&&street.mode==1&&!street.special();
            if(!world.isInHeightLimit(y0+p.maxY()) || !world.isInHeightLimit(y0+p.minY()))
                throw new IllegalArgumentException("Проект выходит за пределы высоты мира. Уменьши этажность.");
            int r=packet.rotation();site=origin;turn=r;
            seq=new Sequence(packet.settings(),p);
            runs=seq.rig?java.util.List.copyOf(p.runs):java.util.List.of();
            limits=new int[seq.end+1];
            p.forEach((x,y,z,block)->limits[seq.cue(x,y,z,block)]++);
            int[] cursor=new int[limits.length];
            for(int i=1;i<limits.length;i++){cursor[i]=limits[i-1];limits[i]+=limits[i-1];}
            BlockRotation rotation=switch(r){case 1->BlockRotation.CLOCKWISE_90;case 2->BlockRotation.CLOCKWISE_180;
                case 3->BlockRotation.COUNTERCLOCKWISE_90;default->BlockRotation.NONE;};
            pos=new long[p.size()];before=new BlockState[p.size()];after=new BlockState[p.size()];
            Map<String,BlockState> palette=new HashMap<>();
            p.forEach((x,y,z,block)->{
                BlockPos at=origin.add(Plan.rx(x,z,r),y,Plan.rz(x,z,r));
                if(!world.isInBuildLimit(at)||!world.getWorldBorder().contains(at))
                    throw new IllegalArgumentException("Проект выходит за границу мира.");
                int idx=cursor[seq.cue(x,y,z,block)]++;
                pos[idx]=at.asLong();
                after[idx]=block.equals("cave_air")?Blocks.AIR.getDefaultState():palette.computeIfAbsent(block,k->parse(k).rotate(rotation));
            });
            check=0;
        }
        Build(CityLog log,CityLog.Entry e,Settings cfg,int rotation,int[] schedule){
            this.log=log;world=log.world;owner=log.owner;id=e.id();parent=e.parent();imported=e.imported();
            site=BlockPos.fromLong(e.site());turn=rotation;y0=site.getY();street=cfg;road=e.road();paving=e.repair();
            steps=e.count();pos=new long[steps];before=new BlockState[steps];after=new BlockState[steps];
            limits=schedule;edits=Map.of();runs=java.util.List.of();
        }
        void resumeMotion(){
            if(seq!=null||limits.length==1)return;
            Plan p=Regions.plan(this,true);Rig.retrace(p,street);seq=new Sequence(street,p);
            if(seq.end+1!=limits.length){seq=null;limits=new int[]{pos.length};}
            else if(seq.rig)runs=java.util.List.copyOf(p.runs);
        }
        boolean loaded(){
            for(int i=0;i<pos.length;i++)if(!world.isChunkLoaded(BlockPos.fromLong(pos[i])))return false;
            return true;
        }
        boolean mayReplace(BlockState b,int y){
            if(b.hasBlockEntity())return false;
            if((street.river()||street.bridge())&&b.isOf(Blocks.WATER))return true;
            if(!b.getFluidState().isEmpty())return false;
            if(b.isAir() || b.isOf(Blocks.SHORT_GRASS) || b.isOf(Blocks.SNOW) || b.isOf(Blocks.FERN) ||
               b.isOf(Blocks.TALL_GRASS) || b.isOf(Blocks.LARGE_FERN) || b.isOf(Blocks.DEAD_BUSH) || b.isOf(Blocks.SHORT_DRY_GRASS))return true;
            if(y!=y0&&!(street.river()&&y<y0&&y>=y0-street.waterDepth))return false;
            if(y==y0&&(road||street.special())&&RoadCut.walk(Registries.BLOCK.getId(b.getBlock()).getPath()))return true;
            if(b.isOf(Blocks.GRASS_BLOCK)||b.isOf(Blocks.DIRT)||b.isOf(Blocks.STONE)||b.isOf(Blocks.COARSE_DIRT)
                ||b.isOf(Blocks.ROOTED_DIRT)||b.isOf(Blocks.PODZOL)||b.isOf(Blocks.MYCELIUM)||b.isOf(Blocks.GRAVEL)
                ||b.isOf(Blocks.SAND)||b.isOf(Blocks.RED_SAND)||b.isOf(Blocks.DIRT_PATH)||b.isOf(Blocks.SNOW_BLOCK))return true;
            return false;
        }
        boolean advance(){
            if(undo){
                int left=3000;
                while(steps>0 && left-->0){
                    int i=steps-1;
                    BlockPos at=BlockPos.fromLong(pos[i]);
                    if(!world.isChunkLoaded(at))throw new IllegalArgumentException("Часть участка выгрузилась. Подойди ближе и повтори отмену.");
                    if(world.getBlockState(at)==after[i] && before[i]!=after[i] && world.setBlockState(at,before[i],FLAGS))restored++;
                    steps--;
                }
                return steps==0;
            }
            // Validate the entire site before the first write. Keep the original states for undo.
            if(check<pos.length){
                int limit=Math.min(check+12000,pos.length);
                while(check<limit){
                    BlockPos at=BlockPos.fromLong(pos[check]);
                    if(!world.isChunkLoaded(at))throw new IllegalArgumentException("Участок загружен не полностью. Подлети ближе или увеличь дальность прорисовки.");
                    BlockState old=world.getBlockState(at);
                    if(redo){
                        if(old!=before[check])throw new IllegalArgumentException("Здесь уже есть изменения у "+at.toShortString()+". Возврат остановлен.");
                        check++;continue;
                    }
                    if(after[check].isAir()&&old!=edits.get(pos[check]))after[check]=old;
                    if(old!=after[check] && old!=edits.get(pos[check]) && !mayReplace(old,at.getY()))
                        throw new IllegalArgumentException("Здесь мешает блок "+at.toShortString()+". Выбери ровное свободное место.");
                    before[check++]=old;
                }
                return false;
            }
            int limit=Math.min(steps+2400,limits[time]);
            while(steps<limit){
                int i=steps;
                BlockPos at=BlockPos.fromLong(pos[i]);
                if(!world.isChunkLoaded(at) || world.getBlockState(at)!=before[i])
                    throw new IllegalArgumentException("Участок изменился или выгрузился. Строительство отменено.");
                if(before[i]!=after[i]&&!world.setBlockState(at,after[i],FLAGS))throw new IllegalArgumentException("Не удалось поставить блок "+at.toShortString());
                steps++;
            }
            if(steps>=limits[time]){
                if(seq!=null&&seq.rig)show(seq.level(time));
                machines(time);
                time++;
            }
            return time>=limits.length;
        }
        void rollbackPartial(){
            stopRig();
            if(undo){
                while(steps<pos.length){
                    int i=steps++;var at=BlockPos.fromLong(pos[i]);
                    if(world.isChunkLoaded(at)&&before[i]!=after[i]&&world.getBlockState(at)==before[i])world.setBlockState(at,after[i],FLAGS);
                }
                return;
            }
            while(steps>0){
                int i=--steps;
                BlockPos at=BlockPos.fromLong(pos[i]);
                if(before[i]!=after[i]&&world.getBlockState(at)==after[i])world.setBlockState(at,before[i],FLAGS);
            }
        }
    }
}