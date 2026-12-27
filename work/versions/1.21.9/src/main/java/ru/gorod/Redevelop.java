package ru.gorod;

import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/** All world changes are recorded with their expected old state in a single Build.
 * Nothing is written during this survey. */
final class Redevelop {
    final ServerWorld world;
    final Request request;
    final Plan plan;
    final Map<Long,BlockState> edits;
    final Map<RoadCut.Cell,String> ground=new HashMap<>();
    final Set<BlockPos> trees=new HashSet<>();
    final Set<BlockPos> signals=new HashSet<>();
    Redevelop(ServerWorld w,Request r,Plan p,Map<Long,BlockState> e){
        world=w;request=r;plan=p;edits=e;
    }
    BlockPos at(int x,int z){return AutoWalk.at(request.origin(),request.rotation(),x,z);}
    String name(BlockPos a){return LampRepair.kind(world,a);}
    String surface(int x,int z){
        if(x< -510||x>510||z< -510||z>510)return "";
        return ground.computeIfAbsent(new RoadCut.Cell(x,z),k->name(at(x,z)));
    }
    boolean footprint(int x,int z){return !plan.get(x,0,z).equals("air");}
    boolean roadside(int x,int z){
        for(int i=1;i<=7;i++)for(int j=0;j<4;j++){
            int u=x+Plan.rx(0,i,j),v=z+Plan.rz(0,i,j);
            if(RoadCut.asphalt(surface(u,v))&&RoadCut.road(surface(u+Plan.rx(0,1,j),v+Plan.rz(0,1,j))))return true;
        }
        return false;
    }
    void clear(BlockPos a){LampRepair.remove(world,request,plan,edits,a);}
    void tree(BlockPos base){
        if(!trees.add(base))return;
        String log=name(base.up());
        if(!log.endsWith("_log")||!name(base.up(2)).equals(log))return;
        int n=2;while(n<11&&name(base.up(n+1)).equals(log))n++;
        if(n>9||!name(base.up(n+1)).endsWith("_leaves"))return;
        // A junction replaces a surface wider than the lane itself. Do not cut
        // trees on the surviving pavement, even if a few leaves overhang the lane.
        if(request.settings().mode==1||request.settings().mode==2){
            int dx=base.getX()-request.origin().getX(),dz=base.getZ()-request.origin().getZ();
            int x=Plan.rx(dx,dz,-request.rotation()),z=Plan.rz(dx,dz,-request.rotation());
            String tile=plan.get(x,0,z);
            boolean conflict=RoadCut.road(tile)||!tile.equals("air")&&(request.settings().river()||!RoadCut.walk(tile));
            for(int i=-1;i<=1&&!conflict;i++)for(int j=-1;j<=1&&!conflict;j++)for(int y=1;y<=n+3;y++){
                String block=plan.get(x+i,y,z+j);
                if(block.equals("air")||block.equals("cave_air"))continue;
                String old=name(base.add(Plan.rx(i,j,request.rotation()),y,Plan.rz(i,j,request.rotation())));
                if(old.endsWith("_log")||old.endsWith("_leaves")){conflict=true;break;}
            }
            if(!conflict){
                if(!tile.equals("air")&&name(base).equals("moss_block"))plan.set(x,0,z,"moss_block");
                return;
            }
        }
        for(int i=1;i<=n;i++)clear(base.up(i));
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)for(int y=2;y<=n+3;y++){
            var b=base.add(i,y,j);
            if(name(b).endsWith("_leaves"))clear(b);
        }
    }
    void signal(BlockPos base){
        if(!signals.add(base))return;
        for(int y=1;y<=5;y++)if(!name(base.up(y)).equals("polished_blackstone_wall"))return;
        for(Direction d:Direction.Type.HORIZONTAL){
            BlockPos body=base.offset(d);
            if(!name(body.up(5)).equals("black_concrete")||!name(body.up(2)).equals("black_concrete"))continue;
            for(Direction dir:Direction.Type.HORIZONTAL){
                var lens=body.offset(dir);
                if(!name(lens.up(4)).equals("red_concrete")||!name(lens.up(3)).equals("yellow_concrete")||!name(lens.up(2)).equals("lime_concrete"))continue;
                for(int y=1;y<=5;y++)clear(base.up(y));
                for(int y=2;y<=5;y++)if(name(body.up(y)).equals("black_concrete"))clear(body.up(y));
                for(int y=2;y<=4;y++)clear(lens.up(y));
                return;
            }
        }
    }
    void removeStreetObjects(BlockPos a){
        String foot=name(a.up());
        if(foot.endsWith("_log"))tree(a);
        if(foot.equals("polished_blackstone_wall"))signal(a);
        if(foot.equals("azalea_leaves"))clear(a.up());
        if(foot.equals("polished_blackstone")&&name(a.up(2)).equals("iron_trapdoor")){clear(a.up());clear(a.up(2));}
        if(LampRepair.pole(name(a.up(2)))&&LampRepair.pole(name(a.up(3)))&&!foot.equals("polished_blackstone_wall")){
            // Give the lamp matcher a real support even when the new wall
            // occupies the entire former pole.
            if(foot.equals("polished_andesite")||foot.equals("polished_blackstone")){
                for(int y=1;y<=10;y++){
                    var b=a.up(y);String block=name(b);
                    if(!LampRepair.pole(block)&&!LampRepair.head(block)&&!(y==1&&block.equals("polished_andesite")))break;
                    clear(b);
                }
            }
        }
    }
    // The pavement belongs to the carriageway, its furniture is optional.
    // Avoid a conflict with balconies, existing light heads or overhanging
    // leaves by suppressing the entire new fixture, including its pedestal.
    void fitFurniture(){
        var s=request.settings();
        if(s.mode!=1||s.special())return;
        for(var group:plan.fixtures){
            boolean blocked=false;
            for(var a:group){
                if(a.y()<1)continue;
                var pos=at(a.x(),a.z()).up(a.y());
                if(!world.isChunkLoaded(pos))continue;
                var old=world.getBlockState(pos);
                if(!old.isAir()&&!old.isReplaceable()&&!edits.containsKey(pos.asLong())){blocked=true;break;}
            }
            if(!blocked)continue;
            for(var a:group){
                if(!plan.get(a.x(),a.y(),a.z()).equals(a.id()))continue;
                var pos=at(a.x(),a.z()).up(a.y());
                if(a.y()>0)plan.set(a.x(),a.y(),a.z(),edits.containsKey(pos.asLong())?"cave_air":"air");
                else if(a.id().equals("moss_block"))plan.set(a.x(),0,a.z(),Buildings.palette(s)[12]);
            }
        }
    }
    void clearParkLamp(BlockPos a){
        // Recognise the capped three/four/six-block lights used in plazas.
        String post=name(a.up());
        if(!LampRepair.pole(post))return;
        int n=1;
        while(n<=5&&name(a.up(n)).equals(post))n++;
        if(n<3||n>6||!LampRepair.lamp(name(a.up(n)))||!LampRepair.slab(name(a.up(n+1))))return;
        for(int y=1;y<=n+1;y++)clear(a.up(y));
        for(Direction d:Direction.Type.HORIZONTAL){
            var b=a.offset(d);
            if(LampRepair.lamp(name(b.up(n)))&&LampRepair.slab(name(b.up(n+1)))&&LampRepair.slab(name(b.up(n-1))))
                for(int y=n-1;y<=n+1;y++)clear(b.up(y));
        }
    }
    void survey(){
        var s=request.settings();
        Map<RoadCut.Cell,RoadCut.Change> cuts=Map.of();
        if(s.building()&&s.mode!=2||s.mode==4&&!s.ribbon()||Parts.hasBuildings(s))
            cuts=RoadCut.find(this::surface,this::footprint,plan.minX(),plan.minZ(),plan.maxX(),plan.maxZ());
        var clear=new HashSet<BlockPos>();
        plan.forEach((x,y,z,b)->{
            if(y!=0)return;
            String old=surface(x,z);
            if(!RoadCut.surface(old))return;
            BlockPos a=at(x,z);
            boolean near=roadside(x,z);
            // A remnant of a rounded cap can be separated from the asphalt
            // by the new outer kerb. Only allow the surveyed paint -> walk edit.
            boolean oldStripe=request.repair()&&s.mode==1&&RoadCut.paint(old)&&RoadCut.walk(b);
            if(RoadCut.walk(old)||near||oldStripe)edits.putIfAbsent(a.asLong(),world.getBlockState(a));
            if(near||s.mode==1&&RoadCut.walk(old)&&(s.river()||!RoadCut.walk(b))||
                s.mode==1&&!s.special()&&old.equals("moss_block"))clear.add(a);
        });
        for(var e:cuts.entrySet()){
            int x=e.getKey().x(),z=e.getKey().z();
            BlockPos a=at(x,z);
            if(!footprint(x,z))plan.set(x,0,z,e.getValue().tile());
            edits.putIfAbsent(a.asLong(),world.getBlockState(a));
            if(e.getValue().clear())clear.add(a);
        }
        for(var a:clear){
            removeStreetObjects(a);
            if(s.mode==1){
                clearParkLamp(a);
                if(!s.special())TreeRepair.orphan(this,a);
            }
        }
        // A column at the edge can be part of a larger signal or crown.
        for(var a:clear)for(int y=2;y<=9;y++){
            String b=name(a.up(y));
            if(b.endsWith("_leaves")){
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                    var t=a.add(i,0,j);
                    if(RoadCut.walk(name(t))&&name(t.up()).endsWith("_log"))tree(t);
                }
            }
            if(b.equals("black_concrete")||b.equals("red_concrete")||b.equals("lime_concrete")||b.equals("yellow_concrete"))
                for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)signal(a.add(i,0,j));
        }
    }
}
