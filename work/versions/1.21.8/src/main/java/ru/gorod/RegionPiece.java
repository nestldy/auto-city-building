package ru.gorod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Only sent server to client, in order, immediately before opening a captured region. */
record RegionPiece(long job,int part,int[] points) implements CustomPayload {
    static final int LIMIT=32000;
    static final Id<RegionPiece> ID=new Id<>(Identifier.of("gorod","region_v1"));
    static final PacketCodec<RegistryByteBuf,RegionPiece> CODEC=PacketCodec.of(RegionPiece::write,RegionPiece::read);
    public Id<RegionPiece> getId(){return ID;}
    private void write(RegistryByteBuf b){
        b.writeLong(job);b.writeVarInt(part);b.writeVarInt(points.length);
        for(int i=0;i<points.length;i+=2){b.writeInt(points[i]);b.writeVarInt(points[i+1]);}
    }
    private static RegionPiece read(RegistryByteBuf b){
        long job=b.readLong();int part=b.readVarInt(),n=b.readVarInt();
        if(n<2||n>LIMIT||(n&1)!=0||part<0||part>16)throw new IllegalArgumentException("Invalid region");
        int[] points=new int[n];for(int i=0;i<n;i+=2){points[i]=b.readInt();points[i+1]=b.readVarInt();}
        return new RegionPiece(job,part,points);
    }
}