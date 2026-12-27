package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

record HistoryPage(int tab,int page,int total,int done,int undone,List<Row> rows) implements CustomPayload {
    static final int PAGE=7;
    record Row(long id,String title,int icon,BlockPos site,long time,int count,boolean live,boolean edit,boolean imported){}
    static final Id<HistoryPage> ID=new Id<>(Identifier.of("gorod","history_v1"));
    static final PacketCodec<RegistryByteBuf,HistoryPage> CODEC=PacketCodec.of(HistoryPage::write,HistoryPage::read);
    public Id<HistoryPage> getId(){return ID;}
    static HistoryPage of(CityLog log,int section,long requested){
        int tab=Math.clamp(section,0,2);
        var all=log.list(tab);
        int page=Math.clamp(requested,0,(Math.max(1,all.size())-1)/PAGE);
        var rows=new ArrayList<Row>();
        for(int i=page*PAGE;i<Math.min(all.size(),page*PAGE+PAGE);i++){
            var e=all.get(i);
            rows.add(new Row(e.id(),e.title(),e.icon(),BlockPos.fromLong(e.site()),e.time(),e.count(),log.isLive(e.id()),e.parent()!=0,e.imported()));
        }
        return new HistoryPage(tab,page,all.size(),log.list(1).size(),log.list(2).size(),rows);
    }
    private void write(RegistryByteBuf b){
        b.writeByte(tab);b.writeVarInt(page);b.writeVarInt(total);b.writeVarInt(done);b.writeVarInt(undone);
        b.writeByte(rows.size());
        for(var row:rows){
            b.writeLong(row.id);b.writeString(row.title,96);b.writeVarInt(row.icon);b.writeBlockPos(row.site);
            b.writeLong(row.time);b.writeVarInt(row.count);b.writeBoolean(row.live);b.writeBoolean(row.edit);b.writeBoolean(row.imported);
        }
    }
    private static HistoryPage read(RegistryByteBuf b){
        int section=b.readUnsignedByte(),page=b.readVarInt(),count=b.readVarInt(),done=b.readVarInt(),undone=b.readVarInt();
        var rows=new ArrayList<Row>();
        int n=b.readUnsignedByte();if(n>PAGE||section>2)throw new IllegalArgumentException();
        for(int i=0;i<n;i++)rows.add(new Row(b.readLong(),b.readString(96),b.readVarInt(),b.readBlockPos(),b.readLong(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean()));
        return new HistoryPage(section,page,count,done,undone,rows);
    }
}