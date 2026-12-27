package ru.gorod;
import net.minecraft.core.BlockPos;

import java.util.HashMap;

/** Uses the world snapshot reader to cover rotated, interrupted approaches without a city log. */
public final class JunctionCheck {
    private static void require(boolean value,String reason) {
        if(!value)throw new AssertionError(reason);
    }
    private static Settings road(int lanes,int walk){
        Settings s=new Settings();
        Transport.preset(s,0,0);
        s.lanes=lanes;s.divider=0;s.walk=walk;s.crosswalk=true;
        return s;
    }
    private static void junction(int mask,int dx,int dz,int ns,int ew,int walk) {
        var world=new HashMap<Long,String>();
        var cursor=new BlockPos(dx,-61,dz);
        for(int x=-61;x<=61;x++)for(int z=-61;z<=61;z++)
            world.put(new BlockPos(x,-61,z).asLong(),"grass_block");
        // Put both side streets down first, then overwrite the joint with a whole street and its sidewalks.
        for(int axis:new int[]{(mask&5)==5?1:0,(mask&5)==5?0:1}){
            Settings s=road(axis==0?ns:ew,walk);
            Streets paint=new Streets(new Plan(),s);
            int half=Streets.width(s)/2;
            for(int t=-44;t<=44;t++){
                int dir=axis+(t<0?2:0);
                if((mask&(1<<dir))==0)continue;
                for(int u=-half;u<=half;u++)
                    world.put(new BlockPos(Plan.rx(u,t,axis),-61,Plan.rz(u,t,axis)).asLong(),paint.material(u,t,false));
            }
        }
        var scan=new StreetJoin(null,cursor,0,world);
        boolean single=Integer.bitCount(mask)==2;
        String id="mask "+mask+" cursor "+dx+" "+dz+" lanes "+ns+" "+ew+" walk "+walk;
        require(!single||scan.crossingRepair()==null,"repair should ignore straight, "+id);
        var hit=scan.insertion(true,true);
        require(hit!=null,"missing "+id);
        Plan p=hit.plan();
        if(!single)for(int ex:new int[]{1,-1})for(int ez:new int[]{1,-1})
            require(p.get(ex*(ns*2+5)-dx,0,ez*(ew*2+5)-dz).equals("air"),"plot corner touched "+id);
        p.forEach((x,y,z,b)->{
            BlockPos at=cursor.offset(x,0,z);
            boolean pastLine=at.getX()==0&&Math.abs(at.getZ())>ew*2+5||at.getZ()==0&&Math.abs(at.getX())>ns*2+5;
            if(!single&&pastLine&&RoadCut.road(world.get(at.asLong())))
                require(b.equals(world.get(at.asLong())),"existing dash displaced "+id);
            if(y==0)world.put(at.asLong(),b);
        });
        for(int dir=0;dir<4;dir++){
            boolean open=(mask&(1<<dir))!=0;
            int edge=2*((dir&1)==0?ew:ns);
            int width=2*((dir&1)==0?ns:ew);
            if(single)edge=width;
            int lines=0;
            for(int t=0;t<=edge+7;t++)for(int u=-width+1;u<width;u++){
                var a=new BlockPos(Plan.rx(u,t,dir)+(mask==10?dx:0),-61,Plan.rz(u,t,dir)+(mask==5?dz:0));
                String tile=world.get(a.asLong());
                if(open)require(RoadCut.road(tile),"blocked "+a+" "+tile+" "+id);
                if(open&&t>=edge+2&&t<=edge+4&&RoadCut.paint(tile))lines++;
                if(open&&t==edge+5&&Math.abs(u)==1)
                    require(RoadCut.paint(tile)==(u>0),"stop line on outgoing lane "+dir+" "+id);
                if(!open&&t==edge+1&&u==0)require(!RoadCut.road(tile),"unexpected exit "+id);
            }
            if(open)require(lines==width*3,"wrong zebra, "+lines+" dir "+dir+" "+id);
        }
    }
    private static long key(int x,int z,int turn){
        return new BlockPos(Plan.rx(x,z,turn),-61,Plan.rz(x,z,turn)).asLong();
    }
    private static void apply(HashMap<Long,String> world,Plan p,int turn){
        p.forEach((x,y,z,b)->{if(y==0)world.put(key(x,z,turn),b);});
    }
    private static void elbows(int turn,int side,boolean repair){
        var world=new HashMap<Long,String>();
        var s=road(2,3);s.length=79;s.trees=s.fixtures=false;
        for(int x=-50;x<=50;x++)for(int z=-20;z<=100;z++)world.put(key(x,z,turn),"grass_block");
        var old=s.copy();old.length=51;
        var arm=Projects.generate(old);
        for(int row:new int[]{7,74}){
            int end=row==7?7:5;
            arm.forEach((x,y,z,b)->{
                if(y==0)world.put(key(side*(50-end-z),row+x,turn),b);
            });
        }
        var p=Projects.generate(s);
        if(repair){
            // A straight has overwritten the first street, the rounded end
            // of the second one is still visible outside the new arc.
            apply(world,p,turn);
            for(int row:new int[]{7,74}){
                int dx=row==7?side*6:-side*3,dz=row==7?row:row+2;
                var cursor=BlockPos.of(key(dx,dz,turn));
                var patch=new StreetJoin(null,cursor,turn,world).crossingRepair();
                require(patch!=null,"missing elbow repair "+row);
                var local=new Plan();local.paste(patch.plan(),dx,0,dz,0);
                apply(world,local,turn);
            }
        }else{
            var scan=new StreetJoin(null,new BlockPos(0,-61,0),turn,world);
            var joints=StreetCorner.find(scan,s);
            require(joints.size()==2,"missing elbow "+turn+" "+side);
            for(var joint:joints)joint.draw(scan,p,s,false);
            apply(world,p,turn);
        }
        for(int row:new int[]{7,74})for(int u=-7;u<=9;u++)for(int v=-7;v<=9;v++){
            double radius=Math.hypot(u-9,v-9);
            String tile=world.get(key(side*u,row+(row==7?v:-v),turn));
            if(radius>=5&&radius<=13)require(RoadCut.road(tile),"blocked arc "+row+" "+u+" "+v);
            if(radius>13.5||radius<4.5)require(!RoadCut.road(tile),"old paint "+row+" "+u+" "+v);
        }
    }

