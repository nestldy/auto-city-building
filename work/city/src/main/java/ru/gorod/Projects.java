package ru.gorod;

final class Projects {
    static Plan generate(Settings s) {
        Plan p=new Plan();
        if(s.mode==5){
            int k=s.space,trees=Props.count(5);
            var piece=Forest.active(s)?Forest.current(s).make(s.treeHeight,s.treeSpan):Props.create(k<trees?5:6,k<trees?k:k-trees,1+s.detail,0);
            int dx=piece.maxX()-piece.minX()+1+s.clearX,dz=piece.maxZ()-piece.minZ()+1+s.clearX;
            if((long)piece.size()*(s.density+1)*s.rowCount>260000)throw new IllegalArgumentException("Уменьши число деревьев");
            for(int j=0;j<=s.density;j++)for(int i=0;i<s.rowCount;i++){
                p.paste(piece,i*dx-((s.rowCount-1)*dx)/2,0,j*dz,0);
                p.note(Catalog.label(s));
            }
        }else if(s.mode==4)Spaces.create(p,s);
        else if(s.mode==3)Civic.create(p,s);
        else if(s.mode==0&&s.rowCount>1){
            for(int i=0;i<s.rowCount;i++){
                Settings a=s.copy();a.rowCount=1;
                a.seed+=0x1832a7*i;
                Plan house=new Plan();
                Buildings.generate(house,a);
                p.paste(house,i*(s.width+s.gap),0,0,0);
            }
            int width=(s.width+s.gap)*s.rowCount-s.gap;
            if(s.gap>0&&s.gap<=s.paveGap){
                String tile=Buildings.palette(s)[12];
                for(int n=1;n<s.rowCount;n++){
                    int end=n*(s.width+s.gap);
                    for(int x=end-s.gap;x<end;x++)for(int z=-2;z<s.depth;z++)
                        if(p.get(x,0,z).equals("air"))p.set(x,0,z,tile);
                }
            }
            for(int x=-3;x<=width+2;x++){
                p.fill(x,0,-6,x,0,-3,"smooth_stone");
                if(x>=0&&x%8==0&&s.trees){
                    p.set(x,0,-5,"moss_block");
                    p.fill(x,1,-5,x,2,-5,"oak_log");
                    p.fill(x-1,3,-6,x+1,5,-4,"oak_leaves[persistent=true]");
                }
            }
        }else if(s.mode==0) Buildings.generate(p,s);
        else Streets.generate(p,s);
        if(s.mode==0&&!s.group())Courts.site(p,s);
        Parts.apply(p,s);
        Rig.retrace(p,s);
        if(p.size()==0)throw new IllegalArgumentException("Нет блоков для постройки");
        return p;
    }
}