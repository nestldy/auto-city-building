package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Joins are recorded in the same undo transaction as the piece that created them. */
final class Corridors {
    final ServerLevel world;
    final Request req;
    final Plan plan;
    final Map<Long,BlockState> edits;
    final Settings s;
    final int r;
    Corridors(ServerLevel world,Request req,Plan plan,Map<Long,BlockState> edits){
        this.world=world;this.req=req;this.plan=plan;this.edits=edits;s=req.settings();r=req.rotation();
    }
    BlockPos world(int x,int z){return AutoWalk.at(req.origin(),r,x,z);}
    int x(BlockPos pos){return Plan.rx(pos.getX()-req.origin().getX(),pos.getZ()-req.origin().getZ(),-r);}
    int z(BlockPos pos){return Plan.rz(pos.getX()-req.origin().getX(),pos.getZ()-req.origin().getZ(),-r);}
    String tile(BlockPos a){return plan.get(x(a),0,z(a));}
    String name(BlockPos a){return LampRepair.kind(world,a);}
    static Request fitCrossing(CityLog log,Request req){
        var s=req.settings();
        if(!s.crossing()||!s.autoProfile||s.edits.length!=0)return req;
        int r=req.rotation();
        var c=AutoWalk.at(req.origin(),r,0,s.length/2);
        for(var e:log.list(0)){
            if(!e.road()||e.imported()||!e.contains(c))continue;
            var old=log.active(e.id());
            if(old==null||old.street.bend!=0||((old.turn-r)&1)==0||old.y0!=c.getY())continue;
            int dx=c.getX()-old.site.getX(),dz=c.getZ()-old.site.getZ();
            int delta=Plan.rz(-dx,-dz,-r),along=Plan.rz(dx,dz,-old.turn);
            if(Math.abs(delta)>6||along<0||along>=old.street.length)continue;
            Transport.profile(s,old.street);
            s.phaseDirection=Plan.rz(1,0,r-old.turn)*old.street.phaseDirection;
            s.stripePhase=old.street.stripePhase+along*old.street.phaseDirection;
            s.clamp();
            return new Request(false,AutoWalk.at(c,r,0,delta-s.length/2),r,s);
        }
        return req;
    }
    void prepare(CityLog log){
        if(s.edits.length>0)return;
        if(s.mode==5&&s.woodland&&Forest.active(s))grove();
        if(s.byRail())railEnds();
        if(s.crossing()&&s.replace)crossingFixtures(log);
        if(s.ribbon()&&s.space==3&&!s.path())bike();
        if(s.footbridge()&&s.approaches)approach(req.origin(),r,s,true);
        else if(s.mode==1&&!s.special()||s.ribbon()){
            BlockPos a=world(plan.minX(),plan.minZ()),b=world(plan.maxX(),plan.maxZ());
            for(var e:log.list(0)){
                if(e.icon()<Transport.icon(3,4)||e.icon()>Transport.icon(3,5)||e.id()==req.target()
                   ||BlockPos.getY(e.site())!=req.origin().getY()||!e.overlaps(
                    Math.min(a.getX(),b.getX())-25,Math.min(a.getZ(),b.getZ())-25,
                    Math.max(a.getX(),b.getX())+25,Math.max(a.getZ(),b.getZ())+25))continue;
                var bridge=log.active(e.id());
                if(bridge!=null&&bridge.street.footbridge()&&bridge.street.approaches)
                    approach(bridge.site,bridge.turn,bridge.street,false);
            }
        }
    }
    private void grove(){
        var keep=new ArrayList<List<StreetLights.Part>>();
        int margin=s.forestMargin;
        trees:for(var tree:plan.fixtures){
            for(var b:tree){
                var pos=world(b.x(),b.z()).above(b.y());
                if(!world.hasChunkAt(pos))throw new IllegalArgumentException("Лес выходит за загруженный участок.");
                var block=world.getBlockState(pos);
                if(b.y()>0&&!block.isAir()&&!block.canBeReplaced()||b.y()==0&&!Set.of("grass_block","dirt","moss_block","podzol","coarse_dirt","sand").contains(name(pos)))continue trees;
                if(b.y()!=0)continue;
                for(int u=-margin;u<=margin;u++)for(int v=-margin;v<=margin;v++){
                    var a=pos.offset(u,1,v);
                    if(!world.hasChunkAt(a)||!world.getBlockState(a).canBeReplaced()||!world.getBlockState(a.above()).canBeReplaced())continue trees;
                }
            }
            keep.add(tree);
        }
        if(keep.isEmpty())throw new IllegalArgumentException("Нет свободного места для деревьев с этим отступом.");
        if(keep.size()!=plan.fixtures.size()){
            for(var group:plan.fixtures)for(var b:group)plan.set(b.x(),b.y(),b.z(),"air");
            for(var group:keep)for(var b:group)if(plan.get(b.x(),b.y(),b.z()).equals("air")||!b.id().contains("_leaves"))
                plan.set(b.x(),b.y(),b.z(),b.id());
        }
    }
    private void approach(BlockPos site,int turn,Settings bridge,boolean building){
        int half=Math.max(1,bridge.walk-1);
        for(int side:new int[]{-1,1}){
            var tip=AutoWalk.at(site,turn,0,side<0?0:bridge.length-1);
            int steps=1;
            search:for(;steps<=25;steps++){
                var a=AutoWalk.at(tip,turn,0,steps*side);
                if(building?RoadCut.walk(name(a)):RoadCut.walk(tile(a)))break;
                for(int u=-half;u<=half;u++){
                    var b=AutoWalk.at(tip,turn,u,steps*side);
                    String g=name(b);
                    if(!(g.equals("grass_block")||g.equals("dirt")||g.equals("dirt_path")||g.equals("sand")||g.equals("gravel")||RoadCut.walk(g))
                        ||!tile(b).equals("air")||!world.getBlockState(b.above()).canBeReplaced()
                        ||!world.getBlockState(b.above(2)).canBeReplaced()){steps=26;break search;}
                }
            }
            if(steps<=1||steps>25)continue;
            for(int j=1;j<steps;j++)for(int u=-half;u<=half;u++){
                var a=AutoWalk.at(tip,turn,u,j*side);
                if(RoadCut.walk(name(a)))edits.put(a.asLong(),world.getBlockState(a));
                plan.set(x(a),0,z(a),Math.abs(u)==half?"polished_andesite":bridge.variant==5?"spruce_planks":"smooth_stone");
            }
            plan.note("Подходы к мосту");
        }
    }
    private void bike(){
        int h=Math.min(s.width/2-1,3);
        if(h<1)return;
        for(int side:new int[]{-1,1}){
            int end=side<0?0:s.depth-1;
            search:for(int shift=0;shift<=9;shift++)candidate:for(int sign:new int[]{1,-1}){
                int off=sign*shift;
                for(int d=1;d<=16;d++){
                    int last=end+d*side;
                    String target=name(world(off,last));
                    boolean left=name(world(off-1,last)).equals("red_terracotta");
                    boolean right=name(world(off+1,last)).equals("red_terracotta");
                    // The curbside line of a cycle boulevard has intermittent white dashes.
                    if(!("red_terracotta".equals(target)&&(left||right)
                        ||"white_concrete".equals(target)&&left&&right&&
                        name(world(off,last+side)).equals("red_terracotta")))continue;
                    if(shift>d+1||shift+h>=s.width/2&&shift>0)continue;
                    for(int j=1;j<d;j++){
                        int centre=off,width=Math.max(1,(int)Math.round(h-(h-1)*j/(double)d));
                        for(int u=-width;u<=width;u++){
                            var a=world(centre+u,end+j*side);
                            String g=name(a);
                            if(!(RoadCut.walk(g)||g.equals("grass_block")||g.equals("dirt"))||
                                !world.getBlockState(a.above()).isAir()||!world.getBlockState(a.above(2)).isAir())continue candidate;
                        }
                    }
                    for(int j=1;j<d;j++){
                        int centre=off,width=Math.max(1,(int)Math.round(h-(h-1)*j/(double)d));
                        for(int u=-width;u<=width;u++){
                            var a=world(centre+u,end+j*side);
                            edits.put(a.asLong(),world.getBlockState(a));
                            boolean edge=Math.abs(u)==width&&width>1;
                            plan.set(centre+u,0,end+j*side,edge||u==0&&Math.floorMod(end+j*side,6)<3&&j+2<d?"white_concrete":"red_terracotta");
                        }
                    }
                    if(shift>0){
                        int depth=Math.min(s.depth/2,shift*2+2);
                        for(int j=0;j<depth;j++){
                            int centre=(int)Math.round(off*(1.-(double)j/depth));
                            for(int u=Math.min(-h,centre-h);u<=Math.max(h,centre+h);u++){
                                int v=end-side*j;
                                if(Math.abs(u)>=s.width/2)continue;
                                int w=Math.abs(u-centre);
                                plan.set(u,0,v,w>h?"smooth_stone":w==h||w==0&&v%6<3?"white_concrete":"red_terracotta");
                            }
                        }
                    }
                    plan.note("Стыки велодорожек");break search;
                }
            }
        }
    }
    private void railEnds(){
        if(s.network==1&&s.variant==3)return;
        var samples=Transport.samples(plan);
        for(int side:new int[]{-1,1}){
            var f=samples.isEmpty()?new Transport.Frame(0,side<0?0:s.length-1,1,0,0):
                side<0?samples.getFirst():samples.getLast();
            int dx=Math.abs(f.nx())>=Math.abs(f.nz())?(int)Math.signum(f.nx()):0,dz=dx==0?(int)Math.signum(f.nz()):0;
            int edge=3*(s.tracks-1);
            for(int track=-edge;track<=edge;track+=6){
                var tip=f.at(track);
                int u=tip.x()-side*dz,v=tip.z()+side*dx;
                if(!name(world(u-dx,v-dz).above()).equals(Railway.STEEL)||!name(world(u+dx,v+dz).above()).equals(Railway.STEEL))continue;
                if(s.network==1&&s.bufferStops)Railway.buffer(plan,tip.x(),tip.z(),dx,dz,false);
                var a=world(u,v);
                if(!name(a.above()).equals("polished_blackstone")||!name(a.above(2)).equals("white_concrete")||
                    !name(a.above(3)).equals("redstone_block")||!name(world(u-dx,v-dz).above(2)).equals("red_concrete")
                    ||!name(world(u+dx,v+dz).above(2)).equals("red_concrete"))continue;
                for(int j=-1;j<=1;j++)LampRepair.remove(world,req,plan,edits,world(u+dx*j,v+dz*j).above(2));
                LampRepair.remove(world,req,plan,edits,a.above());LampRepair.remove(world,req,plan,edits,a.above(3));
                plan.note("Продления путей");
            }
        }
    }
    private void crossingFixtures(CityLog log){
        var c=world(0,s.length/2);
        for(var e:log.list(0)){
            if(!e.road()||e.imported()||!e.contains(c))continue;
            var old=log.active(e.id());
            if(old==null||old.street.bend!=0||((old.turn-r)&1)==0||old.y0!=c.getY())continue;
            var street=Projects.generate(old.street.copy());
            for(var group:street.fixtures){
                if(group.isEmpty())continue;
                int low=0;
                for(var b:group)if(b.y()==1){low=1;break;}
                if(low==0)continue;
                var base=group.stream().filter(b->b.y()==1).findFirst().orElseThrow();
                var root=AutoWalk.at(old.site,old.turn,base.x(),base.z());
                if(tile(root).equals("air"))continue;
                var actual=new ArrayList<BlockPos>();
                for(var b:group)if(b.y()>0){
                    var a=AutoWalk.at(old.site,old.turn,b.x(),b.z()).above(b.y());
                    if(name(a).equals(b.id().split("\\[",2)[0]))actual.add(a);
                }
                if(!actual.contains(root.above()))continue;
                for(var a:actual)LampRepair.remove(world,req,plan,edits,a);
                int dir=x(root)<0?-1:1;
                // Keep the carriageway and the sight line to the barrier clear.
                move:for(int j=1;j<=20;j++){
                    int shift=dir*(Transport.width(s)/2+j)-x(root);
                    var dest=world(x(root)+shift,z(root));
                    if(!RoadCut.walk(name(dest))||name(dest).equals("red_terracotta"))continue;
                    for(int k=-2;k<=2;k++){
                        var a=world(x(dest)+k,z(root));
                        if(!world.hasChunkAt(a)||!world.getBlockState(a.above()).isAir()||!plan.get(x(a),1,z(a)).equals("air"))continue move;
                    }
                    for(var b:group)if(b.y()>0){
                        var a=AutoWalk.at(old.site,old.turn,b.x(),b.z());
                        var to=world(x(a)+shift,z(a));
                        if(!world.hasChunkAt(to)||!world.getBlockState(to.above(b.y())).isAir()||!plan.get(x(to),b.y(),z(to)).equals("air"))continue move;
                    }
                    for(var b:group)if(b.y()>0){
                        var a=AutoWalk.at(old.site,old.turn,b.x(),b.z());
                        plan.set(x(a)+shift,b.y(),z(a),b.id());
                    }
                    plan.note("Переносы за переезд");break;
                }
            }
        }
    }
}
