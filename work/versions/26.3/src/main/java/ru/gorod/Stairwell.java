package ru.gorod;

/** Four blocks of rise in two opposite flights with a common return landing. */
final class Stairwell {
    static boolean build(Plan p,Settings s,int x,int z,int floors){
        if(!s.stairs||floors<2||x<4||x+4>=s.width||z<6||z+4>=s.depth)return false;
        for(int f=0;f<floors;f++)for(int i=-3;i<=3;i++)for(int j=-5;j<=3;j++){
            if(p.get(x+i,4*f,z+j).equals("air")||!p.get(x+i,4*f+1,z+j).equals("air")||
                !p.get(x+i,4*f+2,z+j).equals("air"))return false;
        }
        for(int f=0;f<floors;f++){
            int y=f*4;
            Digits.floor(p,x,y,z-5,f+1);
            // Reserve the entire landing before the apartment planner runs.
            p.landings.add(new Plan.Unit(f,x,y,z));
            for(int side:new int[]{-1,1}){
                p.fill(x+side*3,y+1,z,x+side*3,y+3,z+2,"light_gray_stained_glass");
                p.fill(x+side*3,y+1,z-1,x+side*3,y+3,z-1,"stripped_spruce_wood");
                if(s.lights)p.set(x+side*3,y+2,z-1,"ochre_froglight");
            }
            p.fill(x-3,y+1,z+3,x+3,y+3,z+3,"polished_andesite");
            p.fill(x,y+1,z,x,y+3,z+1,"glass");
            if(f+1==floors){
                p.fill(x-2,y+1,z,x-1,y+1,z,"iron_bars[east=true,west=true]");
                p.fill(x+1,y+1,z+1,x+2,y+1,z+1,"iron_bars[east=true,west=true]");
                continue;
            }
            p.fill(x-2,y+4,z,x+2,y+4,z+2,"air");
            p.fill(x-2,y+2,z+2,x+2,y+2,z+2,"smooth_stone");
            for(int i=1;i<=2;i++){
                p.set(x-i,y+1,z,"smooth_quartz_stairs[facing=south]");
                p.set(x-i,y+2,z+1,"smooth_quartz_stairs[facing=south]");
                p.set(x+i,y+3,z+1,"smooth_quartz_stairs[facing=north]");
                p.set(x+i,y+4,z,"smooth_quartz_stairs[facing=north]");
            }
            p.set(x,y+4,z,"polished_andesite");p.set(x,y+4,z+1,"glass");
        }
        p.note("Лестничные марши",(floors-1)*2);p.note("Номера этажей",floors);
        return true;
    }
}