    private static void avenue(int turn,boolean divided,int click){
        var world=new HashMap<Long,String>();
        for(int x=-45;x<=45;x++)for(int z=-45;z<=45;z++)
            world.put(key(x,z,turn),Math.abs(x)<=12&&Math.abs(z)<=12?"gray_concrete":"smooth_stone");
        for(int dir=0;dir<4;dir++){
            var s=road(6,4);
            if(dir==1&&divided){s.divider=2;s.marking=1;}
            var paint=new Streets(new Plan(),s);
            int r=StreetJoin.radius(s);
            for(int t=dir==3?27:21;t<=45;t++)for(int u=-r;u<=r;u++)
                world.put(key(u,t,turn+dir),paint.material(u,t,false));
        }
        // A misaligned, closed end in front of the undivided east arm.
        for(int i=13;i<=19;i++)for(int u=-13;u<=13;u++)
            world.put(key(i,u,turn),i==19||Math.abs(u)==13?"white_concrete":"gray_concrete");
        Plan p;
        int dx=click,dz=0;
        if(click==26){
            var s=road(6,4);s.bend=3;s.divider=2;s.length=29;
            var scan=new StreetJoin(null,BlockPos.of(key(dx,0,turn)),(turn+1)&3,world);
            var node=StreetHub.stamp(scan,s);
            require(node!=null&&node.openCount()==4,"stamp lost arm");
            var part=new Plan();node.draw(part,true,null);
            p=new Plan();p.paste(part,dx,0,0,1);
        }else{
            var scan=new StreetJoin(null,BlockPos.of(key(dx,0,turn)),turn,world);
            var patch=scan.crossingRepair();
            require(patch!=null,"wide crossing ignored "+click);
            p=new Plan();p.paste(patch.plan(),dx,0,dz,0);
        }
        apply(world,p,turn);
        for(int dir=0;dir<4;dir++){
            int edge=divided&&(dir&1)==0?13:12;
            for(int t=0;t<=30;t++)for(int u=-11;u<=11;u++){
                var tile=world.get(key(u,t,turn+dir));
                if(divided&&dir==1&&t>edge+5&&u==0)require(tile.equals("moss_block"),"lost median "+t);
                else require(RoadCut.road(tile),"closed arm "+dir+" "+t+" "+u);
                if(t>=edge+2&&t<=edge+4)
                    require(RoadCut.paint(tile)==(u%2!=0),"bad crossing stripes");
                if(dir==3&&t>edge+5)require(RoadCut.paint(tile)==(u%4==0&&t%6<3),"wrong dashes at "+u+" "+t);
            }
        }
        require(!RoadCut.road(world.get(key(16,16,turn))),"corner overwritten");
    }
    private static void tee(int turn,int depth){
        var world=new HashMap<Long,String>();
        var s=road(2,3);
        s.length=51;s.fixtures=s.trees=false;
        var line=new Streets(new Plan(),s);
        int centre=s.length-1+depth;
        for(int x=-50;x<=50;x++)for(int z=-6;z<=75;z++){
            int u=z-centre;
            String b=Math.abs(u)<=7?line.material(u,x,false):"grass_block";
            world.put(key(x,z,turn),b);
        }
        var scan=new StreetJoin(null,new BlockPos(0,-61,0),turn,world);
        var tip=StreetEnds.ends(s).getLast();
        var hub=StreetHub.incoming(scan,s,tip);
        require(hub!=null&&hub.openCount()==3,"missed T "+turn+" "+depth);
        var p=Projects.generate(s);
        StreetEnds.open(p,s,tip);
        hub.draw(p,true,tip);
        apply(world,p,turn);
        for(int k=-3;k<=3;k++){
            for(int x=-16;x<=16;x++)
                require(RoadCut.road(world.get(key(x,centre+k,turn))),"T severed main street");
            for(int t=0;t<=18;t++)require(RoadCut.road(world.get(key(k,centre-t,turn))),"T blocked entry");
            require(!RoadCut.road(world.get(key(k,centre+5,turn))),"T opened fourth side");
        }
    }

