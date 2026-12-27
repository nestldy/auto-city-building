package ru.gorod;

import java.io.*;

/** Exsilit's Tree Repository. Local model coordinates only, without the world or its NBT. */
final class Forest {
    static final int START=22, COUNT=370, ICON=122+START;
    private static final String[] palette;
    private static final Model[] all=new Model[COUNT];
    static {
        try(var in=new DataInputStream(new BufferedInputStream(Forest.class.getResourceAsStream("/assets/gorod/exsilit.bin")))){
            if(in.readInt()!=COUNT)throw new IOException("Tree count");
            palette=new String[in.readInt()];
            for(int i=0;i<palette.length;i++)palette[i]=in.readUTF();
            for(int i=0;i<COUNT;i++){
                int n=in.readInt();
                int w=in.readUnsignedByte(),d=in.readUnsignedByte(),h=in.readUnsignedByte();
                int px=in.readUnsignedByte(),pz=in.readUnsignedByte();
                String group=in.readUTF();
                byte[] voxels=new byte[n*4];in.readFully(voxels);
                String title=switch(group){
                    case "birch"->"Берёза";case "spruce"->"Ель";case "jungle"->"Тропики";case "cherry"->"Сакура";
                    case "dark_oak"->"Тёмный дуб";case "dry"->"Сухое";case "palm"->"Пальма";case "acacia"->"Акация";
                    default->"Дуб";
                };
                int category=switch(group){
                    case "spruce"->6;case "jungle","palm","acacia"->7;case "cherry"->8;case "dry"->9;default->5;
                };
                all[i]=new Model(title+String.format(java.util.Locale.ROOT," %03d",i+1),category,w,d,h,px,pz,voxels);
            }
        }catch(IOException ex){throw new ExceptionInInitializerError(ex);}
    }
    static Model model(int id){
        if(id<0||id>=COUNT)throw new IllegalArgumentException("Неверный номер дерева");
        return all[id];
    }
    static boolean active(Settings s){return s.mode==5&&s.space>=START;}
    static Model current(Settings s){return model(s.space-START);}
    static final String[] species={"Дуб","Ель","Берёза","Сакура","Тёмный дуб","Акация","Пальма","Тропики","Сухое"};
    static int species(int model){
        String name=model(model).name();
        for(int i=0;i<species.length;i++)if(name.startsWith(species[i]+" "))return i;
        throw new IllegalArgumentException(name);
    }
    static void grove(Plan p,Settings s){
        var rng=new java.util.Random(s.seed);
        var main=current(s);
        int height=main.height(s),span=main.breadth(height,s.treeSpan);
        var chosen=new java.util.ArrayList<Integer>();
        for(int i=0;i<species.length;i++)if((s.forestMix&(1<<i))!=0)chosen.add(i);
        int cells=s.rowCount*(s.density+1);
        int step=Math.max(4,span+s.clearX);
        int[][] centres=Woodland.grove(cells,step,s.seed);
        for(int i=0;i<cells;i++){
            if(i%chosen.size()==0)java.util.Collections.shuffle(chosen,rng);
            String kind=species[chosen.get(i%chosen.size())];
            int percent=s.forestMin+rng.nextInt(s.forestMax-s.forestMin+1);
            int h=Math.max(3,Math.round(height*percent/100f)),diam=Math.max(3,Math.round(span*percent/100f));
            var candidates=new java.util.ArrayList<Model>();
            for(var model:all)if(model.name.startsWith(kind+" ")&&model.maxHeight()>=h&&model.maxSpan()>=diam)candidates.add(model);
            if(candidates.isEmpty())for(var model:all)if(model.name.startsWith(kind+" "))candidates.add(model);
            var model=candidates.get(rng.nextInt(candidates.size()));
            var tree=model.make(h,diam);
            if(p.size()+tree.size()>260000)throw new IllegalArgumentException("Уменьши размер или число деревьев");
            int x=centres[i][0],z=centres[i][1];
            int turn=rng.nextInt(4);
            var piece=new Plan();piece.paste(tree,x,0,z,turn);
            var group=new java.util.ArrayList<StreetLights.Part>();
            piece.forEach((u,y,v,id)->{
                if(p.get(u,y,v).equals("air")||!id.contains("_leaves"))p.set(u,y,v,id);
                group.add(new StreetLights.Part(u,y,v,id));
            });
            p.fixtures.add(group);p.note(kind);
        }
    }
    static void resize(Settings s,int step){
        if(!active(s)){s.detail+=step;return;}
        var m=current(s);
        s.treeHeight=Math.clamp(m.height(s)+step,3,m.maxHeight());
    }
    record Model(String name,int group,int w,int d,int h,int px,int pz,byte[] voxels){
        int span(){return Math.max(w,d);}
        int blocks(){return voxels.length/4;}
        double limit(){return Math.min(3.0,Math.cbrt(196000.0/blocks()));}
        int maxHeight(){return Math.min(160,(int)(limit()*h));}
        int maxSpan(){return Math.min(192,(int)(limit()*span()));}
        int height(Settings s){return s.treeHeight==0?h:Math.clamp(s.treeHeight,3,maxHeight());}
        int breadth(int height,int width){
            return Math.clamp(width==0?Math.round((float)span()*height/h):width,3,maxSpan());
        }
        String dimensions(){return w+" × "+d+" × "+h;}
        // Expanding fills each voxel's destination cuboid. When reducing, project
        // every original voxel and retain solid wood at the core of each branch.
        private static int low(int p,int n,int dst){return dst>=n?p*dst/n:(2*p+1)*dst/(2*n);}
        private static int high(int p,int n,int dst){return dst>=n?(p+1)*dst/n-1:low(p,n,dst);}
        private static boolean wood(String b){return b.contains("_log")||b.endsWith("_wood")||b.endsWith("_fence");}
        Plan make(int height,int width){
            int H=height==0?h:Math.clamp(height,3,maxHeight()),diameter=breadth(H,width);
            int W=Math.max(1,Math.round((float)w*diameter/span())),D=Math.max(1,Math.round((float)d*diameter/span()));
            int ox=(low(px,w,W)+high(px,w,W))/2,oz=(low(pz,d,D)+high(pz,d,D))/2;
            var p=new Plan();
            for(int i=0;i<voxels.length;i+=4){
                int x=voxels[i]&255,y=voxels[i+1]&255,z=voxels[i+2]&255;
                String id=palette[voxels[i+3]&255];
                int x1=high(x,w,W)-ox,y1=high(y,h,H)+1,z1=high(z,d,D)-oz;
                int x0=low(x,w,W)-ox,y0=low(y,h,H)+1,z0=low(z,d,D)-oz;
                for(int u=x0;u<=x1;u++)for(int j=y0;j<=y1;j++)for(int v=z0;v<=z1;v++){
                    if(j!=H&&wood(p.get(u,j,v))&&!wood(id))continue;
                    p.set(u,j,v,id);
                    if(j==1&&wood(id))p.set(u,0,v,"moss_block");
                }
            }
            if(p.size()>250000)throw new IllegalArgumentException("Уменьши размер дерева");
            return p;
        }
    }
}
