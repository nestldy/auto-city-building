package ru.gorod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public final class GorodClient implements ClientModInitializer {
    static Settings settings=new Settings();
    static final Settings[] roads=new Settings[Transport.GROUPS.length];
    static int roadFamily;
    static void rememberRoad(){
        if(settings.mode!=1)return;
        var copy=settings.copy();
        copy.route=new int[0];copy.edits=new int[0];
        roadFamily=copy.network;roads[roadFamily]=copy;
    }
    static Settings recallRoad(int family,int seed){
        if(roads[family]!=null)return roads[family].copy();
        var out=Catalog.fresh(1,seed);
        Transport.preset(out,family,0);
        if(family==3&&roads[0]!=null)Transport.profile(out,roads[0]);
        return out;
    }
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("gorod.json");
    static final String[] STYLES=java.util.Arrays.stream(Catalog.HOMES).map(Catalog.Entry::name).toArray(String[]::new);
    static final String[] ROADS=Catalog.ROAD_NAMES;
    static final Settings[] slots=new Settings[8];
    static KeyBinding open;
    private static boolean editing,requested,importing;
    private static BlockPos firstCorner,hoverCorner;
    private static boolean paving;
    private static final java.util.List<BlockPos> corners=new java.util.ArrayList<>();
    private static int[] region;
    private static int areaSize;
    private static Plan incoming;
    private static int incomingPart;
    private static long incomingId;
    private static BlockPos pin,origin;
    private static Plan plan;
    private static int rot;
    private static int[] fixed=new int[0];
    private static boolean routeInvalid;
    private static String routeError;
    private static boolean path(){return settings.path()&&settings.edits.length==0;}
    private static boolean points(){return settings.edits.length==0&&(settings.mode==1&&(settings.bend==0||settings.bend==4)||settings.ribbon());}
    private static int centre(){return settings.mode!=0?(settings.mode==3||settings.mode==4&&!settings.ribbon()?settings.width/2:0):((settings.width+settings.gap)*settings.rowCount-settings.gap)/2;}

    public void onInitializeClient(){
        try{
            if(Files.isRegularFile(FILE)){
                var data=com.google.gson.JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
                Settings loaded=JSON.fromJson(data,Settings.class);
                loaded.clamp(); Materials.validate(loaded);settings=loaded;
                rememberRoad();
                if(data.has("roadDrafts")&&data.get("roadDrafts").isJsonArray()){
                    var table=data.getAsJsonArray("roadDrafts");
                    for(int i=0;i<Math.min(roads.length,table.size());i++)if(table.get(i).isJsonObject()){
                        try{
                            var a=JSON.fromJson(table.get(i),Settings.class);a.clamp();Materials.validate(a);
                            if(a.mode==1&&a.network==i){a.edits=new int[0];a.route=new int[0];roads[i]=a;}
                        }catch(RuntimeException e){Gorod.LOG.warn("Invalid road draft {}",i,e);}
                    }
                    if(data.has("roadFamily"))roadFamily=Math.clamp(data.get("roadFamily").getAsInt(),0,roads.length-1);
                }
                if(data.has("blueprints")&&data.get("blueprints").isJsonArray()){
                    var saved=data.getAsJsonArray("blueprints");
                    for(int i=0;i<Math.min(saved.size(),slots.length);i++)if(saved.get(i).isJsonObject()){
                        try{
                            Settings a=JSON.fromJson(saved.get(i),Settings.class);
                            a.clamp(); Materials.validate(a);slots[i]=a;
                        }catch(RuntimeException e){Gorod.LOG.warn("Invalid blueprint {}",i+1,e);}
                    }
                }
                if(data.has("forestBrush"))ForestBrush.restore(JSON.fromJson(data.get("forestBrush"),Woodland.Options.class));
                if(data.has("paletteChoice"))EditorScreen.restoreChoice(JSON.fromJson(data.get("paletteChoice"),EditorScreen.PaletteChoice.class));
                restoreList(data,"favorites",EditorScreen.favorites,512);
                restoreList(data,"recent",EditorScreen.recent,40);
            }
        } catch(Exception e){Gorod.LOG.warn("Could not load Gorod settings",e);}
        open=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gorod.open",GLFW.GLFW_KEY_G,
                KeyBinding.Category.create(Identifier.of("gorod","architect"))));
        ClientPlayNetworking.registerGlobalReceiver(HistoryPage.ID,(page,ctx)->{
            cancel();
            MinecraftClient.getInstance().setScreen(new EditorScreen(page));
        });
        ClientPlayNetworking.registerGlobalReceiver(RegionPiece.ID,(piece,ctx)->{
            if(piece.part()==0){incoming=new Plan();incomingId=piece.job();incomingPart=0;}
            if(incoming==null||piece.job()!=incomingId||piece.part()!=incomingPart++){incoming=null;return;}
            var palette=new java.util.HashMap<Integer,String>();int[] pts=piece.points();
            for(int i=0;i<pts.length;i+=2){
                int k=pts[i];
                String b=palette.computeIfAbsent(pts[i+1],id->Regions.name(net.minecraft.block.Block.getStateFromRawId(id)));
                incoming.set((k>>>20)-512,(k&1023)-512,((k>>>10)&1023)-512,b);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Request.ID,(packet,ctx)->{
            if(packet.action()!=Request.UPDATE&&packet.action()!=Request.CAPTURED)return;
            cancel();
            var client=MinecraftClient.getInstance();
            if(packet.action()==Request.CAPTURED){
                if(incoming==null||incomingId!=packet.target()||incoming.size()==0){tell("Открой участок повторно.");return;}
                var backup=settings;
                settings=packet.settings().copy();
                client.setScreen(new EditorScreen(packet,incoming,backup));incoming=null;
            }else{
                settings=packet.settings().copy();
                client.setScreen(new EditorScreen(packet));
            }
        });
        Ghost.init();PlantRenderer.init();
        ClientTickEvents.END_CLIENT_TICK.register(GorodClient::tick);
        HudElementRegistry.addLast(Identifier.of("gorod","controls"),(ctx,t)->hud(ctx));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher,access)->dispatcher.register(
                ClientCommandManager.literal("gorod").executes(c->{requested=true;return 1;})
                    .then(ClientCommandManager.literal("history").executes(c->{history(0,0);return 1;}))
                    .then(ClientCommandManager.literal("import").executes(c->{startImport();return 1;}))
                    .then(ClientCommandManager.literal("forest").executes(c->{ForestBrush.requestMenu();return 1;}))
                    .then(ClientCommandManager.literal("trees").executes(c->{simple(Request.TREES);return 1;}))
                    .then(ClientCommandManager.literal("caps").executes(c->{simple(Request.CAPS);return 1;}))
                    .then(ClientCommandManager.literal("parking").executes(c->{parking();return 1;}))
                    .then(ClientCommandManager.literal("connect").executes(c->{connect();return 1;}))
                    .then(ClientCommandManager.literal("lights").executes(c->{fixLights();return 1;}))
                    .then(ClientCommandManager.literal("redo").executes(c->{redo();return 1;}))
                    .then(ClientCommandManager.literal("edit").executes(c->{edit();return 1;}))
                    .then(ClientCommandManager.literal("pave").executes(c->{pave();return 1;})
                        .then(ClientCommandManager.literal("select").executes(c->{startPaving();return 1;})))
                    .then(ClientCommandManager.literal("undo").executes(c->{undo();return 1;}))));
    }
    private static void restoreList(com.google.gson.JsonObject data,String name,java.util.Collection<String> target,int limit){
        if(!data.has(name)||!data.get(name).isJsonArray())return;
        for(var item:data.getAsJsonArray(name)){
            if(target.size()>=limit)break;
            if(item.isJsonPrimitive()){
                String id=item.getAsString();
                if(id.matches("[a-z0-9_]{1,80}")&&Materials.allowed(id)&&!target.contains(id))target.add(id);
            }
        }
    }
    static void save(){
        try{
            var data=JSON.toJsonTree(settings).getAsJsonObject();
            data.add("forestBrush",JSON.toJsonTree(ForestBrush.options));
            rememberRoad();
            data.add("roadDrafts",JSON.toJsonTree(roads));data.addProperty("roadFamily",roadFamily);
            data.add("paletteChoice",JSON.toJsonTree(EditorScreen.choice));
            data.add("favorites",JSON.toJsonTree(EditorScreen.favorites));
            data.add("blueprints",JSON.toJsonTree(slots));
            data.add("recent",JSON.toJsonTree(EditorScreen.recent));
            Files.writeString(FILE,JSON.toJson(data));
        }
        catch(Exception e){Gorod.LOG.warn("Could not save Gorod settings",e);}
    }
    static void tell(String text){
        var c=MinecraftClient.getInstance();
        if(c.player!=null)c.player.sendMessage(Text.literal("§bГород  §f"+text),false);
    }
    static boolean ready(){
        var c=MinecraftClient.getInstance();
        if(c.player==null || !c.player.isCreative()){tell("Для стройки включи творческий режим.");return false;}
        if(!ClientPlayNetworking.canSend(Request.ID)){tell("На этом сервере нет совместимого мода «Город».");return false;}
        return true;
    }
    static void place(Settings s,BlockPos origin,int rot){
        if(ready())ClientPlayNetworking.send(new Request(false,origin,rot,s.copy()));
    }
    static void pave(){
        if(!ready())return;
        var c=MinecraftClient.getInstance();
        var hit=c.player.raycast(112,1.0f,false);
        if(!(hit instanceof BlockHitResult bh)||hit.getType()!=HitResult.Type.BLOCK){tell("Наведи прицел на полосу травы между участками.");return;}
        var pos=bh.getBlockPos();
        if(c.world.getBlockState(pos).isReplaceable())pos=pos.down();
        cancel();
        var fill=settings.copy();fill.network=0;
        ClientPlayNetworking.send(new Request(false,pos,0,fill,true));
    }
    static void fixLights(){
        if(!ready())return;
        var hit=MinecraftClient.getInstance().player.raycast(112,1.0f,false);
        if(!(hit instanceof BlockHitResult bh)||hit.getType()!=HitResult.Type.BLOCK){tell("Наведи прицел на висящий светильник.");return;}
        ClientPlayNetworking.send(new Request(false,bh.getBlockPos(),0,null,false,Request.LIGHTS,0));
    }
    static void redo(){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,0,null,false,Request.REDO,0));
    }
    static void simple(int op){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,0,null,false,op,0));
    }
    static void history(int tab,int page){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,tab,null,false,Request.LIST,page));
    }
    static void historyQuery(int tab,int page,String text,int category){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,tab,null,false,Request.LIST,page,text,category));
    }
    static void group(long id,String title){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,0,null,false,Request.GROUP,id,title,0));
    }
    private static int highlight;
    static void mark(HistoryPage.Row row){
        var m=row.area();
        var p=new Plan();p.set(0,0,0,"cyan_stained_glass");
        int y=row.site().getY();
        Ghost.show(p,new BlockPos(m.x0(),y,m.z0()),0,false);
        Ghost.mark(java.util.List.of(new Ghost.Box(-.05f,1.05f,-.05f,m.x1()-m.x0()+1.1f,Math.max(3,row.top()-y+1),m.z1()-m.z0()+1.1f,0xff51ffdd)));
        highlight=400;
    }
    static void select(long id){
        if(ready())ClientPlayNetworking.send(new Request(false,BlockPos.ORIGIN,0,null,false,Request.SELECT,id));
    }
    static void parking(){
        if(!ready())return;
        var hit=MinecraftClient.getInstance().player.raycast(112,1,false);
        if(hit.getType()!=HitResult.Type.BLOCK||!(hit instanceof BlockHitResult bh)){tell("Наведи прицел на асфальт внутри парковки.");return;}
        ClientPlayNetworking.send(new Request(false,bh.getBlockPos(),0,null,false,Request.PARKING,0));
    }
    static void connect(){
        var c=MinecraftClient.getInstance();
        if(!ready())return;
        var hit=c.player.raycast(112,1,false);
        if(hit.getType()!=HitResult.Type.BLOCK||!(hit instanceof BlockHitResult bh)){tell("Наведи прицел между выездом и дорогой.");return;}
        var p=bh.getBlockPos();if(c.world.getBlockState(p).isReplaceable())p=p.down();
        ClientPlayNetworking.send(new Request(false,p,0,null,false,Request.CONNECT,0));
    }
    static void startPaving(){
        if(!ready())return;
        cancel();paving=true;
        tell("ЛКМ — углы. 2 точки дают прямоугольник, 3–12 точек — многоугольник. ПКМ — заполнить. Backspace — убрать точку.");
    }
    private static void paintPreview(MinecraftClient c){
        if(corners.isEmpty()){Ghost.hide();return;}
        BlockPos at=corner(c),a=corners.getFirst();
        if(java.util.Objects.equals(hoverCorner,at)&&region!=null)return;
        hoverCorner=at;
        int n=Math.max(2,corners.size());region=new int[n*2];
        for(int i=0;i<n;i++){
            BlockPos p=i<corners.size()?corners.get(i):at==null?a:at;
            region[2*i]=p.getX()-a.getX();region[2*i+1]=p.getZ()-a.getZ();
        }
        try{
            var cells=AutoWalk.selected(c.world,a,region);areaSize=cells.size();
            var pins=new Plan();
            for(int i=0;i<region.length;i+=2)pins.set(region[i],0,region[i+1],"light_blue_concrete");
            Ghost.show(pins,a,0,true);Ghost.paving(cells);
        }catch(IllegalArgumentException ex){areaSize=-1;Ghost.hide();}
    }
    private static void areaClick(boolean confirm){
        var c=MinecraftClient.getInstance();
        if(!confirm){
            var at=corner(c);if(at==null)return;
            if(corners.size()>=12){tell("Уже 12 точек. ПКМ для укладки.");return;}
            if(!corners.isEmpty())at=at.withY(corners.getFirst().getY());
            if(!corners.contains(at))corners.add(at);
            region=null;paintPreview(c);return;
        }
        if(corners.isEmpty()){tell("Сначала укажи первый угол ЛКМ.");return;}
        paintPreview(c);
        if(areaSize<1){tell(areaSize<0?"Уменьши область до 256 × 256 блоков.":"В выделении нет свободной земли.");return;}
        var s=Catalog.fresh(1,settings.seed);s.bend=4;s.speed=3;s.route=region.clone();
        s.materials[12]=Buildings.palette(settings)[12];s.paveGap=0;
        ClientPlayNetworking.send(new Request(false,corners.getFirst(),0,s,true,Request.AREA,0));
        cancel();
    }
    static void startImport(){
        if(!ready())return;
        cancel();importing=true;
        tell("Выдели два противоположных угла земли левой кнопкой. Одинаковая высота углов включает подбор высоты.");
    }
    private static BlockPos corner(MinecraftClient c){
        if(c.player==null||c.world==null)return null;
        var hit=c.player.raycast(112,1,false);
        if(hit.getType()!=HitResult.Type.BLOCK||!(hit instanceof BlockHitResult bh))return null;
        var p=bh.getBlockPos();return c.world.getBlockState(p).isReplaceable()?p.down():p;
    }
    private static void importPreview(MinecraftClient c){
        BlockPos at=corner(c);
        if(java.util.Objects.equals(at,hoverCorner))return;
        hoverCorner=at;
        if(at==null){Ghost.hide();return;}
        int dx=firstCorner==null?0:at.getX()-firstCorner.getX(),dz=firstCorner==null?0:at.getZ()-firstCorner.getZ();
        if(Math.abs(dx)>=360||Math.abs(dz)>=360){Ghost.hide();return;}
        var edge=new Plan();
        edge.fill(0,0,0,dx,0,0,"light_blue_concrete");edge.fill(dx,0,0,dx,0,dz,"light_blue_concrete");
        edge.fill(0,0,dz,dx,0,dz,"light_blue_concrete");edge.fill(0,0,0,0,0,dz,"light_blue_concrete");
        Ghost.show(edge,firstCorner==null?at:firstCorner,0,true);
    }
    static void edit(){
        if(!ready())return;
        var hit=MinecraftClient.getInstance().player.raycast(112,1.0f,false);
        if(!(hit instanceof BlockHitResult bh)||hit.getType()!=HitResult.Type.BLOCK){tell("Наведи прицел на свою постройку.");return;}
        ClientPlayNetworking.send(new Request(false,bh.getBlockPos(),0,null,false,Request.OPEN,0));
    }
    static void replace(Request base){
        if(!ready())return;
        ClientPlayNetworking.send(new Request(false,base.origin(),base.rotation(),settings.copy(),false,Request.UPDATE,base.target()));
    }
    static void undo(){
        if(ready())ClientPlayNetworking.send(new Request(true,BlockPos.ORIGIN,0,null));
    }
    private static Plan joined,edgeSource;
    private static int links;
    private static BlockPos rawSite,snapped;
    private static Plan snapSource,riverPreview;
    private static int snapTurn;
    private static BlockPos edgePos;
    private static int edgeTurn,stationary,tiles,trimmed;
    private static void clearEdges(){
        reviewed=null;obstruction=missing="";locked=false;Ghost.mark(java.util.List.of());
        edgePos=null;edgeSource=joined=null;links=tiles=trimmed=stationary=0;
        Ghost.closure(java.util.Set.of());
        Ghost.paving(java.util.Set.of());
    }
    static void cancel(){
        ForestBrush.clear();
        clearEdges();
        highlight=0;inserting=false;insertAt=null;insertPlan=null;
        importing=paving=false;firstCorner=hoverCorner=null;corners.clear();region=null;areaSize=0;
        editing=false;pin=null;origin=null;plan=null;snapSource=riverPreview=null;Ghost.hide();
        fixed=new int[0];if(settings.edits.length==0)settings.route=new int[0];routeInvalid=false;
    }
    static void randomize(){
        settings.seed=ThreadLocalRandom.current().nextInt(0x1000000);
    }
    static void begin(){
        var c=MinecraftClient.getInstance();
        cancel();
        if(!ready())return;
        editing=true;
        rot=switch(c.player.getHorizontalFacing()){case WEST->1;case NORTH->2;case EAST->3;default->0;};
        regenerate();
        aim(c);
    }
    private static boolean inserting;
    private static RoadLinks.Patch insertPlan;
    private static BlockPos insertAt;
    static void startInsertion(){
        cancel();if(!ready())return;
        editing=inserting=true;rot=0;plan=new Plan();
        aim(MinecraftClient.getInstance());
    }
    private static void regenerate(){
        settings.clamp();
        try{
            routeError=null;
            if(path()&&settings.route.length==0){
                plan=new Plan();int half=(settings.ribbon()?settings.width:Streets.width(settings))/2;
                plan.fill(-half,0,0,half,0,0,"light_blue_concrete");
            }else if(settings.closed()&&settings.loop==1&&settings.route.length==2){
                // The second anchor is still a segment. Preview it so the third click can close a loop.
                Settings draft=settings.copy();
                draft.loop=0;
                plan=Projects.generate(draft);
            }else plan=Projects.generate(settings);
        }
        catch(Exception e){
            if(path()&&pin!=null){routeInvalid=true;routeError=e.getMessage();return;}
            cancel();tell(e instanceof IllegalArgumentException?e.getMessage():"Уменьши размеры проекта.");
        }
    }
    private static void tick(MinecraftClient c){
        PlantRenderer.check(c);
        if(highlight>0&&(c.world==null||--highlight==0)){highlight=0;Ghost.hide();}
        if(c.world==null || c.player==null){if(editing||importing||paving||ForestBrush.active())cancel();incoming=null;return;}
        while(open.wasPressed())if(c.currentScreen==null)requested=true;
        if(ForestBrush.tick(c,requested)){requested=false;return;}
        if(requested){
            requested=false;
            cancel();c.setScreen(new EditorScreen());return;
        }
        if(paving){if(c.currentScreen!=null||!c.player.isCreative())cancel();else paintPreview(c);return;}
        if(importing){
            if(c.currentScreen!=null||!c.player.isCreative())cancel();else importPreview(c);
            return;
        }
        if(!editing||c.currentScreen instanceof WheelScreen)return;
        if(c.currentScreen!=null || !c.player.isCreative()){cancel();return;}
        aim(c);
    }
    private static boolean locked;
    private static int checkTick;
    private static String missing="",obstruction="";
    private static Plan reviewed;
    private static BlockPos reviewedAt;
    private static int reviewedTurn;
    private static void inspect(MinecraftClient c,Plan p,boolean force){
        if(!force&&p==reviewed&&origin.equals(reviewedAt)&&rot==reviewedTurn&&(++checkTick%10)!=0)return;
        reviewed=p;reviewedAt=origin;reviewedTurn=rot;
        var boxes=new java.util.ArrayList<Ghost.Box>();
        var missingChunks=new java.util.HashSet<Long>();
        obstruction=missing="";
        int x0=p.minX(),x1=p.maxX(),z0=p.minZ(),z1=p.maxZ();
        BlockPos a=AutoWalk.at(origin,rot,x0,z0),b=AutoWalk.at(origin,rot,x1,z1);
        for(int i=Math.min(a.getX(),b.getX())>>4;i<=Math.max(a.getX(),b.getX())>>4;i++)
            for(int j=Math.min(a.getZ(),b.getZ())>>4;j<=Math.max(a.getZ(),b.getZ())>>4;j++)
                if(!c.world.getChunkManager().isChunkLoaded(i,j))
                    missingChunks.add(((long)i<<32)|(j&0xffffffffL));
        var absent=new java.util.HashSet<Long>();
        if(!missingChunks.isEmpty()||settings.ribbon())p.forEach((x,y,z,id)->{
            if(missingChunks.isEmpty()&&(!obstruction.isEmpty()||y<1))return;
            BlockPos pos=AutoWalk.at(origin,rot,x,z).up(y);
            long key=((long)(pos.getX()>>4)<<32)|((pos.getZ()>>4)&0xffffffffL);
            if(missingChunks.contains(key)){absent.add(key);return;}
            if(!settings.ribbon()||y<=0||!obstruction.isEmpty()||id.equals("cave_air"))return;
            var state=c.world.getBlockState(pos);
            if(state.isAir()||state.isReplaceable()||id.split("\\[",2)[0].equals(RoadLinks.name(state)))return;
            obstruction="Мешает "+state.getBlock().getName().getString()+" · "+pos.toShortString();
            boxes.add(new Ghost.Box(x-.08f,y-.08f,z-.08f,1.16f,1.16f,1.16f,0xffff3030));
            boxes.add(new Ghost.Box(x+.43f,y+1,z+.43f,.14f,10,.14f,0xffff3030));
        });
        if(!absent.isEmpty()){
            for(long key:absent){
                int dx=(int)(key>>32)*16-origin.getX(),dz=(int)key*16-origin.getZ();
                int u=Plan.rx(dx,dz,-rot),v=Plan.rz(dx,dz,-rot);
                u=Math.min(u,Plan.rx(dx+15,dz+15,-rot));v=Math.min(v,Plan.rz(dx+15,dz+15,-rot));
                boxes.add(new Ghost.Box(u,1.1f,v,16,2,16,0xffff7232));
            }
            int u=(x0+x1)/2,v=(z0+z1)/2;
            boxes.add(new Ghost.Box(u,1,v,1,16,1,0xff38efce));
            var mid=AutoWalk.at(origin,rot,u,v);
            missing="Не загружено чанков "+absent.size()+" · центр X "+mid.getX()+" Z "+mid.getZ();
        }
        Ghost.mark(boxes);
    }
    private static void aim(MinecraftClient c){
        if(locked&&origin!=null&&reviewed!=null){inspect(c,reviewed,false);return;}
        if(!editing || plan==null || c.player==null || c.world==null)return;
        HitResult hit=c.player.raycast(112,1.0f,settings.special());
        BlockPos at=null;
        if(hit.getType()==HitResult.Type.BLOCK && hit instanceof BlockHitResult bh){
            at=bh.getBlockPos();
            if(c.world.getBlockState(at).isReplaceable()&&(!settings.special()||c.world.getFluidState(at).isEmpty()))at=at.down();
        }
        if(inserting){
            if(pin!=null)at=pin;
            if(at==null){Ghost.hide();origin=insertAt=null;insertPlan=null;return;}
            if(!at.equals(insertAt)||++stationary%10==0){
                insertAt=at;insertPlan=new StreetJoin(c.world,at,0).insertion(true,settings.crosswalk);
                origin=insertPlan==null?null:at;
                if(origin==null){Ghost.hide();return;}
                plan=insertPlan.plan();Ghost.show(plan,origin,0,false);inspect(c,plan,true);
            }
            return;
        }
        if(path()&&pin!=null){
            rot=0;
            int[] line=fixed;
            routeInvalid=false;
            int n=fixed.length;
            if(at!=null&&n<24){
                int dx=at.getX()-pin.getX(),dz=at.getZ()-pin.getZ();
                int u=n>0?fixed[n-2]:0,v=n>0?fixed[n-1]:0;
                if(Math.abs(dx-u)<=1)dx=u;
                if(Math.abs(dz-v)<=1)dz=v;
                if(Math.hypot(dx-u,dz-v)>=2){
                    line=java.util.Arrays.copyOf(fixed,n+2);
                    line[n]=dx;line[n+1]=dz;
                    if(Math.abs(dx)>320||Math.abs(dz)>320||length(line)>540){
                        routeInvalid=true;line=fixed;
                    }
                }
            }
            if(!java.util.Arrays.equals(line,settings.route)){
                routeError=null;
                settings.route=line;regenerate();
            }
            if(routeError!=null)routeInvalid=true;
        }
        if(pin!=null && at!=null && points() && !path()){
            int dx=at.getX()-pin.getX(),dz=at.getZ()-pin.getZ();
            int len=Math.max(Math.abs(dx),Math.abs(dz));
            if(len>1){
                rot=Math.abs(dx)>Math.abs(dz)?(dx>0?3:1):(dz>0?0:2);
                if(settings.ribbon()){
                    len=Math.clamp(len+1,4,240);
                    if(len!=settings.depth){settings.depth=len;regenerate();}
                }else{
                    len=Math.clamp(len+1,12,320);
                    if(len!=settings.length){settings.length=len;regenerate();}
                }
            }
        }
        if(pin!=null)at=pin;
        if(at==null || plan==null){origin=null;clearEdges();Ghost.hide();return;}
        int dx=-centre();
        int dz=settings.mode==2?-(plan.minZ()+plan.maxZ())/2:0;
        origin=at.add(Plan.rx(dx,dz,rot),0,Plan.rz(dx,dz,rot));
        if(settings.mode==1&&!settings.special()&&!settings.path()&&settings.edits.length==0){
            if(plan!=snapSource||rot!=snapTurn||!origin.equals(rawSite)||stationary%20==18){
                snapSource=plan;snapTurn=rot;rawSite=origin;
                snapped=new StreetJoin(c.world,origin,rot).snap(settings);
            }
            origin=snapped;
        }
        if(settings.river()&&!settings.path()&&settings.edits.length==0){
            if(plan!=snapSource||rot!=snapTurn||!origin.equals(rawSite)||stationary%20==18){
                snapSource=plan;snapTurn=rot;rawSite=origin;
                var fit=RiverJoin.fit(c.world,origin,rot,settings);
                snapped=fit.site();riverPreview=fit.extend()?plan.fork():plan;fit.fill(riverPreview,settings);
            }
            origin=snapped;
            if(edgeSource!=plan||edgeTurn!=rot||!origin.equals(edgePos)){
                clearEdges();edgeSource=plan;edgePos=origin;edgeTurn=rot;
            }
            stationary++;
            Ghost.show(riverPreview,origin,rot,false);inspect(c,riverPreview,false);return;
        }
        if(edgeSource!=plan||edgeTurn!=rot||!origin.equals(edgePos)){
            clearEdges();edgeSource=plan;edgePos=origin;edgeTurn=rot;
        }
        if(!settings.special()&&(!path()||pin!=null&&settings.route.length>0)&&++stationary%20==3){
            joined=null;links=0;
            var scan=new StreetJoin(c.world,origin,rot);
            var stamp=StreetHub.stamp(scan,settings);
            if(stamp!=null){
                joined=new Plan();
                stamp.draw(joined,settings.crosswalk,null);links=stamp.openCount();
            }else{
                var corners=StreetCorner.find(scan,settings);
                for(var e:RoadLinks.ends(settings)){
                    if(corners.stream().anyMatch(corner->corner.owns(e)))continue;
                    var hub=StreetHub.incoming(scan,settings,e);
                    if(hub!=null){
                        if(joined==null)joined=plan.fork();
                        StreetEnds.open(joined,settings,e);
                        hub.draw(joined,settings.crosswalk,e);links++;continue;
                    }
                    var bridge=scan.ahead(settings,e);
                    if(bridge!=null){
                        if(joined==null)joined=plan.fork();
                        scan.bridge(joined,settings,e,bridge,false);links++;continue;
                    }
                    var bend=BendJoin.find(scan,settings,e);
                    if(bend!=null){
                        if(joined==null)joined=plan.fork();
                        bend.apply(joined,settings);links++;continue;
                    }
                    var joint=RoadLinks.probe(c.world,origin,rot,settings,e);
                    if(joint==null)continue;
                    if(settings.mode==2&&joint.center()<Streets.width(joint.through())/2-joint.through().walk)continue;
                    if(settings.mode==1&&settings.bend==0&&settings.length-1+joint.center()<=Streets.width(joint.through())/2)continue;
                    if(joined==null)joined=plan.fork();
                    StreetEnds.open(joined,settings,e);
                    RoadLinks.attach(joined,settings,joint);links++;
                }
                for(var corner:corners){
                    if(joined==null)joined=plan.fork();
                    corner.draw(scan,joined,settings,false);links++;
                }
                for(var side:scan.sides(settings)){
                    if(corners.stream().anyMatch(corner->corner.covers(side.link().end().z(),settings)))continue;
                    if(joined==null)joined=plan.fork();
                    if(StreetJoin.applySide(joined,settings,side))links++;
                }
                for(var axis:scan.crossings(settings)){
                    if(joined==null)joined=plan.fork();
                    Streets.cross(joined,settings,axis.street(),axis.centre());links++;
                }
            }
            if(!plan.gates.isEmpty()){
                if(joined==null)joined=plan.fork();
                links+=new Driveways(c.world,joined,origin,rot,null).connect();
            }
            if(joined!=null)StreetLights.prune(joined);
            var added=settings.mode==5?java.util.Set.<Seams.Cell>of():AutoWalk.find(c.world,joined==null?plan:joined,settings,origin,rot,false);
            tiles=added.size();Ghost.paving(added);
            if(stationary==3&&(settings.building()&&settings.mode!=2||settings.mode==4&&!settings.ribbon()||Parts.hasBuildings(settings))){
                var cache=new java.util.HashMap<RoadCut.Cell,String>();
                var area=RoadCut.find((x,z)->cache.computeIfAbsent(new RoadCut.Cell(x,z),key->{
                    if(x< -510||x>510||z< -510||z>510)return "";
                    var atBlock=AutoWalk.at(origin,rot,x,z);
                    if(!c.world.isChunkLoaded(atBlock))return "";
                    var state=c.world.getBlockState(atBlock);
                    return state.hasBlockEntity()||!state.getFluidState().isEmpty()?"":RoadLinks.name(state);
                }),(x,z)->!plan.get(x,0,z).equals("air"),plan.minX(),plan.minZ(),plan.maxX(),plan.maxZ());
                var orange=new java.util.HashSet<Seams.Cell>();
                for(var pt:area.keySet())orange.add(new Seams.Cell(pt.x(),pt.z()));
                trimmed=area.size();Ghost.closure(orange);
            }
        }
        Ghost.show(joined==null?plan:joined,origin,rot,settings.mode==1&&!settings.special()||settings.ribbon());
        inspect(c,joined==null?plan:joined,false);
    }
    private static double length(int[] line){
        int x=0,z=0;
        double total=0;
        for(int i=0;i<line.length;i+=2){
            total+=Math.hypot(line[i]-x,line[i+1]-z);
            x=line[i];z=line[i+1];
        }
        return total;
    }
    private static boolean controlling(){
        var c=MinecraftClient.getInstance();
        return editing && c.currentScreen==null && c.player!=null && c.world!=null;
    }
    private static void confirm(){
        if(origin==null){tell(inserting?"Наведи прицел на асфальт в центре пересечения.":"Наведи прицел на землю.");return;}
        if(path()&&(pin==null||settings.route.length==0)){tell("Поставь начало ЛКМ и укажи конец маршрута.");return;}
        if(settings.closed()&&settings.loop==1&&settings.route.length<4){
            tell("Для кольца укажи минимум три точки.");return;
        }
        if(routeInvalid){tell(routeError!=null?routeError:"Точка слишком далеко. Сократи маршрут.");return;}
        inspect(MinecraftClient.getInstance(),reviewed==null?plan:reviewed,true);
        if(!missing.isEmpty()){
            locked=true;tell(missing+". Концы закреплены. После загрузки нажми ПКМ.");return;
        }
        if(inserting){
            ClientPlayNetworking.send(new Request(false,origin,0,settings.copy(),false,Request.INSERT,0));
            cancel();return;
        }
        place(settings,origin,rot);
        if(settings.building()&&settings.interior)settings.roomSeed++;
        save();
        int last=rot;cancel();
        if(settings.repeated){
            begin();
            if(!points()){rot=last;aim(MinecraftClient.getInstance());}
        }
    }
    public static boolean scroll(double dy){
        if(ForestBrush.controlling())return ForestBrush.scroll(dy);
        if(!controlling() || dy==0)return false;
        if(locked||inserting)return true;
        int step=dy>0?1:-1;
        if(settings.mode==1){
            if(path()||pin!=null&&points())Transport.resize(settings,step);
            else settings.length+=step*4;
        }else if(settings.mode==4){
            if(settings.ribbon()&&pin==null&&!path())settings.depth+=step*4;
            else settings.width+=step*2;
        }else if(settings.mode==5)Forest.resize(settings,step);else settings.floors+=step;
        regenerate();aim(MinecraftClient.getInstance());return true;
    }
    private static void addPoint(){
        if(inserting){pin=pin==null?origin:null;return;}
        if(pin==null&&origin!=null){
            int dx=centre();
            int dz=settings.mode==2?(plan.minZ()+plan.maxZ())/2:0;
            pin=origin.add(Plan.rx(dx,dz,rot),0,Plan.rz(dx,dz,rot));
        }else if(pin!=null){
            if(path()){
                if(routeInvalid)tell(routeError!=null?routeError:"Укороти маршрут до 540 блоков.");
                else if(settings.closed()&&settings.loop==2)tell("Укажи край круга и нажми ПКМ.");
                else if(fixed.length>=24)tell("Уже 12 отрезков. ПКМ завершает маршрут.");
                else if(settings.route.length>fixed.length)fixed=settings.route.clone();
            }else pin=null;
        }
        aim(MinecraftClient.getInstance());
    }
    private static void back(){
        if(path()&&pin!=null){
            if(fixed.length>0)fixed=java.util.Arrays.copyOf(fixed,fixed.length-2);
            else {pin=null;settings.route=new int[0];routeInvalid=false;regenerate();}
            aim(MinecraftClient.getInstance());
        }
    }
    public static boolean click(int button,int action){
        if(ForestBrush.controlling()&&button<=1)return ForestBrush.click(button,action);
        if(paving&&button<=1&&MinecraftClient.getInstance().currentScreen==null){
            if(action==GLFW.GLFW_PRESS)areaClick(button==1);
            return true;
        }
        if(importing&&button<=1&&MinecraftClient.getInstance().currentScreen==null){
            if(action==GLFW.GLFW_PRESS){
                if(button==1){cancel();return true;}
                var at=corner(MinecraftClient.getInstance());if(at==null){tell("Наведи прицел на угол участка.");return true;}
                if(firstCorner==null){firstCorner=at;hoverCorner=null;}
                else{
                    ClientPlayNetworking.send(new Request(false,firstCorner,0,null,false,Request.IMPORT,at.asLong()));
                    cancel();
                }
            }
            return true;
        }
        if(!controlling() || button>1)return false;
        if(action==GLFW.GLFW_PRESS){
            aim(MinecraftClient.getInstance());
            if(button==1)confirm();else if(locked)locked=false;else addPoint();
        }
        return true;
    }
    static String[] wheelOptions(){
        boolean lane=path()||pin!=null&&points(),road=settings.mode==1;
        String unit=settings.mode==5?"Размер":road?(lane?Transport.unit(settings):"Длина"):settings.mode==4?(settings.ribbon()&&!lane?"Длина":"Ширина"):"Этаж";
        return new String[]{"Редактор","Вариант",unit+" +",path()?"Назад":"Повернуть",
            "Выйти",path()?"Точка":pin!=null?"Снять":"Привязать",unit+" −","Отменить"};
    }
    static void wheel(int i){
        if(!controlling())return;
        switch(i){
            case 0 -> {cancel();MinecraftClient.getInstance().setScreen(new EditorScreen());}
            case 1 -> {randomize();regenerate();aim(MinecraftClient.getInstance());}
            case 2 -> scroll(1);
            case 3 -> {if(path())back();else {rot=(rot+1)&3;aim(MinecraftClient.getInstance());}}
            case 4 -> cancel();
            case 5 -> addPoint();
            case 6 -> scroll(-1);
            case 7 -> undo();
        }
    }
    public static boolean key(int key,int action,int mods){
        if(ForestBrush.controlling())return ForestBrush.key(key,action,mods);
        if(paving&&key==GLFW.GLFW_KEY_BACKSPACE&&action==GLFW.GLFW_PRESS){
            if(!corners.isEmpty())corners.removeLast();
            region=null;areaSize=0;paintPreview(MinecraftClient.getInstance());return true;
        }
        if((importing||paving)&&key==GLFW.GLFW_KEY_ESCAPE&&action==GLFW.GLFW_PRESS){cancel();return true;}
        if(!controlling())return false;
        if(locked&&action==GLFW.GLFW_PRESS){
            if(key==GLFW.GLFW_KEY_ESCAPE)cancel();
            else if(key==GLFW.GLFW_KEY_BACKSPACE)locked=false;
            else if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)confirm();
            return key==GLFW.GLFW_KEY_ESCAPE||key==GLFW.GLFW_KEY_BACKSPACE||key==GLFW.GLFW_KEY_ENTER;
        }
        if(pin!=null&&!points()&&(action==GLFW.GLFW_PRESS||action==GLFW.GLFW_REPEAT)){
            int a=key==GLFW.GLFW_KEY_UP?1:key==GLFW.GLFW_KEY_DOWN?-1:0;
            int b=key==GLFW.GLFW_KEY_RIGHT?1:key==GLFW.GLFW_KEY_LEFT?-1:0;
            if(a!=0||b!=0){
                var c=MinecraftClient.getInstance();
                var f=c.player.getHorizontalFacing();
                int step=(mods&GLFW.GLFW_MOD_SHIFT)!=0?5:1;
                pin=pin.add(step*(a*f.getOffsetX()-b*f.getOffsetZ()),0,step*(a*f.getOffsetZ()+b*f.getOffsetX()));
                aim(c);return true;
            }
        }
        if(action!=GLFW.GLFW_PRESS)return false;
        switch(key){
            case GLFW.GLFW_KEY_ESCAPE -> cancel();
            case GLFW.GLFW_KEY_R -> {if(!path()&&!inserting)wheel(3);}
            case GLFW.GLFW_KEY_V -> wheel(1);
            case GLFW.GLFW_KEY_LEFT_ALT -> MinecraftClient.getInstance().setScreen(new WheelScreen());
            case GLFW.GLFW_KEY_BACKSPACE -> back();
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER -> confirm();
            case GLFW.GLFW_KEY_Y -> {if((mods&GLFW.GLFW_MOD_CONTROL)==0)return false;redo();}
            case GLFW.GLFW_KEY_Z -> {if((mods&GLFW.GLFW_MOD_CONTROL)==0)return false;if((mods&GLFW.GLFW_MOD_SHIFT)!=0)redo();else undo();}
            default -> {return false;}
        }
        return true;
    }
    private static void hud(DrawContext ctx){
        if(ForestBrush.controlling()){ForestBrush.hud(ctx);return;}
        if(paving){
            var c=MinecraftClient.getInstance();int x=ctx.getScaledWindowWidth()/2,y=ctx.getScaledWindowHeight()-74;
            String title=corners.isEmpty()?"Тротуар  ·  ЛКМ по первому углу":(corners.size()<3?"Прямоугольник":"Многоугольник")+"   "+corners.size()+" / 12   "+(areaSize<0?"Слишком большой":areaSize+" бл.");
            ctx.fill(x-162,y,x+162,y+29,0xe6090d17);
            ctx.drawCenteredTextWithShadow(c.textRenderer,title,x,y+5,0xff57f5d0);
            ctx.drawCenteredTextWithShadow(c.textRenderer,"ЛКМ угол   ПКМ плитка   Backspace назад   Esc выход",x,y+17,0xffffffff);
            return;
        }
        if(importing){
            var c=MinecraftClient.getInstance();int x=ctx.getScaledWindowWidth()/2,y=ctx.getScaledWindowHeight()-74;
            String title=firstCorner==null?"Импорт  ·  ЛКМ по первому углу":"ЛКМ по второму углу";
            if(firstCorner!=null&&hoverCorner!=null)title+="   "+(1+Math.abs(firstCorner.getX()-hoverCorner.getX()))+" × "+(1+Math.abs(firstCorner.getZ()-hoverCorner.getZ()))+"   "+(firstCorner.getY()==hoverCorner.getY()?"Высота авто":"Высота "+(Math.abs(firstCorner.getY()-hoverCorner.getY())+1));
            ctx.fill(x-155,y,x+155,y+29,0xe6090d17);
            ctx.drawCenteredTextWithShadow(c.textRenderer,title,x,y+5,0xffa8c4ff);
            ctx.drawCenteredTextWithShadow(c.textRenderer,"По углам основания   ·   Esc или ПКМ для выхода",x,y+17,0xffffffff);
            return;
        }
        if(!controlling()||plan==null)return;
        var c=MinecraftClient.getInstance();
        String title=switch(settings.mode){
            case 1->settings.closed()&&settings.loop==1?"Кольцо    /    точек "+(pin==null?0:1+settings.route.length/2)+"    /    полос "+settings.lanes:
                settings.closed()&&settings.loop==2?"Круг    /    радиус "+(int)Math.round(length(settings.route))+"   /   полос "+settings.lanes:(settings.special()?Transport.name(settings):ROADS[settings.bend])+"   /   "+(path()?(int)Math.round(length(settings.route)):Streets.length(settings))
                    +" × "+Streets.width(settings)+(settings.special()?"":"   /   полос "+settings.lanes)+(path()?"   /   отрезков "+settings.route.length/2+" из 12":"");
            case 2->"Квартал   /   4 участка   /   до "+settings.floors+" эт.";
            case 3->Catalog.label(settings)+"   /   "+settings.floors+" эт.   /   "+settings.width+" × "+settings.depth;
            case 5->Catalog.label(settings)+(Forest.active(settings)?"   /   высота "+Forest.current(settings).height(settings)+" бл.":"   /   размер "+(settings.detail+1))+"   /   "+settings.rowCount*(settings.density+1)+" шт.";
            case 4->Catalog.label(settings)+"   /   "+settings.width+" × "+(path()?(int)Math.round(length(settings.route)):settings.depth)
                +(path()?"   /   отрезков "+settings.route.length/2+" из 12":"");
            default->STYLES[settings.style]+"   /   "+settings.floors+" эт."+(settings.rowCount>1?"   /   домов "+settings.rowCount:"");
        };
        if(settings.mode==1&&plan==snapSource&&origin!=null&&!origin.equals(rawSite))title+="   /   по оси";
        if(links>0)title+="   /   примыкания "+links;
        if(trimmed>0)title+="   /   §6обрезка дороги§r";
        if(tiles>0)title+="   /   тротуар +"+tiles+" бл.";
        if(settings.repeated)title+="   /   Серия";
        String hint=origin==null?"Наведи прицел на поверхность":
            routeInvalid?routeError!=null?routeError:"Точка слишком далеко · сократи маршрут":
            settings.closed()&&settings.loop==2?(pin==null?"ЛКМ центр круга":"Укажи радиус   ПКМ строить   Backspace назад"):
            settings.closed()&&settings.loop==1?(pin==null?"ЛКМ начало кольца":settings.route.length<4?"ЛКМ добавь точку   Для кольца нужно хотя бы три":"ЛКМ точка   ПКМ замкнуть кольцо   Backspace назад"):
            path()?(pin==null?"ЛКМ начать маршрут":"ЛКМ точка   ПКМ строить   Backspace назад"):
            pin==null?"ЛКМ закрепить   ПКМ строить":points()?
            "Укажи конец участка   ПКМ строить":"Стрелки сдвиг   ЛКМ снять   ПКМ строить";
        hint+="   Alt меню   Esc выход";
        if(inserting){
            title=insertPlan==null?"Врезка · наведи на асфальт в центре узла":insertPlan.plan().features.keySet().iterator().next()+" · по оси улицы";
            hint=(pin==null?"ЛКМ закрепить":"ЛКМ снять")+"   ПКМ вставить   Esc выход";
        }
        if(locked)hint="ПКМ повторить    ЛКМ изменить точки    Esc выход";
        if(locked&&missing.isEmpty())title="§aУчасток загружен · точки сохранены";
        if(!missing.isEmpty())title="§6"+missing;
        else if(!obstruction.isEmpty())title="§c"+obstruction;
        int x=ctx.getScaledWindowWidth()/2,y=ctx.getScaledWindowHeight()-74;
        var mat=ctx.getMatrices();
        mat.pushMatrix();
        int w=18+Math.max(c.textRenderer.getWidth(title),c.textRenderer.getWidth(hint));
        float factor=Math.min(1f,(ctx.getScaledWindowWidth()-8f)/w);
        mat.translate(x,y);mat.scale(factor,factor);
        ctx.fill(-w/2,0,w/2,29,0xe6090d17);ctx.fill(-w/2,0,-w/2+2,29,0xff879cfa);
        ctx.drawCenteredTextWithShadow(c.textRenderer,title,0,5,0xffa8c4ff);
        ctx.drawCenteredTextWithShadow(c.textRenderer,hint,0,16,0xffffffff);
        mat.popMatrix();
    }
}
