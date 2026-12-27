package ru.gorod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Only sent server to client, in order, immediately before opening a captured region. */
record RegionPiece(long job,int part,int[] points) implements CustomPacketPayload {
    static final int LIMIT=32000;
    static final Type<RegionPiece> ID=new Type<>(Identifier.fromNamespaceAndPath("gorod","region_v1"));
    static final StreamCodec<RegistryFriendlyByteBuf,RegionPiece> CODEC=StreamCodec.ofMember(RegionPiece::write,RegionPiece::read);
    public Type<RegionPiece> type(){return ID;}
    private void write(RegistryFriendlyByteBuf b){
        b.writeLong(job);b.writeVarInt(part);b.writeVarInt(points.length);
        for(int i=0;i<points.length;i+=2){b.writeInt(points[i]);b.writeVarInt(points[i+1]);}
    }
    private static RegionPiece read(RegistryFriendlyByteBuf b){
        long job=b.readLong();int part=b.readVarInt(),n=b.readVarInt();
        if(n<2||n>LIMIT||(n&1)!=0||part<0||part>16)throw new IllegalArgumentException("Invalid region");
        int[] points=new int[n];for(int i=0;i<n;i+=2){points[i]=b.readInt();points[i+1]=b.readVarInt();}
        return new RegionPiece(job,part,points);
    }
}