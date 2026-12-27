package ru.gorod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;
import ru.gorod.StreetEnds.End;

/** At each loose end the working axes point along a prospective branch into the main road. */
final class RoadLinks {
    record Link(End end,int center,Settings through){}
    static List<End> ends(Settings s){return StreetEnds.ends(s);}
    static String name(BlockState b){return BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath();}
    static boolean marking(String b){return RoadCut.paint(b);}
    static boolean walk(String b){return b.equals("smooth_stone")||b.equals("polished_andesite")||b.equals("bricks")||b.equals("stone_bricks")||b.equals("moss_block");}
    static String get(Level world,BlockPos origin,int r,End e,int x,int z){
        var at=AutoWalk.at(origin,r,e.x(x,z),e.z(x,z));
        if(!world.hasChunkAt(at))return "";
        return name(world.getBlockState(at));
    }
    // Existing standard roads survive a game restart. Check the full cross-section
    // including two edge lines, asphalt and the optional central separator.
    private static boolean insideSeparator(Level w,BlockPos origin,int r,End e,int v){
        int count=0;
        for(int x:new int[]{-3,0,3}){
            String b=get(w,origin,r,e,x,v);
            if(RoadCut.asphalt(b)||marking(b))count++;
        }
        return count>=2;
    }
    static Link probe(Level w,BlockPos origin,int r,Settings s,End e){
        int half=Streets.width(s)/2-s.walk;
        int[] samples={-half-3,-half-1,0,half+1,half+3};
        int start=-1000,black=0,painted=0;
        for(int v=-34;v<=62;v++){
            int grey=0,white=0,other=0;
            for(int u:samples){
                String b=get(w,origin,r,e,u,v);
                if(RoadCut.asphalt(b))grey++;
                else if(marking(b))white++;
                else if(b.equals("moss_block")||b.equals("polished_andesite"))other++;
            }
            if(grey+white>=4||start!=-1000&&other>=4&&v-start>=5&&v-start<=13&&(v-start)%4==1&&insideSeparator(w,origin,r,e,v+1)){
                if(start==-1000){start=v;black=painted=0;}
                black+=grey;painted+=white;continue;
            }
            if(start==-1000)continue;
            int lo=start;start=-1000;
            int span=v-lo;
            if(span<5||span>27||(span&1)==0||black<2*span||painted<5||v<=0||lo>31)continue;
            int lanes=(span-1)/4,divider=(span-1)%4;
            if(lanes<1||lanes>6||divider!=0&&lanes%2!=0)continue;
            int walk=0;
            for(int j=1;j<=6;j++){
                int pass=0;
                for(int u:samples)if(walk(get(w,origin,r,e,u,lo-j)))pass++;
                if(pass<3)break;
                walk++;
            }
            if(lo>walk+25)continue;
            int edgeMarks=0;
            for(int u:samples){
                if(marking(get(w,origin,r,e,u,lo)))edgeMarks++;
                if(marking(get(w,origin,r,e,u,v-1)))edgeMarks++;
            }
            if(edgeMarks<6)continue;
            Settings a=new Settings();a.mode=1;a.walk=walk;a.lanes=lanes;
            if(divider!=0)a.divider=get(w,origin,r,e,0,lo+span/2).equals("moss_block")?2:1;
            if(get(w,origin,r,e,0,lo+span/2+(divider!=0?1:lanes%2*2)).equals("yellow_concrete"))a.marking=1;
            return new Link(e,lo+span/2,a);
        }
        return null;
    }
    record Patch(Settings branch,Link link,int score,Plan plan){}
    static Patch repair(Level w,BlockPos target){
        return new StreetJoin(w,target,0).repair();
    }
    // A perpendicular stub reaching the last lane-width of a straight road is
    // an elbow, not a second parking exit or an incomplete T. Both tangents
    // meet the arc on the original centre lines, in the new street's coordinates.
    static boolean corner(Plan p,Settings main,Settings branch,Link link){
        if(main.bend!=0||main.mode!=1||main.special()||branch.special())return false;
        int rad=StreetJoin.radius(main),h=rad+main.walk;
        if(rad!=StreetJoin.radius(branch))return false;
        int axis=link.end.z(),far=main.length-1,along=axis>far/2?1:-1;
        int end=along>0?far:0;
        int tail=(end-axis)*along;
        int side=Integer.signum(link.end.x()),distance=Math.abs(link.end.x());
        if(tail< -3||tail>rad+2||distance<=rad+1||Math.abs(axis-(far-end))<h*2+4)return false;
        int curve=Math.min(distance-1,h+2);
        var painter=new Streets(p,main);
        var tip=new End(0,end,along>0?0:2);
        StreetEnds.open(p,main,tip);
        for(int v=-curve;v<=Math.max(tail,h);v++)for(int u=-h;u<distance;u++){
            int x=u*side,z=axis+v*along;
            boolean arc=u<curve;
            double offset=arc?Math.hypot(curve-u,v+curve)-curve:v;
            int across=(int)Math.round(offset);
            if(!arc&&Math.abs(v)>h)continue;
            boolean inside=Math.abs(across)<=h;
            if(!inside&&p.get(x,0,z).equals("air"))continue;
            for(int y=1;y<=11;y++)if(!p.get(x,y,z).equals("air"))p.set(x,y,z,"air");
            if(!inside){p.set(x,0,z,"air");continue;}
            double angle=arc?Math.atan2(v+curve,curve-u):Math.PI/2;
            double t=(curve+across)*angle+(arc?0:u-curve);
            int station=axis+along*((int)Math.round(t)-curve);
            String tile=painter.material(across,station,false);
            p.set(x,0,z,tile);
            if(main.divider==3&&across==0&&tile.equals("moss_block"))p.set(x,1,z,"azalea_leaves[persistent=true]");
        }
        p.note("Угловые примыкания");return true;
    }
    static void attach(Plan p,Settings s,Link link){
        var e=link.end;int c=link.center;
        var through=link.through;
        int h=Streets.width(s)/2,u=h-s.walk;
        int w=Streets.width(through)/2,v=w-through.walk;
        Plan joint=new Plan();
        Streets.cross(joint,s,through,0,1);
        // The narrow road can stop up to 25 empty blocks before the wide sidewalk.
        if(c>v+7){
            Settings stem=s.copy();stem.mode=1;stem.length=c-v;stem.bend=0;stem.fixtures=stem.trees=stem.crosswalk=false;
            Plan approach=new Plan();Streets.generate(approach,stem);
            for(int z=0;z<c-v-7;z++)for(int x=-h;x<=h;x++)
                joint.set(x,0,z-c,approach.get(x,0,z));
        }
        for(int z=s.mode==2||s.bend==3||s.bend==5?0:Math.min(0,c-v-7);z<=Math.max(0,c+v);z++)for(int x=-h;x<=h;x++){
            int X=e.x(x,z),Z=e.z(x,z);
            if(z>c+v)p.set(X,0,Z,"air");
            for(int y=1;y<=11;y++)if(!p.get(X,y,Z).equals("air"))p.set(X,y,Z,"air");
        }
        joint.forEach((x,y,z,b)->{
            int X=e.x(x,c+z),Z=e.z(x,c+z);
            if(Math.abs(x)>u+7||Math.abs(X)>510||Math.abs(Z)>510)return;
            if((s.mode==2||s.bend==3||s.bend==5)&&z+c<0)return;
            p.set(X,y,Z,Plan.turn(b,e.r()));
        });
        p.note("Т-образные примыкания");
    }
    static void permit(Level w,BlockPos origin,int r,Plan p,Settings s,Link link,Map<Long,BlockState> edits){
        End e=link.end;int c=link.center;
        int u=Streets.width(s)/2-s.walk,half=Streets.width(link.through)/2,v=half-link.through.walk;
        for(int x=-u-7;x<=u+7;x++)for(int z=-half;z<=v;z++){
            int X=e.x(x,c+z),Z=e.z(x,c+z);
            if(p.get(X,0,Z).equals("air"))continue;
            var at=AutoWalk.at(origin,r,X,Z);
            if(!w.hasChunkAt(at))continue;
            BlockState b=w.getBlockState(at);
            String n=name(b);
            if(b.hasBlockEntity()||!b.getFluidState().isEmpty()||!BuiltInRegistries.BLOCK.getKey(b.getBlock()).getNamespace().equals("minecraft"))continue;
            if(RoadCut.asphalt(n)||marking(n)||walk(n))edits.putIfAbsent(at.asLong(),b);
            if(Math.abs(x)>u+3)continue;
            for(int y=1;y<=10;y++){
                var a=at.above(y);var above=w.getBlockState(a);if(above.isAir())continue;
                if(above.hasBlockEntity()||!above.getFluidState().isEmpty()||!BuiltInRegistries.BLOCK.getKey(above.getBlock()).getNamespace().equals("minecraft"))continue;
                String t=name(above);
                if(t.equals("azalea_leaves")&&y==1||z< -v&&(t.equals("andesite_wall")||t.equals("polished_blackstone_wall")||t.equals("polished_andesite")||t.equals("polished_blackstone")||t.equals("iron_trapdoor")||t.equals("sea_lantern")||t.equals("ochre_froglight")||t.equals("smooth_stone_slab")||t.equals("polished_blackstone_slab")||t.equals("light_gray_concrete"))){
                    edits.putIfAbsent(a.asLong(),above);
                    if(p.get(X,y,Z).equals("air"))p.set(X,y,Z,"cave_air");
                }
            }
        }
    }
}