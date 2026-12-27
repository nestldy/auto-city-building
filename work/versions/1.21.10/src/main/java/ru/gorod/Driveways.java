package ru.gorod;

import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;

/** Match parking gates with a real street. Do this before sidewalk filling.
 * The preview and the server use the same search in site coordinates. */
final class Driveways {
    private final World world;
    private final Plan p;
    private final BlockPos origin;
    private final int rotation;
    private final Redevelop survey;

    Driveways(World world,Plan p,BlockPos origin,int r,Redevelop survey){
        this.world=world;this.p=p;this.origin=origin;this.rotation=r;this.survey=survey;
    }
    int connect(){
        int n=0;
        // Gates are appended together for each lot, including rotated editor parts.
        for(int i=0;i<p.gates.size();){
            var front=p.gates.get(i++);
            if(!front.main())continue;
            int first=i;
            while(i<p.gates.size()&&!p.gates.get(i).main())i++;
            if(link(front)){n++;continue;}
            for(int j=first;j<i;j++)if(link(p.gates.get(j))){
                for(int u=-front.half();u<=front.half();u++)
                    p.set(front.x(u,0),0,front.z(u,0),"polished_andesite");
                n++;break;
            }
        }
        return n;
    }
    private BlockPos at(int x,int z){return AutoWalk.at(origin,rotation,x,z);}
    private String ground(Plan.Gate g,int u,int v){
        int x=g.x(u,v),z=g.z(u,v);
        if(Math.abs(x)>510||Math.abs(z)>510)return "";
        String b=p.get(x,0,z);
        if(!b.equals("air"))return b;
        var pos=at(x,z);
        if(!world.isChunkLoaded(pos))return "";
        var state=world.getBlockState(pos);
        if(state.hasBlockEntity()||!state.getFluidState().isEmpty())return "";
        return RoadLinks.name(state);
    }
    private boolean passable(String name){
        return RoadCut.surface(name)||name.equals("grass_block")||name.equals("dirt")||name.equals("dirt_path")||
            name.equals("gravel")||name.equals("coarse_dirt")||name.equals("stone")||name.equals("sand");
    }
    private boolean lane(Plan.Gate g,int distance){
        int dark=0;
        for(int x=-g.half();x<=g.half();x++){
            String a=ground(g,x,distance);
            if(!RoadCut.road(a))return false;
            for(int j=1;j<=2;j++){
                String b=ground(g,x,distance+j);
                if(RoadCut.asphalt(b))dark++;
            }
        }
        return dark>=g.half()*2;
    }
    boolean newStreet;
    boolean link(Plan.Gate g){
        if(!ground(g,0,0).equals(g.asphalt())&&!ground(g,0,0).equals(g.paint()))return false;
        if(p.gates.isEmpty()&&RoadCut.asphalt(ground(g,0,1))&&lane(g,1))return false;
        int v=1;
        for(;v<=24;v++){
            if(lane(g,v))break;
            if(!passable(ground(g,0,v)))return false;
        }
        if(v>24)return false;
        if(!g.main()&&v<=1&&p.gates.isEmpty())return false;
        if(newStreet){
            boolean onRoad=false;
            for(int j=0;j<=2;j++)if(RoadCut.road(p.get(g.x(0,v+j),0,g.z(0,v+j))))onRoad=true;
            if(!onRoad)return false;
        }
        for(int i=1;i<=v;i++)for(int u=-g.half();u<=g.half();u++){
            int x=g.x(u,i),z=g.z(u,i);
            if(!passable(ground(g,u,i)))return false;
            var a=at(x,z);
            for(int h=1;h<=4;h++){
                String local=p.get(x,h,z);
                if(!local.equals("air")&&!local.equals("cave_air")&&!(newStreet&&RoadCut.walk(p.get(x,0,z))))return false;
                var state=world.getBlockState(a.up(h));
                if(state.isAir()||state.isReplaceable())continue;
                String b=RoadLinks.name(state);
                if(state.hasBlockEntity()||!state.getFluidState().isEmpty()||!(LampRepair.pole(b)||LampRepair.head(b)||
                    b.endsWith("_leaves")||b.endsWith("_log")||b.equals("polished_andesite")||b.equals("iron_trapdoor")))return false;
            }
        }
        for(int i=1;i<=v;i++)for(int u=-g.half();u<=g.half();u++){
            int x=g.x(u,i),z=g.z(u,i);
            var pos=at(x,z);
            if(survey!=null){
                var old=world.getBlockState(pos);
                if(RoadCut.surface(RoadLinks.name(old)))survey.edits.putIfAbsent(pos.asLong(),old);
                survey.removeStreetObjects(pos);
                survey.clearParkLamp(pos);
            }
            if(newStreet)for(int y=1;y<=10;y++)if(!p.get(x,y,z).equals("cave_air"))p.set(x,y,z,"air");
            p.set(x,0,z,u==0&&i<v-1&&i%5<2?g.paint():g.asphalt());
        }
        p.note("Выезды на улицу");
        return true;
    }

