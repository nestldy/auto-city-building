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
    private static final java.util.List<Build> jobs=new java.util.ArrayList<>();
    private record Waiting(UUID owner,ServerWorld world,Request request){}
    private static final java.util.List<Waiting> pending=new java.util.ArrayList<>();
    private static void submit(Build next,Request request){
        // Recreate adjacent projects after completion so joins and undo see the final state.
        if(jobs.size()>=6||jobs.stream().anyMatch(b->b.overlaps(next))){
            if(pending.size()>=24)throw new IllegalArgumentException("Очередь заполнена. Подожди завершения стройки.");
            pending.add(new Waiting(next.owner,next.world,request));
            message(next.world.getServer().getPlayerManager().getPlayer(next.owner),"Участки рядом или все бригады заняты. Проект в очереди.");
        }else jobs.add(next);
    }
    public void onInitialize(){
        PayloadTypeRegistry.playS2C().register(Request.ID,Request.CODEC);
        PayloadTypeRegistry.playS2C().register(HistoryPage.ID,HistoryPage.CODEC);
        PayloadTypeRegistry.playS2C().register(RegionPiece.ID,RegionPiece.CODEC);
        PayloadTypeRegistry.playS2C().register(PlantPacket.ID,PlantPacket.CODEC);
        PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.ID,(packet,ctx)->request(ctx.player(),packet));
        ServerTickEvents.END_SERVER_TICK.register(Gorod::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            for(var job:jobs)job.rollbackPartial();
            jobs.clear();pending.clear();CityLog.closeAll();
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
        if(packet.undo()){
            for(var wait:pending.reversed())if(wait.owner.equals(player.getUuid())&&wait.world==world){
                pending.remove(wait);message(player,"Последний проект убран из очереди.");return;
            }
            for(var job:jobs.reversed())if(job.owner.equals(player.getUuid())&&job.world==world&&!job.undo&&!job.cancelled){
                job.cancelled=true;
                message(player,"Останавливаю стройку и возвращаю участок.");return;
            }
        }
        if((packet.undo()||packet.action()==Request.REDO)&&!jobs.isEmpty()||
           jobs.stream().anyMatch(b->b.world==world&&(b.undo||b.redo))&&packet.action()!=Request.LIST){
            message(player,"Дождись завершения текущей операции.");return;
        }
        try{
            CityLog log=CityLog.of(player);
            if(packet.action()==Request.CAPTURED)return;
            if(packet.action()==Request.CAPS||packet.action()==Request.TREES){
                boolean trees=packet.action()==Request.TREES;
                BlockPos origin=player.getBlockPos();
                Plan work=trees?TreeRepair.crowns(world,origin):LampRepair.caps(world,origin);
                if(work.size()==0){message(player,trees?"В радиусе 64 блоков нет подходящих повреждённых крон.":"В радиусе 96 блоков нет открытых дорожных ламп со свободным верхом.");return;}
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                submit(new Build(player,work,new Request(false,origin,0,quick,true),Map.of()),packet);
                message(player,(trees?"Восстанавливаю кроны. Блоков — ":"Устанавливаю плиты над лампами. Найдено — ")+work.size()+".");return;
            }
            if(packet.action()==Request.LIST){
                ServerPlayNetworking.send(player,HistoryPage.of(log,packet.rotation(),packet.target(),packet.query(),packet.category()));return;
            }
            if(packet.action()==Request.GROUP){
                log.group(packet.target(),packet.query());
                ServerPlayNetworking.send(player,HistoryPage.of(log,0,0,packet.query(),0));return;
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
                submit(b,packet);message(player,redo?"Проверяю место для возврата постройки…":"Отменяю последнюю постройку…");return;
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
            boolean longRoute=packet.action()==Request.BUILD&&!packet.undo()&&packet.settings()!=null&&
                (packet.settings().mode==1||packet.settings().ribbon())&&!packet.repair();
            if(!player.getBlockPos().isWithinDistance(packet.origin(),packet.action()==Request.UPDATE?512:longRoute?360:156)){
                message(player,"Подойди ближе к участку.");return;
            }
            if(packet.action()==Request.FOREST){
                Settings s=packet.settings();
                var land=new ForestLand(world,packet.origin(),s.forestMargin);
                Plan forest=Woodland.replay(s.forestSites,s.forestMargin,land::fits);
                Build b=new Build(player,forest,packet,new HashMap<>());
                // Imported projects retain the exact terrain-relative layout when reopened.
                b.imported=true;
                submit(b,packet);
                message(player,"Посадка леса. Деревьев — "+forest.featureCount()+". Отмена — /gorod undo.");
                return;
            }
            if(packet.action()==Request.PARKING){
                if(!world.isChunkLoaded(packet.origin()))return;
                Build parking=log.at(packet.origin());
                boolean known=parking!=null&&!parking.imported&&!parking.paving;
                var layout=known?Projects.generate(parking.street.copy()):new Plan();
                var site=known?parking.site:packet.origin();int turn=known?parking.turn:0;
                var patch=new Plan();
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                var req=new Request(false,site,turn,quick,true);
                Map<Long,BlockState> edits=new HashMap<>();
                var survey=new Redevelop(world,req,patch,edits);
                var exits=new Driveways(world,patch,site,turn,survey);
                var aim=packet.origin();
                var sorted=new java.util.ArrayList<>(layout.gates);
                sorted.sort(java.util.Comparator.comparingDouble(g->AutoWalk.at(site,turn,g.x(),g.z()).getSquaredDistance(aim)));
                for(var gate:sorted){
                    var at=AutoWalk.at(site,turn,gate.x(),gate.z());
                    if(!player.getBlockPos().isWithinDistance(at,156)||!world.isChunkLoaded(at))continue;
                    if(!LampRepair.kind(world,at).equals(gate.asphalt()))continue;
                    if(exits.link(gate))break;
                }
                if(patch.size()==0){
                    req=new Request(false,aim,0,quick,true);
                    survey=new Redevelop(world,req,patch,edits);
                    new Driveways(world,patch,aim,0,survey).manual();
                }
                if(patch.size()==0){message(player,"Нужен свободный проезд от края стоянки до улицы на одной высоте, до 24 блоков.");return;}
                LampRepair.cut(world,req,patch,edits);
                submit(new Build(player,patch,req,edits),packet);
                message(player,"Соединяю парковку с улицей. Доступна отмена.");return;
            }
            if(packet.action()==Request.CONNECT||packet.action()==Request.INSERT){
                boolean insert=packet.action()==Request.INSERT;
                var patch=new StreetJoin(world,packet.origin(),0).insertion(insert,!insert||packet.settings().crosswalk);
                if(insert&&patch==null){message(player,"Наведи прицел на проезжую часть у пересечения улиц.");return;}
                if(patch==null)patch=BendJoin.repair(log,packet.origin());
                if(patch==null)patch=RoadLinks.repair(world,packet.origin());
                if(patch==null){message(player,"Наведи прицел на разрыв между дорогами. Проверь высоту и ширину проезда.");return;}
                var road=patch.branch();var join=patch.link();var plan=patch.plan();
                var req=new Request(false,packet.origin(),0,road,true);
                Map<Long,BlockState> edits=new HashMap<>();
                if(join!=null)RoadLinks.permit(world,req.origin(),0,plan,road,join,edits);
                new Redevelop(world,req,plan,edits).survey();
                LampRepair.cut(world,req,plan,edits);
                submit(new Build(player,plan,req,edits),packet);
                message(player,insert?"Соединяю стороны перекрёстка. Доступна отмена.":"Соединяю выезд с дорогой. Доступна отмена.");return;
            }
            if(packet.action()==Request.LIGHTS){
                Settings quick=new Settings();quick.speed=3;quick.paveGap=0;
                var clean=new Request(false,packet.origin(),0,quick,true);
                Map<Long,BlockState> old=new HashMap<>();
                var work=new Plan();
                if(!LampRepair.loose(world,clean,work,old,packet.origin(),true)){
                    message(player,"Наведи прицел на висящий светильник без опоры.");return;
                }
                submit(new Build(player,work,clean,old),packet);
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
            if(packet.action()==Request.BUILD&&!packet.repair()&&s.crossing())packet=Corridors.fitCrossing(log,packet);
            RiverJoin river=null;
            if(packet.action()==Request.BUILD&&!packet.repair()&&s.river()&&!s.path()&&s.edits.length==0){
                river=RiverJoin.fit(world,packet.origin(),packet.rotation(),s);
                packet=new Request(false,river.site(),packet.rotation(),s);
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
            if(river!=null)river.fill(plan,s);
            var stamp=packet.action()==Request.BUILD&&!packet.repair()&&!imported&&s.bend==3
                ?StreetHub.stamp(new StreetJoin(world,packet.origin(),packet.rotation()),s):null;
            if(stamp!=null){
                plan=new Plan();
                stamp.draw(plan,s.crosswalk,null);
            }else if(packet.action()==Request.BUILD&&!packet.repair()&&!imported){
                var aligned=NetworkFit.align(log,packet,plan);
                if(aligned!=packet){packet=aligned;plan=Projects.generate(s);}
                else if(new StreetJoin(world,packet.origin(),packet.rotation()).phase(s,plan))plan=Projects.generate(s);
            }
            Map<Long,BlockState> joins=stamp!=null||packet.repair()||imported?new HashMap<>():joinStreets(world,log,packet,plan);
            if(!packet.repair()&&!imported)new Corridors(world,packet,plan,joins).prepare(log);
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
                if(s.mode==1&&!s.closed())new Driveways(world,plan,packet.origin(),packet.rotation(),survey).joinRoad(log,packet);
                StreetLights.prune(plan);
                survey.fitFurniture();
                if(!joins.isEmpty())LampRepair.cut(world,packet,plan,joins);
            }
            if(!packet.repair()&&!imported&&Clearance.enabled(s)){
                if(s.river())new Redevelop(world,packet,plan,joins).survey();
                Clearance.prepare(world,packet,plan,joins);
                if((s.crossing()||s.river())&&!joins.isEmpty())LampRepair.cut(world,packet,plan,joins);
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
                    if(!world.isChunkLoaded(at)||!Clearance.unchanged(world.getBlockState(at),base.after[i]))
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
            submit(b,packet);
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
        if(s.special()&&!s.motorBridge()||(s.mode!=1&&s.mode!=2)||s.edits.length>0||s.closed())return edits;
        var previous=log.roads(packet,p);
        int r=packet.rotation(),half=Streets.width(s)/2;
        var site=packet.origin();
        var scan=new StreetJoin(world,site,r);
        var matched=new java.util.HashSet<StreetEnds.End>();
        int from=0,to=s.length-1;
        for(var m:NetworkFit.matches(packet,previous)){
            if(s.bend==0&&m.old().street.bend==0&&m.old().road&&m.shift()==0){
                if(m.here().z()==0)from=Math.min(from,m.there().z()-m.old().street.length+1);
                else to=Math.max(to,m.there().z()+m.old().street.length-1);
            }
            NetworkFit.connect(p,s,m);matched.add(m.here());
        }
        if(s.motorBridge())return edits;
        var corners=StreetCorner.find(scan,s);
        for(var e:RoadLinks.ends(s)){
            if(corners.stream().anyMatch(c->c.owns(e)))continue;
            var hub=StreetHub.incoming(scan,s,e);
            if(hub!=null){
                StreetEnds.open(p,s,e);
                hub.draw(p,s.crosswalk,e);
                continue;
            }
            if(matched.contains(e))continue;
            var bridge=scan.ahead(s,e);
            if(bridge!=null){scan.bridge(p,s,e,bridge,false);continue;}
            var bend=BendJoin.find(scan,s,e);
            if(bend!=null){bend.apply(p,s);continue;}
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
            StreetEnds.open(p,s,e);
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
        NetworkFit.branches(packet,p,previous,corners);
        for(var corner:corners)corner.draw(scan,p,s,false);
        for(var side:scan.sides(s)){
            if(corners.stream().anyMatch(c->c.covers(side.link().end().z(),s)))continue;
            if(!StreetJoin.applySide(p,s,side))continue;
            RoadLinks.permit(world,site,r,p,side.branch(),side.link(),edits);
        }
        for(Build old:previous){
            if(!old.road||old.street.edits.length!=0||old.street.bend!=0||old.world!=world||old.y0!=site.getY()||((old.turn-r)&1)==0)continue;
            int dx=old.site.getX()-site.getX(),dz=old.site.getZ()-site.getZ();
            int x=Plan.rx(dx,dz,-r),z=Plan.rz(dx,dz,-r);
            int k=-x*Plan.rx(0,1,old.turn-r);
            int w=Streets.width(old.street)/2;
            if(k<half+7||k>=old.street.length-half-7||z<from+w+7||z>to-w-7||
                    z< -25||z>s.length+24)continue;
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
        // Two opposing T connections must be redrawn as a single X.
        for(var axis:scan.crossings(s))Streets.cross(p,s,axis.street(),axis.centre());
        return edits;
    }
    static BlockState parse(String block){
        try{return BlockArgumentParser.block(Registries.BLOCK,block,false).blockState();}
        catch(CommandSyntaxException ex){throw new IllegalArgumentException("Неизвестный блок "+block);}
    }
    private static void tick(MinecraftServer server){
        int count=jobs.size();
        for(var b:java.util.List.copyOf(jobs))advanceJob(server,b);
        if(jobs.size()<count&&!pending.isEmpty()){
            var waiting=java.util.List.copyOf(pending);pending.clear();
            for(var w:waiting){
                var player=server.getPlayerManager().getPlayer(w.owner);
                if(player!=null&&player.getEntityWorld()==w.world)request(player,w.request);
            }
        }
    }
    private static void advanceJob(MinecraftServer server,Build b){
        ServerPlayerEntity player=server.getPlayerManager().getPlayer(b.owner);
        try{
            if(b.cancelled){
                b.rollbackPartial();
                if(!b.redo&&b.check==b.pos.length)b.log.commit(b,true);
                jobs.remove(b);message(player,"Строительство отменено.");return;
            }
            if(!b.advance())return;
            b.stopRig();
            if(b.undo){
                b.log.commit(b,false);
                message(player,"Отменено. Восстановлено блоков — "+b.restored+". Вернуть — /gorod redo");
            }else if(b.steps>0){
                b.log.commit(b,false);
                message(player,(b.redo?"Постройка возвращена. ":"Готово. ")+"Установлено блоков — "+(b.steps-b.protectedCount)+"."+
                    (b.protectedCount==0?"":" Сохранено защищённых блоков — "+b.protectedCount+"." ));
            }
        }catch(Exception ex){
            if(!(ex instanceof IllegalArgumentException))LOG.error("Placement failure",ex);
            b.rollbackPartial();
            message(player,ex instanceof IllegalArgumentException?ex.getMessage():"Строительство прервано.");
        }
        jobs.remove(b);
    }
    static final class Build{
        final long id;
        final CityLog log;
        long parent;
        boolean imported;
        int protectedCount;
        boolean redo,paving,parking;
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
            this.edits=edits;street=packet.settings();paving=packet.repair();parking=!p.gates.isEmpty();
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
        int x0=Integer.MAX_VALUE,z0=Integer.MAX_VALUE,x1=Integer.MIN_VALUE,z1=Integer.MIN_VALUE;
        boolean overlaps(Build other){
            if(world!=other.world)return false;
            bounds();other.bounds();
            int gap=runs.isEmpty()&&other.runs.isEmpty()?2:Math.max(street.clearance,other.street.clearance)+2;
            // A gap can still be part of a future driveway or a road connection.
            boolean streetA=road||street.motorBridge()||street.mode==2;
            boolean streetB=other.road||other.street.motorBridge()||other.street.mode==2;
            if(y0==other.y0&&(streetA&&(streetB||other.parking)||streetB&&parking))gap=Math.max(gap,25);
            return x0<=other.x1+gap&&other.x0<=x1+gap&&z0<=other.z1+gap&&other.z0<=z1+gap;
        }
        void bounds(){
            if(x0!=Integer.MAX_VALUE)return;
            for(long key:pos){
                int x=BlockPos.unpackLongX(key),z=BlockPos.unpackLongZ(key);
                x0=Math.min(x0,x);z0=Math.min(z0,z);x1=Math.max(x1,x);z1=Math.max(z1,z);
            }
        }
        boolean mayReplace(BlockState b,int y){
            if(b.hasBlockEntity())return false;
            if(imported&&street.woodland&&street.mode==5&&ForestLand.clear(b))return true;
            if(!paving&&!imported&&Clearance.enabled(street))return true;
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
                    if(Clearance.unchanged(world.getBlockState(at),after[i]) && before[i]!=after[i] && world.setBlockState(at,before[i],FLAGS))restored++;
                    steps--;
                }
                return steps==0;
            }
            // Validate the entire site before the first write. Keep the original states for undo.
            if(check<pos.length){
                int limit=Math.min(check+12000,pos.length);
                while(check<limit){
                    BlockPos at=BlockPos.fromLong(pos[check]);
                    if(!world.isChunkLoaded(at)){
                        int left=at.getX(),right=left,near=at.getZ(),far=near;
                        for(long key:pos){int x=BlockPos.unpackLongX(key),z=BlockPos.unpackLongZ(key);
                            left=Math.min(left,x);right=Math.max(right,x);near=Math.min(near,z);far=Math.max(far,z);}
                        throw new IllegalArgumentException("Чанк "+(at.getX()>>4)+", "+(at.getZ()>>4)+" ещё не загружен. Центр участка X "+(left+right)/2+" Z "+(near+far)/2+".");
                    }
                    BlockState old=world.getBlockState(at);
                    if(redo){
                        if(!Clearance.unchanged(old,before[check]))throw new IllegalArgumentException("Здесь уже есть изменения у "+at.toShortString()+". Возврат остановлен.");
                        check++;continue;
                    }
                    if(!paving&&!imported&&Clearance.enabled(street)&&Clearance.keep(old)&&old!=after[check]){
                        protectedCount++;after[check]=old;removed.add(pos[check]);before[check++]=old;continue;
                    }
                    if(after[check].isAir()&&!Clearance.unchanged(old,edits.get(pos[check])))after[check]=old;
                    if(old!=after[check] && !Clearance.unchanged(old,edits.get(pos[check])) && !mayReplace(old,at.getY()))
                        throw new IllegalArgumentException("Мешает "+old.getBlock().getName().getString()+" ("+Registries.BLOCK.getId(old.getBlock()).getPath()+") на "+at.toShortString());
                    before[check++]=old;
                }
                return false;
            }
            int limit=Math.min(steps+Math.min(2400,5400/Math.max(1,jobs.size())),limits[time]);
            while(steps<limit){
                int i=steps;
                BlockPos at=BlockPos.fromLong(pos[i]);
                if(!world.isChunkLoaded(at))throw new IllegalArgumentException("Участок выгрузился около "+at.toShortString()+". Строительство отменено.");
                BlockState now=world.getBlockState(at);
                if(!Clearance.unchanged(now,before[i])){
                    // Grass can spread or die while a large foundation is being built.
                    // Snapshot the actual soil for undo, without weakening checks for other changes.
                    boolean soil=now.isOf(Blocks.DIRT)&&before[i].isOf(Blocks.GRASS_BLOCK)
                        ||now.isOf(Blocks.GRASS_BLOCK)&&before[i].isOf(Blocks.DIRT);
                    if(!soil||redo||imported||at.getY()!=y0||after[i].isAir()||!mayReplace(now,y0))
                        throw new IllegalArgumentException("Участок изменился около "+at.toShortString()+". Строительство отменено.");
                    before[i]=now;
                }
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
                    if(world.isChunkLoaded(at)&&before[i]!=after[i]&&Clearance.unchanged(world.getBlockState(at),before[i]))world.setBlockState(at,after[i],FLAGS);
                }
                return;
            }
            while(steps>0){
                int i=--steps;
                BlockPos at=BlockPos.fromLong(pos[i]);
                if(before[i]!=after[i]&&Clearance.unchanged(world.getBlockState(at),after[i]))world.setBlockState(at,before[i],FLAGS);
            }
        }
    }
}
