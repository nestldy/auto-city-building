package ru.gorod;

import java.util.*;

/** A selected cell is a possible trunk, never a lattice of fixed planting positions. */
final class Woodland {
    static final int MAX_TREES=256, MAX_BLOCKS=240000, EDGE=96, RISE=96;
    private static final int STRIDE=6;
    record Cell(int x,int y,int z){}
    record Tree(Cell base,int id,int height,int turn){
        Forest.Model model(){return Forest.model(id);}
        int diameter(){return Math.min(38,model().breadth(height,0));}
        void write(int[] data,int i){
            data[i]=base.x;data[i+1]=base.y;data[i+2]=base.z;
            data[i+3]=id;data[i+4]=height;data[i+5]=turn;
        }
    }
    interface Check {boolean fits(Tree tree,Plan model);}
    record Layout(Plan plan,int[] sites,boolean full){
        int count(){return sites.length/STRIDE;}
    }

    static final class Options {
        int radius=12, height=13, density=58, variation=26, margin=2, mix=7, seed=3257;
        int[] models=new int[0];
        void clamp(){
            mix&=(1<<Forest.species.length)-1;
            if(mix==0)mix=7;
            radius=Math.clamp(radius,2,32);
            height=Math.clamp(height,5,36);
            density=Math.clamp(density,5,100);
            variation=Math.clamp(variation,0,45);
            margin=Math.clamp(margin,0,10);
            if(models==null)models=new int[0];
            models=Arrays.stream(models).filter(i->i>=0&&i<Forest.COUNT).distinct().limit(12).toArray();
        }
    }