    // A real drive aisle is at least five blocks wide, with a clear throat
    // and a row of parallel stall stripes or a broken centre line behind it.
    private Plan.Gate detect(int x,int z,int dir){
        var g=new Plan.Gate(x,z,dir,2,"gray_concrete","white_concrete",false);
        if(!RoadCut.road(ground(g,0,0))||RoadCut.road(ground(g,0,1))||!passable(ground(g,0,1)))return null;
        // A painted edge parallel to the street is not a five-wide parking gate.
        // Never use paint as the surface of an inferred driveway.
        int mouth=0;
        for(int u=-2;u<=2;u++)if(RoadCut.asphalt(ground(g,u,0)))mouth++;
        if(mouth<4)return null;
        for(int k=-2;k<=2;k++)if(RoadCut.road(ground(g,k,1)))return null;
        int dark=0,painted=0;
        for(int v=0;v>=-5;v--){
            for(int k=-2;k<=2;k++){
                String b=ground(g,k,v);
                if(!RoadCut.road(b))return null;
                if(RoadCut.asphalt(b))dark++;
            }
            if(RoadCut.paint(ground(g,0,v)))painted++;
        }
        if(dark<19)return null;
        for(int k:new int[]{-2,-1,1,2}){
            int marks=0;
            for(int v=0;v>=-5;v--)if(RoadCut.paint(ground(g,k,v)))marks++;
            if(marks>=4)return null;
        }
        int stripes=0;
        for(int sign:new int[]{-1,1})for(int v=0;v>=-14;v--){
            int count=0;
            for(int k=3;k<=8;k++)if(RoadCut.paint(ground(g,k*sign,v)))count++;
            if(count>=3)stripes++;
        }
        // A multi-storey car park has no transverse stall lines beside its central ramp.
        // Match its entrance dashes plus the blue P panel to support lots without a journal.
        var sign=at(g.x(6,-1),g.z(6,-1));
        boolean covered=painted==2&&world.isChunkLoaded(sign)&&
            RoadLinks.name(world.getBlockState(sign.up(3))).equals("blue_concrete")&&
            RoadLinks.name(world.getBlockState(sign.up(9))).equals("blue_concrete");
        if(stripes<1&&(painted<1||painted>3))return null;
        if(newStreet&&!covered&&stripes<2)return null;
        if(newStreet&&!covered){
            // Closed or unmarked roads can also end on a zebra. Require stall-length
            // stripes on both sides of the aisle, not fragments of a dashed line.
            for(int side:new int[]{-1,1}){
                boolean row=false;
                for(int v=0;v>=-14&&!row;v--){
                    int run=0;
                    for(int k=3;k<=9;k++){
                        run=RoadCut.paint(ground(g,side*k,v))?run+1:0;
                        if(run>=4){row=true;break;}
                    }
                }
                if(!row)return null;
            }
        }
        String asphalt=ground(g,0,0);
        if(!RoadCut.asphalt(asphalt))asphalt=ground(g,1,0);
        if(!RoadCut.asphalt(asphalt))return null;
        int half=2;
        if(!newStreet&&painted>0){
            boolean wide=true;
            for(int side:new int[]{-3,3})for(int v=0;v>=-4;v--)if(!RoadCut.asphalt(ground(g,side,v)))wide=false;
            if(wide)half=3;
        }
        return new Plan.Gate(x,z,dir,half,asphalt,asphalt.equals("deepslate_tiles")?"polished_diorite":"white_concrete",false);
    }
    boolean manual(){
        // Start near the crosshair, preferring the middle of the marked aisle.
        for(int a=0;a<=56;a++){
            for(int radius=0;radius<=64;radius++)for(int dir=0;dir<4;dir++){
                int u=(a%2==0?1:-1)*((a+1)/2);
                int x=Plan.rx(u,radius,dir),z=Plan.rz(u,radius,dir);
                var g=detect(x,z,dir);
                if(g!=null&&link(g))return true;
            }
        }
        return false;
    }
    void joinRoad(CityLog log,Request req){
        newStreet=true;
        int l=Integer.MAX_VALUE,t=l,r=Integer.MIN_VALUE,b=r;
        for(int x:new int[]{p.minX(),p.maxX()})for(int z:new int[]{p.minZ(),p.maxZ()}){
            var a=at(x,z);l=Math.min(l,a.getX());t=Math.min(t,a.getZ());r=Math.max(r,a.getX());b=Math.max(b,a.getZ());
        }
        for(var item:log.list(0)){
            if(item.id()==req.target()||item.road()||item.imported()||item.repair()||
               !item.overlaps(l-24,t-24,r+24,b+24)||BlockPos.unpackLongY(item.site())!=origin.getY())continue;
            var old=log.active(item.id());
            if(old==null)continue;
            var project=old.street;
            boolean garage=project.mode==3&&project.service>=60&&project.service<=62;
            if(!garage&&project.edits.length==0&&project.mode!=2&&project.court!=7&&!(project.mode==4&&project.space==20))continue;
            var gates=Projects.generate(old.street.copy()).gates;
            if(gates.isEmpty())continue;
            var linked=new java.util.HashSet<Integer>();
            for(var g:gates){
                if(g.main())linked.clear();
                var pos=AutoWalk.at(old.site,old.turn,g.x(),g.z());
                int dx=pos.getX()-origin.getX(),dz=pos.getZ()-origin.getZ();
                int x=Plan.rx(dx,dz,-rotation),z=Plan.rz(dx,dz,-rotation);
                int dir=(g.dir()+old.turn-rotation)&3;
                if(linked.contains(dir)||!world.isChunkLoaded(pos))continue;
                var gate=new Plan.Gate(x,z,dir,g.half(),g.asphalt(),g.paint(),g.main());
                if(!RoadCut.road(ground(gate,0,-1)))continue;
                if(link(gate))linked.add(dir);
            }
        }
        var s=req.settings();
        if(s.bend!=0)return;
        // A lot imported from another save has no metadata. Look just beyond the kerb.
        for(int side:new int[]{-1,1}){
            int dir=side>0?1:3;
            for(int z=2;z<s.length-2;z++){
                for(int v=Streets.width(s)/2+1;v<=Streets.width(s)/2+12;v++){
                    int x=side*v;
                    if(!world.isChunkLoaded(at(x,z))||!RoadCut.road(RoadLinks.name(world.getBlockState(at(x,z)))))continue;
                    var g=detect(x,z,dir);
                    if(g!=null&&link(g))z+=12;
                    break;
                }
            }
        }
    }
}
