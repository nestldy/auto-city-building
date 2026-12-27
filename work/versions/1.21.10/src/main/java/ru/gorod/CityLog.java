package ru.gorod;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.minecraft.block.BlockState;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.server.PlayerConfigEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;
import ru.gorod.Gorod.Build;

/** The index is the commit point. Snapshots are immutable, with stable block
 * names and properties. Only a small working set of block arrays stays in RAM. */
final class CityLog {
    private static final Gson JSON=new Gson();
    private static final int MAGIC=0x474f5201;
    private static final Map<Path,CityLog> open=new HashMap<>();
    static void closeAll(){open.clear();}
    static CityLog of(ServerPlayerEntity player){
        ServerWorld world=player.getEntityWorld();
        var server=world.getServer();
        // A single-player save keeps its owner even if the launcher changes
        // the local profile UUID. Other players always have separate journals.
        String user=server.isHost(new PlayerConfigEntry(player.getGameProfile()))?"owner":player.getUuidAsString();
        String dim=world.getRegistryKey().getValue().toString();
        String key=java.net.URLEncoder.encode(dim,StandardCharsets.UTF_8);
        Path dir=server.getSavePath(WorldSavePath.ROOT).resolve("data/gorod").resolve(key).resolve(user).toAbsolutePath().normalize();
        var log=open.get(dir);
        if(log==null||log.world!=world||!log.owner.equals(player.getUuid())){
            log=new CityLog(world,player.getUuid(),dir);open.put(dir,log);
        }
        return log;
    }
    final ServerWorld world;
    final UUID owner;
    private final Path dir,index;
    private final LinkedHashMap<Long,Build> cache=new LinkedHashMap<>(8,.75f,true);
    private int size;
    record Entry(long id,long parent,long site,long time,String title,int icon,int count,boolean road,boolean repair,boolean imported,
                 int x0,int y0,int z0,int x1,int y1,int z1,String group,int kind){
        Entry grouped(String label){return new Entry(id,parent,site,time,title,icon,count,road,repair,imported,x0,y0,z0,x1,y1,z1,label,kind);}
        int category(){
            if(kind>0)return kind;
            if(repair)return 7;
            if(road||icon>=Transport.icon(0,0)&&icon<Transport.icon(1,0))return 2;
            if(icon>=Transport.icon(4,0))return 6;
            if(icon>=Transport.icon(1,0))return 5;
            if(icon>=122&&icon<=513)return 4;
            if(icon>=65&&icon<89||icon>=101&&icon<122)return 3;
            return 1;
        }
        boolean contains(BlockPos p){
            return p.getX()>=x0&&p.getX()<=x1&&p.getZ()>=z0&&p.getZ()<=z1&&p.getY()>=y0&&p.getY()<=y1;
        }
        boolean overlaps(int l,int n,int r,int f){return x1>=l&&z1>=n&&x0<=r&&z0<=f;}
        static Entry from(Build b){
            int l=Integer.MAX_VALUE,t=l,n=l,r=Integer.MIN_VALUE,h=r,f=r;
            for(long v:b.pos){
                int x=BlockPos.unpackLongX(v),y=BlockPos.unpackLongY(v),z=BlockPos.unpackLongZ(v);
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);h=Math.max(h,y);n=Math.min(n,z);f=Math.max(f,z);
            }
            Settings s=b.street;
            String title=b.imported&&s.mode==5&&s.woodland?"Лес":b.paving?"Благоустройство":b.imported?(s.mode==1?"Дорога из мира":"Постройка из мира"):Catalog.label(s);
            int icon=s.special()?Transport.icon(s.network,s.variant):b.paving?Catalog.icon(4,0):s.mode==2?Catalog.icon(0,10):Catalog.icon(s.mode,Catalog.current(s));
            return new Entry(b.id,b.parent,b.site.asLong(),System.currentTimeMillis(),title,icon,b.pos.length,b.road,b.paving,b.imported,l,t,n,r,h,f,"",b.paving?7:s.river()?6:s.special()?5:s.mode==1?2:s.mode==4?3:s.mode==5?4:1);
        }
    }
    private record Index(int version,List<Entry> done,List<Entry> redo){}
    private Index book;
    private List<Entry> current;
    private Set<Long> live;
    private CityLog(ServerWorld w,UUID user,Path root){
        world=w;owner=user;dir=root;index=root.resolve("index.json.gz");
        if(Files.notExists(index)){install(new Index(1,List.of(),List.of()));return;}
        try(var in=new InputStreamReader(new GZIPInputStream(Files.newInputStream(index)),StandardCharsets.UTF_8)){
            var data=JSON.fromJson(in,Index.class);
            if(data==null||data.version!=1||data.done==null||data.redo==null)throw new IOException("Unknown Gorod index");
            var ids=new HashSet<Long>();
            for(var rows:List.of(data.done,data.redo))for(var e:rows)
                if(e.id<=0||!ids.add(e.id)||e.count<1||e.count>260000||e.title==null)throw new IOException("Invalid entry");
            install(data);
        }catch(Exception e){throw failure("Не удалось прочитать историю мира. Файлы оставлены без изменений.",e);}
    }
    private IllegalArgumentException failure(String msg,Exception e){
        Gorod.LOG.error("City history at "+dir,e);
        return new IllegalArgumentException(msg,e);
    }
    private void install(Index next){
        var hidden=new HashSet<Long>();
        var objects=new ArrayList<Entry>();var active=new HashSet<Long>();
        for(var e:next.done.reversed()){
            if(e.parent!=0)hidden.add(e.parent);
            if(!e.repair&&!hidden.contains(e.id)){objects.add(e);active.add(e.id);}
        }
        book=next;current=objects;live=active;
    }
    List<Entry> list(int tab){return tab==1?book.done.reversed():tab==2?book.redo.reversed():current;}
    boolean isLive(long id){return live.contains(id);}
    Entry latest(boolean redo){
        var rows=redo?book.redo:book.done;
        return rows.isEmpty()?null:rows.getLast();
    }
    Build active(long id){
        if(!isLive(id))return null;
        for(var e:current)if(e.id==id)return load(e);
        return null;
    }
    Build at(BlockPos pos){
        var state=world.getBlockState(pos);
        for(var e:current)if(e.contains(pos)){
            Build b=load(e);
            for(int i=0;i<b.pos.length;i++)if(b.pos[i]==pos.asLong()&&b.present(i)&&Clearance.unchanged(state,b.after[i]))return b;
        }
        return null;
    }
    List<Build> roads(Request req,Plan p){
        int l=Integer.MAX_VALUE,n=l,r=Integer.MIN_VALUE,f=r;
        for(int x:new int[]{p.minX(),p.maxX()})for(int z:new int[]{p.minZ(),p.maxZ()}){
            var a=AutoWalk.at(req.origin(),req.rotation(),x,z);
            l=Math.min(l,a.getX());r=Math.max(r,a.getX());n=Math.min(n,a.getZ());f=Math.max(f,a.getZ());
        }
        var result=new ArrayList<Build>();
        for(var e:current)if(e.id!=req.target()&&(e.road||e.title.equals("Квартал")||e.icon>=Transport.icon(3,0)&&e.icon<=Transport.icon(3,1))&&!e.imported&&BlockPos.unpackLongY(e.site)==req.origin().getY()
                       &&e.overlaps(l-36,n-36,r+36,f+36))result.add(load(e));
        return result;
    }
    // Preserve later junctions, footpaths and adjoining projects on an older
    // road. Match the current world, never assume that a touched column is ours.
    Set<Long> later(Build base){
        var protectedColumns=new HashSet<Long>();
        Entry box=null;
        for(var e:current)if(e.id==base.id){box=e;break;}
        if(box==null)return protectedColumns;
        for(var e:book.done.reversed()){
            if(e.id==base.id)break;
            if(!e.overlaps(box.x0-6,box.z0-6,box.x1+6,box.z1+6)||e.y1<box.y0||e.y0>box.y1)continue;
            var b=load(e);
            for(int j=0;j<b.pos.length;j++){
                if(b.removed.contains(b.pos[j]))continue;
                var a=BlockPos.fromLong(b.pos[j]);
                if(world.isChunkLoaded(a)&&Clearance.unchanged(world.getBlockState(a),b.after[j]))
                    protectedColumns.add(a.withY(0).asLong());
            }
        }
        return protectedColumns;
    }
    private Path file(long id){return dir.resolve(Long.toUnsignedString(id,16)+".gcb");}
    private interface StreamWriter {void write(OutputStream out)throws IOException;}
    private void atomic(Path dest,StreamWriter writer)throws IOException{
        Files.createDirectories(dir);
        Path tmp=Files.createTempFile(dir,"save-",".tmp");
        try{
            try(var out=new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp),65536),65536)){
                writer.write(out);
            }
            try{Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    private void keep(Build b){
        if(cache.put(b.id,b)==null)size+=b.pos.length;
        while(cache.size()>6||size>420000&&cache.size()>1)size-=cache.pollFirstEntry().getValue().pos.length;
    }
    void group(long id,String title)throws IOException{
        if(!isLive(id))throw new IllegalArgumentException("Постройка больше не активна.");
        String label=title.replaceAll("[\\p{Cntrl}§]","").strip();
        var rows=book.done.stream().map(e->e.id==id?e.grouped(label):e).toList();
        var next=new Index(1,rows,book.redo);
        atomic(index,out->{var writer=new OutputStreamWriter(out,StandardCharsets.UTF_8);JSON.toJson(next,writer);writer.flush();});
        install(next);
    }
    void commit(Build b,boolean cancelled){
        var done=new ArrayList<>(book.done);var redo=new ArrayList<>(book.redo);
        boolean fresh=!b.undo&&!b.redo;
        try{
            if(fresh){
                Entry entry=Entry.from(b);
                if(b.parent!=0)for(var e:current)if(e.id==b.parent)entry=entry.grouped(e.group);
                if(Files.exists(file(b.id)))throw new IOException("Duplicate operation");
                atomic(file(b.id),out->write(new DataOutputStream(out),b));
                redo.clear();(cancelled?redo:done).add(entry);
            }else{
                var from=b.undo?done:redo;
                if(from.isEmpty()||from.getLast().id!=b.id)throw new IOException("History changed");
                (b.undo?redo:done).add(from.removeLast());
            }
            var next=new Index(1,done,redo);
            atomic(index,out->{
                var w=new OutputStreamWriter(out,StandardCharsets.UTF_8);
                JSON.toJson(next,w);w.flush();
            });
            var stale=book.redo;
            install(next);keep(b);
            if(fresh)for(var ev:stale)try{Files.deleteIfExists(file(ev.id));}
                catch(IOException ex){Gorod.LOG.warn("Obsolete redo snapshot retained",ex);}
        }catch(Exception e){throw failure("Не удалось сохранить историю. Изменения отменены.",e);}
    }
    private static void write(DataOutputStream out,Build b)throws IOException{
        out.writeInt(MAGIC);out.writeLong(b.id);out.writeLong(b.site.asLong());
        out.writeByte(b.turn);out.writeUTF(JSON.toJson(b.street));
        out.writeInt(b.limits.length);for(int value:b.limits)out.writeInt(value);
        var ids=new IdentityHashMap<BlockState,Integer>();
        var palette=new ArrayList<BlockState>();
        for(var data:List.of(b.before,b.after))for(BlockState block:data)
            if(!ids.containsKey(block)){ids.put(block,palette.size());palette.add(block);}
        for(var block:b.sources.values())if(!ids.containsKey(block)){ids.put(block,palette.size());palette.add(block);}
        if(palette.size()>65535)throw new IOException("Palette too large");
        out.writeInt(palette.size());for(var block:palette)out.writeUTF(BlockArgumentParser.stringifyBlockState(block));
        out.writeInt(b.pos.length);
        for(int i=0;i<b.pos.length;i++){
            long key=b.pos[i];out.writeLong(key);
            out.writeShort(ids.get(b.before[i]));out.writeShort(ids.get(b.after[i]));
            BlockState original=b.sources.get(key);
            int flags=(b.removed.contains(key)?1:0)|(b.extra.contains(key)?2:0)|(original!=null&&original!=b.before[i]?4:0);
            out.writeByte(flags);if((flags&4)!=0)out.writeShort(ids.get(original));
        }
    }
    Build load(Entry e){
        Build cached=cache.get(e.id);
        if(cached!=null)return cached;
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file(e.id)),65536),65536))){
            if(in.readInt()!=MAGIC||in.readLong()!=e.id||in.readLong()!=e.site)throw new IOException("Wrong snapshot");
            int rotation=in.readUnsignedByte();if(rotation>3)throw new IOException("Rotation");
            Settings cfg=JSON.fromJson(in.readUTF(),Settings.class);cfg.clamp();Materials.validate(cfg);
            int t=in.readInt();if(t<1||t>50000)throw new IOException("Timeline");
            int[] limits=new int[t];
            for(int i=0;i<t;i++){
                limits[i]=in.readInt();
                if(limits[i]<0||limits[i]>e.count||i>0&&limits[i]<limits[i-1])throw new IOException("Bad limits");
            }
            if(limits[t-1]!=e.count)throw new IOException("Wrong timeline size");
            int k=in.readInt();if(k<1||k>65535)throw new IOException("Palette");
            var palette=new BlockState[k];for(int i=0;i<k;i++)palette[i]=Gorod.parse(in.readUTF());
            if(in.readInt()!=e.count)throw new IOException("Wrong block count");
            var b=new Build(this,e,cfg,rotation,limits);
            var src=new HashMap<Long,BlockState>();var extra=new HashSet<Long>();
            for(int j=0;j<e.count;j++){
                long key=in.readLong();BlockPos at=BlockPos.fromLong(key);
                if(!e.contains(at)||Math.abs(at.getX()-b.site.getX())>512||Math.abs(at.getZ()-b.site.getZ())>512)
                    throw new IOException("Invalid coordinate");
                b.pos[j]=key;b.before[j]=palette[in.readUnsignedShort()];b.after[j]=palette[in.readUnsignedShort()];
                int flags=in.readUnsignedByte();if((flags&1)!=0)b.removed.add(key);if((flags&2)!=0)extra.add(key);
                if((flags&4)!=0)src.put(key,palette[in.readUnsignedShort()]);
            }
            if(in.read()!=-1)throw new IOException("Unexpected trailing data");
            b.sources=src;b.extra=extra;keep(b);return b;
        }catch(Exception ex){throw failure("Не удалось прочитать сохранённую постройку. Мир не изменён.",ex);}
    }
}
