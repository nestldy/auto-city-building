package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;

record PlantPacket(long job,BlockPos at,int turn,int time,Plant plant) implements CustomPacketPayload {
    static final Type<PlantPacket> ID=new Type<>(Identifier.fromNamespaceAndPath("gorod","machinery_v1"));
    static final StreamCodec<RegistryFriendlyByteBuf,PlantPacket> CODEC=StreamCodec.ofMember(PlantPacket::write,PlantPacket::read);
    public Type<PlantPacket> type(){return ID;}
    private void write(RegistryFriendlyByteBuf b){
        b.writeLong(job);b.writeBlockPos(at);b.writeByte(turn);b.writeInt(time);b.writeBoolean(plant!=null);
        if(plant==null)return;
        b.writeInt(plant.stage());b.writeInt(plant.foot());b.writeInt(plant.roof());b.writeInt(plant.work());b.writeInt(plant.done());b.writeInt(plant.end());
        b.writeVarInt(plant.tracks().size());
        for(var t:plant.tracks()){
            b.writeByte(t.type());b.writeFloat(t.x());b.writeFloat(t.z());b.writeFloat(t.span());b.writeFloat(t.height());b.writeByte(t.index());
            b.writeVarInt(t.keys().size());
            for(var k:t.keys()){b.writeInt(k.t());b.writeFloat(k.x());b.writeFloat(k.y());b.writeFloat(k.z());b.writeInt(k.color());}
        }
    }
    static float number(RegistryFriendlyByteBuf b,int max){
        float v=b.readFloat();if(!Float.isFinite(v)||Math.abs(v)>max)throw new IllegalArgumentException("Invalid equipment");
        return v;
    }
    private static PlantPacket read(RegistryFriendlyByteBuf b){
        long id=b.readLong();BlockPos pos=b.readBlockPos();int turn=b.readUnsignedByte()&3,time=b.readInt();
        if(!b.readBoolean())return new PlantPacket(id,pos,turn,time,null);
        int start=b.readInt(),foot=b.readInt(),roof=b.readInt(),work=b.readInt(),done=b.readInt(),end=b.readInt();
        int n=b.readVarInt();
        if(n<0||n>10||start<1||start>foot||foot>roof||roof>work||work>done||done>end||end>8000)throw new IllegalArgumentException("Invalid timing");
        var list=new ArrayList<Plant.Track>();
        for(int i=0;i<n;i++){
            int kind=b.readUnsignedByte();float x=number(b,8000),z=number(b,8000),span=number(b,1600),h=number(b,500);
            int index=b.readUnsignedByte(),size=b.readVarInt();
            if(size<0||size>2400||index>4||kind>Plant.CONE||span<0||h<0)throw new IllegalArgumentException("Invalid tracks");
            var points=new ArrayList<Plant.Key>();
            for(int j=0;j<size;j++)points.add(new Plant.Key(b.readInt(),number(b,1024),number(b,512),number(b,1024),b.readInt()));
            list.add(new Plant.Track(kind,x,z,span,h,index,points));
        }
        return new PlantPacket(id,pos,turn,time,new Plant(start,foot,roof,work,done,end,list));
    }
}