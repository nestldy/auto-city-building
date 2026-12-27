package ru.gorod;

/** Scale a specimen once for the site, then lay out a continuous walk on both sides of it. */
final class Frontage {
    static Plan plant(Settings s,int maxSpan){
        int id=s.nature-1;
        if(id>=Forest.START){
            var model=Forest.model(id-Forest.START);
            int span=Math.min(maxSpan,model.span());
            return model.make(Math.min(25,Math.max(3,Math.round((float)model.h()*span/model.span()))),span);
        }
        int count=Props.count(5);
        if(id<0)return Props.create(5,1,1,0);
        return Props.create(id<count?5:6,id<count?id:id-count,maxSpan>=7?2:1,0);
    }
    static int room(Settings s){
        if(!s.trees||s.nature==0)return 0;
        int i=s.nature-1;
        if(i>=Forest.START)return Math.min(13,Forest.model(i-Forest.START).span())+2;
        return i<Props.count(5)?9:7;
    }
    static void street(Plan p,Settings s){
        if(!s.trees||s.nature==0&&s.rowCount==1)return;
        int w=(s.width+s.gap)*s.rowCount-s.gap;
        Plan tree=plant(s,Math.min(17,w-4));
        int depth=tree.maxZ()-tree.minZ()+1,wide=tree.maxX()-tree.minX()+1;
        int start=Math.min(-2,p.minZ()),base=start-2-tree.maxZ(),front=start-depth-3;
        String[] m=Buildings.palette(s);
        int x0=Math.min(-2,p.minX()),x1=Math.max(w+1,p.maxX());
        p.fill(x0,0,front,x1,0,start-1,m[12]);
        p.fill(x0,0,front,x1,0,front,m[14]);
        int slots=Math.max(1,w/Math.max(8,wide+3));
        for(int i=0;i<slots;i++){
            int left=Math.max(0,i*w/slots),right=(i+1)*w/slots-1;
            int x=(left+right-tree.minX()-tree.maxX())/2;
            int house=(x+s.gap/2)/(s.width+s.gap);
            int door=house*(s.width+s.gap)+s.width/2;
            if(Math.abs(x-door)<3)x=Math.clamp(door+(i%2==0?-4:4),left-tree.minX(),Math.max(left-tree.minX(),right-tree.maxX()));
            if(x+tree.maxX()>x1||x+tree.minX()<x0)continue;
            int z=base;
            int radius=Math.clamp(wide/4,1,3);
            int rz=Math.clamp(depth/3,1,3);
            for(int u=-radius;u<=radius;u++)for(int v=-rz;v<=rz;v++){
                int a=x+u,b=z+v;
                if(b<=front||b>=start-1||a<=x0||a>=x1)continue;
                if(Math.abs(u)==radius&&Math.abs(v)==rz)p.set(a,0,b,s.lights?"sea_lantern":m[14]);
                else p.set(a,0,b,"moss_block");
            }
            StreetLights.tree(p,x,z,tree);
            if(depth>=6){
                int bx=x+((x>door)?1:-1)*(radius+3);
                if(bx-1>=left&&bx+1<=right&&Math.abs(bx-door)>=3){
                    int bz=Math.clamp(z,front+2,start-2);
                    if(p.get(bx,1,bz).equals("air")&&p.get(bx-1,1,bz).equals("air")&&p.get(bx+1,1,bz).equals("air"))
                        Garden.bench(p,bx,bz,2);
                }
            }
            p.note("Посадки у фасада");
        }
    }
    static void patio(Plan p,Settings s,int x0,int z0,int w,int d){
        int m=x0+w/2,n=z0+d/2;
        int half=Math.min(w,d)/2;
        for(int x=x0;x<x0+w;x++)for(int z=z0;z<z0+d;z++){
            int u=Math.abs(x-m),v=Math.abs(z-n);
            boolean rim=u==w/2||v==d/2;
            boolean corner=u>=w/2-2&&v>=d/2-2&&u>1&&v>1;
            String b=rim?"smooth_stone":corner?"moss_block":u==0||v==0?"smooth_sandstone":"polished_andesite";
            if(s.lights&&rim&&u==w/2&&v==d/2)b="sea_lantern";
            p.set(x,0,z,b);
            if(!rim&&corner&&u==w/2-1)p.set(x,1,z,v%2==0?Garden.FLOWER:Garden.BUSH);
        }
        if(half<3)return;
        for(int side:new int[]{-1,1}){
            int x=m+side*(w/2-1);
            p.fill(x,1,n-1,x,1,n+1,"spruce_stairs[facing="+(side<0?"west":"east")+"]");
        }
        if(half>=5&&s.trees){
            var plant=plant(s,Math.min(7,half-1));
            if(plant.minX()<2-w/2||plant.maxX()>w/2-2||plant.minZ()<2-d/2||plant.maxZ()>d/2-2){
                plant=new Plan();Streets.streetTree(plant,"birch",3);
            }
            p.fill(m-1,0,n-1,m+1,0,n+1,"moss_block");
            if(!p.get(m,1,n).equals("air"))return;
            int before=p.fixtures.size();
            StreetLights.tree(p,m,n,plant);
            if(p.fixtures.size()==before){
                p.set(m,1,n,"flowering_azalea");
                for(int sign:new int[]{-1,1})p.set(m,1,n+sign,Garden.BUSH);
            }
        }else{
            p.set(m,0,n,"moss_block");p.set(m,1,n,Garden.FLOWER);
            for(int side:new int[]{-1,1})p.set(m+side,1,n,"smooth_stone_slab");
        }
        p.note("Патио со скамейками");
    }
}