    // The small, movable grove uses the same free placement principle as a brush stroke.
    static int[][] grove(int count,int step,int seed){
        var rng=new Random(seed^0x1afc258L);
        int[][] points=new int[count][2];
        if(count==1)return points;
        double radius=step*Math.sqrt(count)*.56;
        for(int i=0;i<count;i++){
            double best=-1;
            for(int j=0;j<48;j++){
                double angle=rng.nextDouble()*2*Math.PI,dist=Math.sqrt(rng.nextDouble())*radius;
                int x=(int)Math.round(Math.cos(angle)*dist),z=(int)Math.round(Math.sin(angle)*dist+radius);
                double near=Double.MAX_VALUE;
                for(int k=0;k<i;k++)near=Math.min(near,Math.hypot(x-points[k][0],z-points[k][1]));
                if(near>best){points[i][0]=x;points[i][1]=z;best=near;}
                if(near>=step*(.63+.28*rng.nextDouble()))break;
            }
        }
        return points;
    }
    private static List<int[]> pool(Options o){
        var groups=new ArrayList<int[]>();
        if(o.models.length>0){
            for(int id:o.models)groups.add(new int[]{id});
        }else for(int i=0;i<Forest.species.length;i++)if((o.mix&(1<<i))!=0){
            int kind=i;
            int[] ids=java.util.stream.IntStream.range(0,Forest.COUNT).filter(j->Forest.species(j)==kind).toArray();
            // Keep the species' proportions. Prefer models close to the chosen height.
            int[] similar=Arrays.stream(ids).filter(j->{
                var m=Forest.model(j);
                return m.h()>=o.height*.65&&m.h()<=o.height*1.65&&m.span()<m.h()*1.7;
            }).toArray();
            groups.add(similar.length>0?similar:ids);
        }
        return groups;
    }
    private static final class Models {
        final Map<Integer,Plan> cache=new HashMap<>();
        int blocks;
        Plan get(Tree t){
            int key=t.id*128+t.height;
            Plan shape=cache.get(key);
            if(shape!=null)return shape;
            shape=t.model().make(t.height,t.diameter());
            if(blocks+shape.size()<MAX_BLOCKS){cache.put(key,shape);blocks+=shape.size();}
            return shape;
        }
    }
    private static void paste(Plan out,Tree tree,Plan shape){
        var at=tree.base;
        var rotated=new HashMap<String,String>();
        shape.forEach((u,y,v,id)->{
            if(y==0)return; // A forest keeps the surrounding terrain intact.
            int x=at.x+Plan.rx(u,v,tree.turn),z=at.z+Plan.rz(u,v,tree.turn);
            if(id.contains("_leaves")&&!out.get(x,at.y+y,z).equals("air"))return;
            out.set(x,at.y+y,z,rotated.computeIfAbsent(id,b->Plan.turn(b,tree.turn)));
        });
        out.note(Forest.species[Forest.species(tree.id)]);
    }
    static Layout scatter(Collection<Cell> ground,Options o,Check check){
        o.clamp();
        var rng=new Random(o.seed);
        var terrain=new ArrayList<>(ground);
        terrain.sort(Comparator.comparingInt(Cell::x).thenComparingInt(Cell::z));
        Collections.shuffle(terrain,rng);
        var groups=pool(o);
        var models=new Models();
        var out=new Plan();
        int[] sites=new int[MAX_TREES*STRIDE];
        double[] radii=new double[MAX_TREES];
        double phase=rng.nextDouble()*2*Math.PI;
        int count=0,total=0,trials=0;
        // Variable-radius dart throwing. Smooth changes in spacing leave small clearings
        // and clumps. The candidate order is independent of brush motion and hash order.
        double gap=1.48-.0107*o.density;
        outer:for(Cell c:terrain){
            int[] candidates=groups.get(count%groups.size());
            if(count%groups.size()==0){
                Collections.shuffle(groups,rng);
                candidates=groups.getFirst();
            }
            int id=candidates[rng.nextInt(candidates.length)];
            int h=Math.clamp(Math.round(o.height*(100+rng.nextInt(-o.variation,o.variation+1))/100f),4,Math.min(52,Forest.model(id).maxHeight()));
            Tree t=new Tree(c,id,h,rng.nextInt(4));
            double patch=Math.sin(.117*c.x+phase)*Math.cos(.105*c.z-phase)+.38*Math.sin(.063*(c.x+c.z)+phase);
            double radius=Math.max(1.55,(.33*t.diameter()+.13*h)*gap*(1+.29*patch)*(.87+.26*rng.nextDouble()));
            for(int i=0;i<count;i++){
                int dx=c.x-sites[i*STRIDE],dz=c.z-sites[i*STRIDE+2];
                double limit=radius+radii[i];
                if(dx*dx+dz*dz<limit*limit)continue outer;
            }
            if(count==MAX_TREES||++trials>Math.max(800,count*15))return new Layout(out,Arrays.copyOf(sites,count*STRIDE),true);
            Plan model=models.get(t);
            if(!check.fits(t,model))continue;
            if(total+model.size()>MAX_BLOCKS)return new Layout(out,Arrays.copyOf(sites,count*STRIDE),true);
            total+=model.size();
            paste(out,t,model);
            t.write(sites,count*STRIDE);radii[count++]=radius;
        }
        return new Layout(out,Arrays.copyOf(sites,count*STRIDE),false);
    }
    static void checkLength(int n,int margin){
        if(n<STRIDE||n>STRIDE*MAX_TREES||n%STRIDE!=0||margin<0||margin>10)
            throw new IllegalArgumentException("Неверные параметры леса.");
    }
    static Plan replay(int[] data,int margin,Check check){
        checkLength(data.length,margin);
        var out=new Plan();
        var models=new Models();
        var seen=new HashSet<Cell>();
        int total=0;
        for(int i=0;i<data.length;i+=STRIDE){
            Cell c=new Cell(data[i],data[i+1],data[i+2]);
            Tree t=new Tree(c,data[i+3],data[i+4],data[i+5]);
            if(Math.abs(c.x)>EDGE||Math.abs(c.z)>EDGE||c.y<0||c.y>RISE||!seen.add(c)
               ||t.height<4||t.height>52||t.height>t.model().maxHeight()||t.turn<0||t.turn>3)
                throw new IllegalArgumentException("Неверное положение или размер дерева.");
            Plan shape=models.get(t);
            if((total+=shape.size())>MAX_BLOCKS)throw new IllegalArgumentException("Слишком большой лес.");
            if(!check.fits(t,shape))throw new IllegalArgumentException("Участок изменился или не загружен. Обнови предпросмотр леса.");
            paste(out,t,shape);
        }
        return out;
    }
}
