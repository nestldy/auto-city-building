package ru.gorod;

import java.util.*;

public final class ExpansionCheck {
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void rejects(Runnable r){
        try{r.run();}catch(IllegalArgumentException ex){return;}
        throw new AssertionError("Invalid forest accepted");
    }
    static void forest(){
        var ground=new ArrayList<Woodland.Cell>();
        for(int x=-26;x<=26;x++)for(int z=-26;z<=26;z++)
            if(x*x+z*z<26*26&&x*x+z*z>6*6)ground.add(new Woodland.Cell(x,(x+26)/8,z));
        Woodland.Options o=new Woodland.Options();
        o.models=new int[]{4,5,4,-1,999};
        Woodland.Check fits=(tree,p)->tree.base().x()>-18;
        var a=Woodland.scatter(ground,o,fits);
        require(a.count()>8&&a.count()<=Woodland.MAX_TREES&&!a.full(),"Scatter "+a.count());
        Collections.reverse(ground);
        require(Arrays.equals(a.sites(),Woodland.scatter(ground,o,fits).sites()),"Order-dependent trees");
        Set<Integer> ids=new HashSet<>(),rot=new HashSet<>(),heights=new HashSet<>(),residue=new HashSet<>();
        for(int i=0;i<a.sites().length;i+=6){
            int[] d=a.sites();
            var c=new Woodland.Cell(d[i],d[i+1],d[i+2]);
            require(c.x()>-18&&ground.contains(c),"Outside stroke");
            ids.add(d[i+3]);heights.add(d[i+4]);rot.add(d[i+5]);residue.add(Math.floorMod(c.x(),5));
        }
        require(ids.equals(Set.of(4,5))&&rot.size()>1&&heights.size()>1&&residue.size()>2,"Lost variation");
        var p=Woodland.replay(a.sites(),o.margin,fits);
        require(a.plan().size()==p.size(),"Block count mismatch");
        p.forEach((x,y,z,b)->require(b.equals(a.plan().get(x,y,z)),"Mismatch"));
        rejects(()->Woodland.replay(a.sites(),o.margin,(tree,q)->false));
        rejects(()->Woodland.replay(new int[5],2,fits));
        rejects(()->Woodland.replay(new int[]{0,0,0,999,14,0},2,fits));
        rejects(()->Woodland.replay(new int[]{0,0,0,4,14,0,0,0,0,4,14,1},2,fits));
        o.seed++;
        require(!Arrays.equals(a.sites(),Woodland.scatter(ground,o,fits).sites()),"Variant ignored");
        o.models=new int[0];
        for(int k=0;k<Forest.species.length;k++){
            o.mix=1<<k;
            var group=Woodland.scatter(ground,o,fits);
            require(group.count()>0,"Empty species "+k);
            for(int j=3;j<group.sites().length;j+=6)
                require(Forest.species(group.sites()[j])==k,"Mixed species");
        }
        int[][] small=Woodland.grove(24,7,9);
        require(Arrays.deepEquals(small,Woodland.grove(24,7,9))&&!Arrays.deepEquals(small,Woodland.grove(24,7,42)),"Grove seed");
        System.out.println("Forest scatter, exclusions, mixed models, all species, replay and validation OK.");
    }
    static void buildings(){
        Set<Integer> icons=new HashSet<>();
        int count=0,max=0;
        for(int mode:new int[]{0,3,4})for(int id=mode==0?60:mode==3?42:44;id<Catalog.items(mode).length;id++){
            for(int v=0;v<4;v++){
                Settings s=Catalog.fresh(mode,3257);Designs.select(s,id,v);
                String title=mode+"/"+id+" v"+v;
                require(Catalog.current(s)==id&&s.design==v&&!s.group(),title+" selection");
                int icon=Designs.art(mode,id,v);
                require(icons.add(icon)&&icon>=Transport.icon(Transport.GROUPS.length,0),title+" icon");
                if(v==0)require(icon==Catalog.icon(mode,id),title+" icon mismatch");
                int value=Projects.generate(s.copy()).size();max=Math.max(value,max);count++;
                require(value>100&&value<260000,title+" invalid size");
                if(mode==3){
                    for(int size=0;size<3;size++){
                        Settings a=s.copy();
                        if(size==0){a.width=a.minWidth();a.depth=a.minDepth();a.floors=1;}
                        if(size==2){a.width=a.maxWidth();a.depth=a.maxDepth();a.floors=Math.min(6,a.maxFloors());}
                        a.clamp();
                        Plan plan=Projects.generate(a);
                        require(plan.minX()>=0&&plan.maxX()<a.width&&plan.minZ()>=0&&plan.maxZ()<a.depth,
                            title+" bounds "+plan.minX()+","+plan.minZ()+".."+plan.maxX()+","+plan.maxZ()+" in "+a.width+"x"+a.depth);
                        if(id>=60&&id<=62)require(plan.gates.stream().filter(Plan.Gate::main).count()==1,title+" gate count");
                        if(id==58)require(plan.get(0,1,a.depth-4).equals(Railway.STEEL)||plan.get(0,1,a.depth-7).equals(Railway.STEEL),title+" platform");
                    }
                }
            }
        }
        require(icons.size()==148,"Missing icons");
        var q=Catalog.fresh(2,990);
        q.plots=new int[]{22,22,22,22};q.services=new int[]{42,60,54,58};
        q.clamp();Plan district=Projects.generate(q);
        require(!district.gates.isEmpty(),"Parking missing from quarter");
        q.plots=new int[4];q.fronts[0]=17;q.fronts[1]=28;q.clamp();
        require(Designs.faceId(q.fronts[1])==71&&Projects.generate(q).size()>100,"New quarter facade");
        for(int i=52;i<60;i++){
            var h=Catalog.fresh(0,3257);Designs.select(h,i,0);h.fronts[0]=20;h.clamp();
            require(h.group()&&Projects.generate(h).size()>100,"Legacy group "+i);
        }
        System.out.println("New designs: "+count+", largest default variation: "+max+". Parcel limits, gates, district, facade and legacy groups OK.");
    }
    public static void main(String[] args){forest();buildings();}
}