    private static void curve(int turn,int shift){
        var world=new HashMap<Long,String>();
        int x=81,z=13+shift;
        for(int u=-50;u<=50;u++)for(int v=-50;v<=50;v++)
            world.put(key(u+x,v+z,turn),Math.abs(u)<=12&&Math.abs(v)<=12?"gray_concrete":"smooth_stone");
        for(int dir:new int[]{0,2,3}){
            var painter=new Streets(new Plan(),road(6,4));
            for(int k=18;k<46;k++)for(int j=-12;j<=12;j++)
                world.put(key(x+Plan.rx(j,k,dir),z+Plan.rz(j,k,dir),turn),painter.material(j,k,false));
        }
        var s=road(6,4);s.divider=2;s.marking=1;s.bend=4;s.route=new int[]{66,13};
        s.fixtures=s.trees=false;
        var scan=new StreetJoin(null,new BlockPos(0,-61,0),turn,world);
        var tip=StreetEnds.ends(s).getLast();
        var hub=StreetHub.incoming(scan,s,tip);
        require(hub!=null&&hub.openCount()==4,"missed curve "+turn+" "+shift);
        var p=Projects.generate(s);
        StreetEnds.open(p,s,tip);
        hub.draw(p,true,tip);
        apply(world,p,turn);
        for(int j=-10;j<=10;j++)for(int k=-21;k<23;k++){
            if(k< -17&&Math.abs(j)<=2)continue;
            String tile=world.get(key(x+k,z+j,turn));
            require(tile!=null&&RoadCut.road(tile),"blocked curve "+k+" "+j+" "+tile);
        }
        for(int u=-10;u<=10;u++)for(int v=-10;v<=10;v++)
            require(RoadCut.asphalt(world.get(key(x+u,z+v,turn))),"paint in crossing");
    }

    private static void ring(){
        Settings s=road(4,3);s.divider=2;s.marking=1;s.bend=4;s.loop=2;s.radius=51;s.route=new int[]{51,0};
        s.fixtures=false;s.trees=false;s.clamp();
        var p=Projects.generate(s);
        int[] white=new int[8];
        p.forEach((x,y,z,b)->{
            double r=Math.hypot(x,z);
            if(y==0&&b.equals("white_concrete")&&Math.abs(Math.abs(r-51)-5)<1.5)
                white[(r<51?0:4)+(x<0?1:0)+(z<0?2:0)]++;
        });
        for(int i:white)require(i>25,"missing inner or outer lane "+java.util.Arrays.toString(white));
        System.out.println("Round marking quadrants "+java.util.Arrays.toString(white));
    }
    public static void main(String[] args) {
        int n=0;
        // Bits in mask follow the local rotations south, west, north, east.
        for(int walk:new int[]{3,6})for(int mask:new int[]{5,10,7,11,13,14,15})for(int[] aim:new int[][]{{0,0},{1,2},{-2,1},{-1,-2}}){
            junction(mask,aim[0],aim[1],2,2,walk);n++;
            if(mask!=5&&mask!=10)for(int w:new int[]{4,6}){
                junction(mask,aim[0],aim[1],w,2,walk);
                junction(mask,aim[0],aim[1],2,w,walk);n+=2;
            }
        }
        System.out.println("Junction passes "+n);
        int added=0;
        for(int turn=0;turn<4;turn++)for(boolean b:new boolean[]{false,true}){
            for(int side:new int[]{-1,1}){elbows(turn,side,b);added++;}
            for(int dx:new int[]{0,-14,3,26}){avenue(turn,b,dx);added++;}
        }
        System.out.println("Overlapping elbows and six-lane junctions "+added);
        for(int turn=0;turn<4;turn++){
            for(int distance:new int[]{-2,0,4,8})tee(turn,distance);
            for(int shift:new int[]{-2,0,2})curve(turn,shift);
        }
        System.out.println("Overlapping T streets and shifted curves 28");
        ring();
    }
}
