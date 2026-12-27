package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Adapts the supports to actual water depth. Only unmodified bank objects
 * belonging to a river in this player's history may give way to the deck. */
final class BridgeSite {
    static void prepare(ServerLevel w,CityLog log,Request req,Plan p,Map<Long,BlockState> edits){
        int r=req.rotation(),width=Streets.width(req.settings())/2;
        var origin=req.origin();
        int len=req.settings().length;
        int left=Integer.MAX_VALUE,right=Integer.MIN_VALUE,near=Integer.MAX_VALUE,far=Integer.MIN_VALUE;
        for(int x:new int[]{-width,width})for(int z:new int[]{0,len-1}){
            var a=AutoWalk.at(origin,r,x,z);
            left=Math.min(left,a.getX());right=Math.max(right,a.getX());
            near=Math.min(near,a.getZ());far=Math.max(far,a.getZ());
        }
        for(var e:log.list(0)){
            if(e.id()==req.target()||e.icon()<Transport.icon(4,0)||e.icon()>=Transport.icon(5,0)||
                !e.overlaps(left,near,right,far)||BlockPos.getY(e.site())!=origin.getY())continue;
            var old=log.active(e.id());
            if(old==null||!old.street.river()||old.street.edits.length!=0)continue;
            var river=Projects.generate(old.street);
            Set<Long> decoration=new HashSet<>();
            for(var group:river.fixtures){
                boolean hit=false;
                for(var b:group){
                    var a=AutoWalk.at(old.site,old.turn,b.x(),b.z());
                    if(a.getX()>=left&&a.getX()<=right&&a.getZ()>=near&&a.getZ()<=far){hit=true;break;}
                }
                if(hit)for(var b:group)if(b.y()>0)decoration.add(AutoWalk.at(old.site,old.turn,b.x(),b.z()).above(b.y()).asLong());
            }
            for(int i=0;i<old.steps;i++){
                var a=BlockPos.of(old.pos[i]);
                int u=a.getX()-origin.getX(),v=a.getZ()-origin.getZ(),y=a.getY()-origin.getY();
                int x=Plan.rx(u,v,-r),z=Plan.rz(u,v,-r);
                if(y<0||!old.present(i)||!w.hasChunkAt(a)||w.getBlockState(a)!=old.after[i])continue;
                if((x< -width||x>width||z<0||z>=len)&&!decoration.contains(old.pos[i]))continue;
                if(y==0&&p.get(x,0,z).equals("air"))continue;
                edits.put(old.pos[i],old.after[i]);
                if(y>0&&p.get(x,y,z).equals("air"))p.set(x,y,z,"cave_air");
            }
        }
        // Water under the span is untouched. Only a foot already at water
        // level continues down, stopping before the first non-water block.
        for(int x=-width;x<=width;x++)for(int z=0;z<len;z++){
            String foot=p.get(x,0,z);
            if(foot.equals("air"))continue;
            var pos=AutoWalk.at(origin,r,x,z);
            if(!w.hasChunkAt(pos)||!w.getBlockState(pos).is(Blocks.WATER))continue;
            for(int h=1;h<=16&&w.isInWorldBounds(pos.below(h))&&w.getBlockState(pos.below(h)).is(Blocks.WATER);h++)
                p.set(x,-h,z,foot);
        }
    }
}
