package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

record HistoryPage(int tab,int page,int total,int done,int undone,List<Row> rows,List<Site> map,String query,int category) implements CustomPacketPayload {
    static final int PAGE=6;
    static final String[] TYPES={"Все типы","Здания","Улицы","Среда","Природа","Транспорт","Реки","Правки"};
    record Site(int x0,int z0,int x1,int z1,int type) {
        static Site of(CityLog.Entry e){return new Site(e.x0(),e.z0(),e.x1(),e.z1(),e.category());}
        void write(RegistryFriendlyByteBuf b){b.writeInt(x0);b.writeInt(z0);b.writeInt(x1);b.writeInt(z1);b.writeByte(type);}
        static Site read(RegistryFriendlyByteBuf b){return new Site(b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readUnsignedByte());}
    }
    record Row(long id,String title,int icon,BlockPos site,long time,int count,boolean live,boolean edit,boolean imported,String group,Site area,int top){}
    static final Type<HistoryPage> ID=new Type<>(Identifier.fromNamespaceAndPath("gorod","history_v2"));
    static final StreamCodec<RegistryFriendlyByteBuf,HistoryPage> CODEC=StreamCodec.ofMember(HistoryPage::write,HistoryPage::read);
    public Type<HistoryPage> type(){return ID;}
    static boolean matches(CityLog.Entry e,String search,int category){
        if(category!=0&&e.category()!=category)return false;
        if(search.isBlank())return true;
        String label=e.title()+" "+(e.group()==null?"":e.group());
        if(label.toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT)))return true;
        var pos=BlockPos.of(e.site());
        String[] parts=search.replace('−','-').split("[,\\s]+");
        try{
            if(parts.length==2){
                int x=Integer.parseInt(parts[0]),z=Integer.parseInt(parts[1]);
                return e.overlaps(x,z,x,z);
            }
            if(parts.length==3)return e.contains(new BlockPos(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),Integer.parseInt(parts[2])));
            if(parts.length==1)return pos.getX()==Integer.parseInt(parts[0])||pos.getZ()==Integer.parseInt(parts[0]);
        }catch(NumberFormatException ignored){}
        return false;
    }
    static HistoryPage of(CityLog log,int section,long requested,String query,int category){
        category=Math.clamp(category,0,TYPES.length-1);
        int tab=Math.clamp(section,0,2);
        var all=new ArrayList<CityLog.Entry>();
        for(var e:log.list(tab))if(matches(e,query.strip(),category))all.add(e);
        var map=log.list(0).stream().limit(2048).map(Site::of).toList();
        int page=Math.clamp(requested,0,(Math.max(1,all.size())-1)/PAGE);
        var rows=new ArrayList<Row>();
        for(int i=page*PAGE;i<Math.min(all.size(),page*PAGE+PAGE);i++){
            var e=all.get(i);
            rows.add(new Row(e.id(),e.title(),e.icon(),BlockPos.of(e.site()),e.time(),e.count(),log.isLive(e.id()),e.parent()!=0,e.imported(),e.group()==null?"":e.group(),Site.of(e),e.y1()));
        }
        return new HistoryPage(tab,page,all.size(),log.list(1).size(),log.list(2).size(),rows,map,query,category);
    }
    private void write(RegistryFriendlyByteBuf b){
        b.writeByte(tab);b.writeVarInt(page);b.writeVarInt(total);b.writeVarInt(done);b.writeVarInt(undone);
        b.writeByte(rows.size());
        for(var row:rows){
            b.writeLong(row.id);b.writeUtf(row.title,96);b.writeVarInt(row.icon);b.writeBlockPos(row.site);
            b.writeLong(row.time);b.writeVarInt(row.count);b.writeBoolean(row.live);b.writeBoolean(row.edit);b.writeBoolean(row.imported);
            b.writeUtf(row.group,64);row.area.write(b);b.writeInt(row.top);
        }
        b.writeUtf(query,64);b.writeByte(category);
        b.writeVarInt(map.size());for(var site:map)site.write(b);
    }
    private static HistoryPage read(RegistryFriendlyByteBuf b){
        int section=b.readUnsignedByte(),page=b.readVarInt(),count=b.readVarInt(),done=b.readVarInt(),undone=b.readVarInt();
        var rows=new ArrayList<Row>();
        int n=b.readUnsignedByte();if(n>PAGE||section>2)throw new IllegalArgumentException();
        for(int i=0;i<n;i++)rows.add(new Row(b.readLong(),b.readUtf(96),b.readVarInt(),b.readBlockPos(),b.readLong(),b.readVarInt(),b.readBoolean(),b.readBoolean(),b.readBoolean(),b.readUtf(64),Site.read(b),b.readInt()));
        String query=b.readUtf(64);int category=b.readUnsignedByte(),size=b.readVarInt();
        if(size<0||size>2048||category>=TYPES.length)throw new IllegalArgumentException();
        var map=new ArrayList<Site>();for(int i=0;i<size;i++)map.add(Site.read(b));
        return new HistoryPage(section,page,count,done,undone,rows,map,query,category);
    }
}
