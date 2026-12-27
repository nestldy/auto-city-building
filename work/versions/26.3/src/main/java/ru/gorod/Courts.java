package ru.gorod;

/** The caller owns a paved rectangle. Decoration never crosses a party wall. */
final class Courts {
    private static final int[] TYPES={0,8,15,13,17,9,23,20,1};
    static void add(Plan p,Settings s,int x,int z,int width,int depth){
        if(s.court==0)return;
        int w=(width-1)|1,d=(depth-1)|1;
        if(w<13||d<13)throw new IllegalArgumentException("Для двора нужно 13 × 13 блоков");
        Settings a=s.copy();a.mode=4;a.space=TYPES[s.court];a.width=w;a.depth=d;
        a.curves=false;a.clearX=a.clearZ=0;a.edits=new int[0];a.rowCount=1;
        a.edge=true;a.amenity=s.court==3?1:0;a.paving=s.sidewalk==2?1:s.sidewalk==4?2:0;
        a.pattern=s.court==3?3:2;a.fixtures=s.lights;a.beds=true;a.tree=s.court==5?4:Math.min(4,s.tree);
        a.benches=true;a.canopy=true;a.pathWidth=3;a.density=Math.max(1,s.density);
        Plan yard=new Plan();
        if(s.court==8){
            for(int i=0;i<w;i++)for(int j=0;j<d;j++)
                yard.set(i,0,j,j==1||j==d-2||i%8==0?"polished_andesite":"smooth_stone");
            for(int i=3;i<w-2;i+=8){
                if(s.trees)Garden.tree(yard,i,d-4,a.tree,5);
                Garden.bench(yard,i,3,0);
                if(i+4<w-1&&s.lights)Garden.light(yard,i+4,3,1);
                yard.fill(i-1,1,d-3,i+1,1,d-3,Garden.FLOWER);
            }
        }else Spaces.create(yard,a);
        p.note(Designs.COURTS[s.court]);
        // A court has a single entrance from the house. Leave the edge clear at the passage.
        int left=x+(width-w)/2,front=z+(depth-d)/2;
        if(yard.minX()>=0&&yard.maxX()<w&&yard.minZ()>=0&&yard.maxZ()<d)p.paste(yard,left,0,front,0);
        else{
            yard.features.forEach(p::note);
            yard.forEach((u,y,v,b)->{
                if(u>=0&&u<w&&v>=0&&v<d){
                    p.set(left+u,y,front+v,b);p.role(left+u,y,front+v,yard.role(u,y,v));
                }
            });
        }
    }
    static void site(Plan p,Settings s){
        int w=(s.width+s.gap)*s.rowCount-s.gap;
        int end=s.depth+1+(s.court==0?0:s.courtDepth+1);
        String tile=Buildings.palette(s)[12];
        int x0=Math.min(-2,p.minX()),x1=Math.max(w+1,p.maxX());
        int z0=Math.min(-2,p.minZ()),z1=Math.max(end,p.maxZ());
        for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
            if(p.get(x,0,z).equals("air"))p.set(x,0,z,tile);
        if(s.court>0)for(int i=0;i<s.rowCount;i++)
            add(p,s,i*(s.width+s.gap),s.depth+2,s.width,s.courtDepth);
    }
}