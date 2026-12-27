package ru.gorod;

import java.util.List;

final class Rivers {
    final Plan p;final Settings s;
    final int r,depth,style;
    final String paving,cap,wall;
    Rivers(Plan p,Settings s){
        this.p=p;this.s=s;r=s.waterWidth/2;depth=s.waterDepth;style=s.variant;
        var ids=Buildings.palette(s);p.palette(ids);paving=ids[12];cap=ids[14];
        wall=s.materials[13].isEmpty()?switch(style){
            case 0->"clay";case 2->"bricks";case 4->"spruce_planks";case 5->"mossy_stone_bricks";default->"stone_bricks";
        }:ids[13];
    }
    void cell(int x,int z,int d,int t){
        int hash=Math.floorMod(x*839+z*79+s.seed,37);
        int edge=Math.abs(d)-r;
        if(edge<=0){
            int bottom=depth;
            if(style==0||style==5)bottom=Math.min(depth,1-edge*2+hash%2);
            String bed=style==2?"stone_bricks":hash<6?"clay":hash<14?"gravel":"sandstone";
            p.set(x,-bottom,z,bed);
            p.fill(x,1-bottom,z,x,0,z,"water");
            if(style==0&&edge==0&&hash<2&&t>1)p.set(x,1,z,"lily_pad");
            return;
        }
        if(edge==1)p.fill(x,-depth,z,x,-1,z,style==4&&t%5==1?"stripped_spruce_log":wall);
        boolean wild=style==0||style==5&&edge>=Math.max(3,s.walk-1);
        String tile=wild?style==0&&edge==1&&hash<9?"gravel":"grass_block":edge==1||edge==s.walk?cap:paving;
        if(style==4)tile=t%6==0?"stripped_spruce_log[axis=x]":paving;
        if(style==3&&edge==2&&t%6==0)tile=s.fixtures?"sea_lantern":cap;
        p.set(x,0,z,tile);
        if(s.edge&&edge==1&&s.walk>1){
            if(style==4)p.set(x,1,z,s.path()?"spruce_fence[east=true,west=true,north=true,south=true]":"spruce_fence[north=true,south=true]");
            else if(t%6==0){
                p.set(x,1,z,"stone_brick_wall");p.set(x,2,z,s.fixtures?"sea_lantern":"stone_bricks");
                p.set(x,3,z,"smooth_stone_slab");
            }else p.set(x,1,z,"stone_brick_slab");
        }
        if(wild&&edge==1&&hash%5==1)p.set(x,1,z,hash%2==0?Garden.FLOWER:Garden.BUSH);
        else if(wild&&hash%7==3&&s.beds)p.set(x,1,z,"short_grass");
    }
    void finish(List<Transport.Frame> samples){
        if(samples.isEmpty())return;
        double length=samples.getLast().distance();
        for(int side:new int[]{-1,1}){
            double next=4+(side>0?1:0);int n=0;
            for(var f:samples){
                if(f.distance()<next||f.distance()>length-3)continue;
                next+=Math.max(5,s.spacing/2.0);
                var a=f.at(side*(r+Math.max(1,s.walk-1)));
                int x=a.x(),z=a.z();
                if(p.get(x,0,z).equals("air")||p.get(x,0,z).equals("water")||!p.get(x,1,z).equals("air"))continue;
                boolean wide=s.walk>=3;
                int dir=Math.abs(f.nx())>.7?side*f.nx()>0?1:3:side*f.nz()>0?2:0;
                int slot=n++%4;
                Plan prop=new Plan();
                if(slot%2==0&&s.fixtures)Garden.light(prop,0,0,s.lamp);
                else if(wide&&s.trees&&(slot!=3||!s.benches||style==0))Garden.tree(prop,0,0,s.tree,4+slot%2);
                else if(wide&&s.benches)Garden.bench(prop,0,0,dir);
                else continue;
                StreetLights.tree(p,x,z,prop);
                for(var entry:prop.features.entrySet())p.note(entry.getKey(),entry.getValue());
            }
        }
        p.note("Укреплённое русло");p.note("Берега",2);
    }
}
