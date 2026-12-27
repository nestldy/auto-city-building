package ru.gorod;

import java.util.ArrayList;
import java.util.List;

/** A lantern, both cantilevers, their covers and their support form a single fixture. */
final class StreetLights {
    record Part(int x,int y,int z,String id){}
    static List<Part> parts(int x,int z,int dx,int dz,int lamp,String kerb){
        List<Part> blocks=new ArrayList<>(18);
        boolean wide=lamp==4||lamp==6;
        int h=switch(lamp){case 0,3->4;case 1->7;case 4,6->9;default->6;};
        String glow=lamp==0||lamp==3||lamp==5?"ochre_froglight":"sea_lantern";
        String pole=lamp==1||wide?"andesite_wall":"polished_blackstone_wall";
        blocks.add(new Part(x,1,z,glow.equals("ochre_froglight")?"polished_blackstone":kerb));
        for(int y=2;y<h;y++)blocks.add(new Part(x,y,z,pole));
        if(lamp==0||lamp==5){
            blocks.add(new Part(x,h,z,glow));blocks.add(new Part(x,h+1,z,"polished_blackstone_slab"));
            if(lamp==5)blocks.add(new Part(x,h+2,z,"iron_bars"));
        }else{
            int arm=lamp==1?2:wide?3:1;
            blocks.add(new Part(x,h,z,lamp==2||lamp==3?"polished_blackstone":"light_gray_concrete"));
            int arms=lamp==2||lamp==3?2:1;
            for(int j=0;j<arms;j++)for(int i=1;i<=arm+1;i++){
                int a=x+(j==0?1:-1)*dx*i,b=z+(j==0?1:-1)*dz*i;
                boolean lit=lamp!=3&&(i==arm||wide&&i==2);
                String beam=lamp==3?"polished_blackstone_slab[type=top]":"smooth_stone_slab[type=top]";
                blocks.add(new Part(a,h,b,lit?glow:beam));
                if(lit)blocks.add(new Part(a,h+1,b,"smooth_stone_slab[type=bottom]"));
                if(lamp==3&&i==2)blocks.add(new Part(a,h-1,b,glow));
            }
        }
        return blocks;
    }
    static void place(Plan p,int x,int z,int dx,int dz,int kind,String kerb){
        var group=parts(x,z,dx,dz,kind,kerb);
        for(var a:group)if(!p.get(a.x,a.y,a.z).equals("air"))return;
        for(var a:group)p.set(a.x,a.y,a.z,a.id);
        p.fixtures.add(group);
    }
    // A roadside tree is indivisible too. Never leave just one side of its crown.
    static void tree(Plan p,int x,int z,Plan tree){
        var group=new ArrayList<Part>();
        tree.forEach((u,y,v,id)->group.add(new Part(x+u,y,z+v,id)));
        for(var a:group)if(a.y>0&&!p.get(a.x,a.y,a.z).equals("air"))return;
        for(var a:group)p.set(a.x,a.y,a.z,a.id);
        p.fixtures.add(group);
    }
    static void prune(Plan p){
        for(var group:p.fixtures){
            boolean broken=false;
            for(var a:group)if(!p.get(a.x,a.y,a.z).equals(a.id)){broken=true;break;}
            if(broken)for(var a:group)if(a.y>0&&p.get(a.x,a.y,a.z).equals(a.id))p.set(a.x,a.y,a.z,"air");
        }
    }
}