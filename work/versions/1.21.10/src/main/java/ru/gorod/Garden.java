package ru.gorod;

/** Small, self-contained pieces shared by streets, forecourts and parks. */
final class Garden {
    static final String LEAF="oak_leaves[persistent=true]", BUSH="azalea_leaves[persistent=true]", FLOWER="flowering_azalea_leaves[persistent=true]";
    static void tree(Plan p,int x,int z,int kind,int h){
        if(kind>=5){Props.tree(p,x,z,kind,1,false);p.note("Деревья");return;}
        String species=switch(kind){case 1->"birch";case 3->"spruce";case 4->"cherry";default->"oak";};
        String leaf=species+"_leaves[persistent=true]";
        if(!p.get(x,1,z).equals("air"))return;
        p.note("Деревья");p.set(x,0,z,"moss_block");
        p.fill(x,1,z,x,h,z,species+"_log");
        for(int y=h-2;y<=h+2;y++){
            int r=kind==3?(y==h-2?2:y>=h+2?0:1):y>=h+2?1:y==h-2?1:2;
            for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
                if(i*i+j*j>r*r+1||Math.abs(i*j)==4)continue;
                if(p.get(x+i,y,z+j).equals("air"))p.set(x+i,y,z+j,leaf);
            }
        }
        if(kind==3)p.set(x,h+3,z,leaf);
    }
    static void light(Plan p,int x,int z,int kind){
        if(kind==6){
            p.note("Фонари");p.fill(x,1,z,x,5,z,"andesite_wall");
            p.set(x,6,z,"light_gray_concrete");
            for(int i:new int[]{-1,1}){
                p.set(x+i,6,z,"sea_lantern");p.set(x+i,7,z,"smooth_stone_slab[type=bottom]");
            }
            return;
        }
        p.note("Фонари");int h=kind==3?3:kind==4?6:4;
        String metal=kind%2==0?"polished_blackstone_wall":"andesite_wall";
        p.fill(x,1,z,x,h-1,z,metal);
        p.set(x,h,z,kind%2==0?"ochre_froglight":"sea_lantern");
        p.set(x,h+1,z,"polished_blackstone_slab");
        if(kind==2||kind==5)for(int a:new int[]{-1,1}){
            p.set(x+a,h-1,z,"polished_blackstone_slab[type=top]");
            p.set(x+a,h,z,"ochre_froglight");p.set(x+a,h+1,z,"polished_blackstone_slab[type=bottom]");
        }
    }
    static void bench(Plan p,int x,int z,int face){
        p.note("Скамейки");String dir=new String[]{"north","east","south","west"}[face];
        for(int i=-1;i<=1;i++)
            p.set(x+((face&1)==0?i:0),1,z+((face&1)==1?i:0),"spruce_stairs[facing="+dir+"]");
    }
    static void kiosk(Plan p,int x,int z,String a,String b,boolean booth){
        for(int dx=-2;dx<=2;dx++){
            if(booth){
                p.fill(x+dx,1,z-1,x+dx,1,z+1,"spruce_planks");
                p.set(x+dx,2,z,dx%2==0?"melon":a);
            }
            if(Math.abs(dx)==2)for(int dz:new int[]{-1,1})p.fill(x+dx,1,z+dz,x+dx,3,z+dz,"dark_oak_fence");
            for(int dz=-2;dz<=2;dz++)p.set(x+dx,Math.abs(dz)==2?3:4,z+dz,dx%2==0?a:b);
        }
    }
    static void table(Plan p,int x,int z,String cloth){
        p.set(x,1,z,"oak_fence");p.set(x,2,z,"oak_pressure_plate");
        for(int a:new int[]{-1,1})p.set(x+a,1,z,a>0?"spruce_stairs[facing=east]":"spruce_stairs[facing=west]");
        if(cloth!=null){
            p.fill(x,1,z,x,3,z,"oak_fence");p.set(x,4,z,cloth);
            for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)if(Math.abs(i)+Math.abs(j)<=3&&(i!=0||j!=0))
                p.set(x+i,Math.max(Math.abs(i),Math.abs(j))==2?3:4,z+j,(i==0||j==0)?"white_wool":cloth);
        }
    }
}