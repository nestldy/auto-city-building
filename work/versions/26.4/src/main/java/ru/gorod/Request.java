package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

record Request(boolean undo, BlockPos origin, int rotation, Settings settings,boolean repair,int action,long target,String query,int category) implements CustomPacketPayload {
    Request(boolean undo,BlockPos origin,int rotation,Settings settings,boolean repair,int action,long target){
        this(undo,origin,rotation,settings,repair,action,target,"",0);
    }
    static final int BUILD=0,REDO=1,OPEN=2,UPDATE=3,LIGHTS=4,LIST=5,SELECT=6,IMPORT=7,CAPTURED=8,CAPS=9,CONNECT=10,AREA=11,TREES=12,PARKING=13,INSERT=14,GROUP=15,FOREST=16;
    Request(boolean undo,BlockPos origin,int rotation,Settings settings,boolean repair){this(undo,origin,rotation,settings,repair,BUILD,0);}
    Request(boolean undo,BlockPos origin,int rotation,Settings settings){this(undo,origin,rotation,settings,false);}
    static final Type<Request> ID=new Type<>(Identifier.fromNamespaceAndPath("gorod","place_v14"));
    static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.ofMember(Request::write,Request::read);
    public Type<Request> type(){return ID;}
    private void write(RegistryFriendlyByteBuf buf){
        buf.writeBoolean(undo);
        if(undo)return;
        buf.writeByte(action);
        if(action==REDO||action==CAPS||action==TREES)return;
        if(action==LIST||action==SELECT||action==GROUP){
            buf.writeLong(target);buf.writeByte(rotation);
            if(action!=SELECT){buf.writeUtf(query,64);buf.writeByte(category);}
            return;
        }
        if(action==FOREST){
            buf.writeBlockPos(origin);buf.writeByte(settings.forestMargin);
            buf.writeShort(settings.forestSites.length);
            for(int value:settings.forestSites)buf.writeShort(value);
            return;
        }
        if(action==IMPORT){buf.writeBlockPos(origin);buf.writeLong(target);return;}
        if(action==OPEN||action==LIGHTS||action==CONNECT||action==PARKING){buf.writeBlockPos(origin);return;}
        buf.writeLong(target);
        buf.writeBoolean(repair);buf.writeBlockPos(origin);buf.writeByte(rotation);
        Settings s=settings;
        buf.writeInt(s.seed);
        for(int i:new int[]{s.mode,s.style,s.shape,s.floors,s.width,s.depth,s.roof,s.mural,s.lanes,s.walk,s.bend,s.marking,s.speed,s.rowCount,s.gap,s.pitch,s.windows,s.frame,s.cornice,s.rail,s.porch,s.corners,s.sidewalk,s.lamp,s.spacing,s.tree,s.planting,s.grass,s.divider,s.radius,
                s.service,s.theme,s.ground,s.attic,s.terrace,s.balconyStep,s.paving,s.pathWidth,s.pattern,
                s.layout,s.amenity,s.density,s.plots[0],s.plots[1],s.plots[2],s.plots[3],s.detail,s.clearX,s.clearZ,s.paveGap,s.clearance})buf.writeByte(i);
        for(boolean b:new boolean[]{s.balconies,s.lights,s.trees,s.crosswalk,s.mix,s.scaffold,s.fixtures,
                s.interior,s.signs,s.canopy,s.benches,s.beds,s.edge,s.repeated,s.curves,s.separate,s.cars,s.machines,s.safety})buf.writeBoolean(b);
        buf.writeByte(s.design);buf.writeByte(s.court);buf.writeByte(s.courtDepth);
        buf.writeByte(s.arrangement);buf.writeByte(s.sections);buf.writeByte(s.spacingHomes);
        buf.writeByte(s.network);buf.writeByte(s.variant);buf.writeByte(s.tracks);buf.writeByte(s.waterWidth);buf.writeByte(s.waterDepth);buf.writeByte(s.deckHeight);buf.writeByte(s.span);
        buf.writeByte(s.bridgeStyle);buf.writeByte(s.loop);buf.writeShort(s.nature);buf.writeBoolean(s.replace);buf.writeInt(s.roomSeed);
        buf.writeByte(s.phaseDirection);buf.writeByte(s.stripePhase);buf.writeByte(s.lampPhase);
        buf.writeBoolean(s.approaches);buf.writeBoolean(s.autoProfile);buf.writeBoolean(s.bufferStops);
        buf.writeBoolean(s.stairs);buf.writeBoolean(s.woodland);
        buf.writeByte(s.forestMix);buf.writeByte(s.forestMin);buf.writeByte(s.forestMax);buf.writeByte(s.forestMargin);
        for(int i=0;i<Settings.SLOTS;i++){buf.writeByte(s.fronts[i]);buf.writeByte(s.heights[i]);}
        for(int i=0;i<4;i++){buf.writeByte(s.services[i]);buf.writeByte(s.frontVariants[i]);buf.writeByte(s.yards[i]);}
        buf.writeShort(s.space);buf.writeByte(s.treeHeight);buf.writeByte(s.treeSpan);
        buf.writeShort(s.length);
        buf.writeByte(s.route.length);
        for(int point:s.route)buf.writeShort(point);
        buf.writeVarInt(s.edits.length);
        for(int v:s.edits)buf.writeShort(v);
        for(String mat:s.materials)buf.writeUtf(mat,80);
    }
    private static Request read(RegistryFriendlyByteBuf buf){
        if(buf.readBoolean())return new Request(true,BlockPos.ZERO,0,null);
        int action=buf.readUnsignedByte();
        if(action==LIST||action==SELECT||action==GROUP){
            long key=buf.readLong();
            if(action!=SELECT)return new Request(false,BlockPos.ZERO,buf.readUnsignedByte(),null,false,action,key,buf.readUtf(64),buf.readUnsignedByte());
            return new Request(false,BlockPos.ZERO,buf.readUnsignedByte(),null,false,action,key);
        }
        if(action==FOREST){
            BlockPos site=buf.readBlockPos();
            Settings s=Catalog.fresh(5,0);
            s.woodland=true;s.forestMargin=buf.readUnsignedByte();
            int n=buf.readUnsignedShort();
            Woodland.checkLength(n,s.forestMargin);
            s.forestSites=new int[n];
            for(int i=0;i<n;i++)s.forestSites[i]=buf.readShort();
            s.space=Forest.START+s.forestSites[3];s.clamp();
            return new Request(false,site,0,s,false,action,0);
        }
        if(action==IMPORT)return new Request(false,buf.readBlockPos(),0,null,false,action,buf.readLong());
        if(action==REDO||action==CAPS||action==TREES)return new Request(false,BlockPos.ZERO,0,null,false,action,0);
        if(action==OPEN||action==LIGHTS||action==CONNECT||action==PARKING)return new Request(false,buf.readBlockPos(),0,null,false,action,0);
        if(action!=UPDATE&&action!=BUILD&&action!=CAPTURED&&action!=AREA&&action!=INSERT)throw new IllegalArgumentException();
        long target=buf.readLong();
        boolean repair=buf.readBoolean();
        BlockPos pos=buf.readBlockPos();
        int r=buf.readUnsignedByte()&3;
        Settings s=new Settings();
        s.seed=buf.readInt();s.mode=buf.readUnsignedByte();s.style=buf.readUnsignedByte();
        s.shape=buf.readUnsignedByte();s.floors=buf.readUnsignedByte();s.width=buf.readUnsignedByte();
        s.depth=buf.readUnsignedByte();s.roof=buf.readUnsignedByte();s.mural=buf.readUnsignedByte();
        s.lanes=buf.readUnsignedByte();s.walk=buf.readUnsignedByte();
        s.bend=buf.readUnsignedByte();s.marking=buf.readUnsignedByte();
        s.speed=buf.readUnsignedByte();s.rowCount=buf.readUnsignedByte();s.gap=buf.readUnsignedByte();
        s.pitch=buf.readUnsignedByte();s.windows=buf.readUnsignedByte();s.frame=buf.readUnsignedByte();
        s.cornice=buf.readUnsignedByte();s.rail=buf.readUnsignedByte();s.porch=buf.readUnsignedByte();s.corners=buf.readUnsignedByte();
        s.sidewalk=buf.readUnsignedByte();s.lamp=buf.readUnsignedByte();s.spacing=buf.readUnsignedByte();
        s.tree=buf.readUnsignedByte();s.planting=buf.readUnsignedByte();s.grass=buf.readUnsignedByte();
        s.divider=buf.readUnsignedByte();s.radius=buf.readUnsignedByte();
        s.service=buf.readUnsignedByte();s.theme=buf.readUnsignedByte();
        s.ground=buf.readUnsignedByte();s.attic=buf.readUnsignedByte();s.terrace=buf.readUnsignedByte();
        s.balconyStep=buf.readUnsignedByte();s.paving=buf.readUnsignedByte();s.pathWidth=buf.readUnsignedByte();
        s.pattern=buf.readUnsignedByte();s.layout=buf.readUnsignedByte();s.amenity=buf.readUnsignedByte();s.density=buf.readUnsignedByte();
        for(int i=0;i<4;i++)s.plots[i]=buf.readUnsignedByte();
        s.detail=buf.readUnsignedByte();s.clearX=buf.readUnsignedByte();s.clearZ=buf.readUnsignedByte();s.paveGap=buf.readUnsignedByte();s.clearance=buf.readUnsignedByte();
        s.balconies=buf.readBoolean();s.lights=buf.readBoolean();s.trees=buf.readBoolean();
        s.crosswalk=buf.readBoolean();s.mix=buf.readBoolean();
        s.scaffold=buf.readBoolean();s.fixtures=buf.readBoolean();
        s.interior=buf.readBoolean();s.signs=buf.readBoolean();s.canopy=buf.readBoolean();s.benches=buf.readBoolean();
        s.beds=buf.readBoolean();s.edge=buf.readBoolean();s.repeated=buf.readBoolean();s.curves=buf.readBoolean();s.separate=buf.readBoolean();s.cars=buf.readBoolean();s.machines=buf.readBoolean();s.safety=buf.readBoolean();
        s.design=buf.readUnsignedByte();s.court=buf.readUnsignedByte();s.courtDepth=buf.readUnsignedByte();
        s.arrangement=buf.readUnsignedByte();s.sections=buf.readUnsignedByte();s.spacingHomes=buf.readUnsignedByte();
        s.network=buf.readUnsignedByte();s.variant=buf.readUnsignedByte();s.tracks=buf.readUnsignedByte();s.waterWidth=buf.readUnsignedByte();s.waterDepth=buf.readUnsignedByte();s.deckHeight=buf.readUnsignedByte();s.span=buf.readUnsignedByte();
        s.bridgeStyle=buf.readUnsignedByte();s.loop=buf.readUnsignedByte();s.nature=buf.readUnsignedShort();s.replace=buf.readBoolean();s.roomSeed=buf.readInt();
        s.phaseDirection=buf.readByte();s.stripePhase=buf.readUnsignedByte();s.lampPhase=buf.readUnsignedByte();
        s.approaches=buf.readBoolean();s.autoProfile=buf.readBoolean();s.bufferStops=buf.readBoolean();
        s.stairs=buf.readBoolean();s.woodland=buf.readBoolean();
        s.forestMix=buf.readUnsignedByte();s.forestMin=buf.readUnsignedByte();s.forestMax=buf.readUnsignedByte();s.forestMargin=buf.readUnsignedByte();
        for(int i=0;i<Settings.SLOTS;i++){s.fronts[i]=buf.readUnsignedByte();s.heights[i]=buf.readUnsignedByte();}
        for(int i=0;i<4;i++){s.services[i]=buf.readUnsignedByte();s.frontVariants[i]=buf.readUnsignedByte();s.yards[i]=buf.readUnsignedByte();}
        s.space=buf.readUnsignedShort();s.treeHeight=buf.readUnsignedByte();s.treeSpan=buf.readUnsignedByte();
        s.length=buf.readUnsignedShort();
        s.route=new int[Math.min(buf.readUnsignedByte(),24)];
        for(int i=0;i<s.route.length;i++)s.route[i]=buf.readShort();
        int count=buf.readVarInt();
        if(count<0||count>Parts.MAX||count%Parts.N!=0)throw new IllegalArgumentException();
        s.edits=new int[count];for(int i=0;i<count;i++)s.edits[i]=buf.readShort();
        for(int i=0;i<16;i++)s.materials[i]=buf.readUtf(80);
        s.clamp();
        return new Request(false,pos,r,s,repair,action,target);
    }
}
