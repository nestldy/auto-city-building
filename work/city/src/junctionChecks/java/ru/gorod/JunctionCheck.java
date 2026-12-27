package ru.gorod;

import java.util.HashMap;
import net.minecraft.util.math.BlockPos;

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
            BlockPos at=cursor.add(x,0,z);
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
        ring();
    }
}
