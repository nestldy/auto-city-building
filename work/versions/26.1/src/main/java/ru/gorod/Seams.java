package ru.gorod;

import java.util.*;

/** Columns are classified using the world at the foundation level. Only runs
 * ending at a real second facade or pavement count as gaps. */
final class Seams {
    static final int WALL=0,GROUND=1,PAVED=2,FACADE=3;
    interface Read { int test(int x,int z); }
    private final Read read;
    private final int limit;
    private final Map<Cell,Integer> cache=new HashMap<>();
    private static final int[][] DIR={{1,0},{-1,0},{0,1},{0,-1}};
    record Cell(int x,int z){
        Cell step(int i,int n){return new Cell(x+DIR[i][0]*n,z+DIR[i][1]*n);}
        Cell next(int i){return step(i,1);}
    }
    private final Set<Cell> tiles=new LinkedHashSet<>();
    Seams(Read read,int limit){this.read=read;this.limit=Math.clamp(limit,0,24);}
    private int kind(Cell c){
        if(c.x< -511||c.x>510||c.z< -511||c.z>510)return WALL;
        var k=cache.get(c);if(k!=null)return k;
        int b=read.test(c.x,c.z);cache.put(c,b);return b;
    }
    private boolean edge(Cell c,int axis){
        int perp=axis<2?2:0;
        int k=kind(c);
        if(k!=PAVED&&k!=FACADE)return false;
        for(int d=perp;d<=perp+1;d++){
            Cell n=c.next(d);
            if(kind(n)>=PAVED)return true;
            if(kind(n)==GROUND&&(kind(n.next(axis))>=PAVED||kind(n.next(axis^1))==FACADE))return true;
        }
        // A projecting column can be separated from the window line.
        return k==FACADE&&(kind(c.next(axis))>=PAVED||kind(c.step(axis,2))>=PAVED);
    }
    private int run(Cell start,int dir){
        for(int i=1;i<=limit+3;i++){
            Cell p=start.step(dir,i);
            if(kind(p)==GROUND)continue;
            if(i<2||!edge(p,dir))return 0;
            if(i<=limit+1)return i-1;
            // Windows can be recessed by one or two blocks between columns.
            if(kind(p)==FACADE)for(int side=dir<2?2:0;side<(dir<2?4:2);side++)
                for(int off=1;off<=3;off++)for(int depth=i-limit-1;depth<=2;depth++)
                    if(kind(p.step(side,off).step(dir^1,depth))==FACADE)return i-1;
            return 0;
        }
        return 0;
    }
    private void ray(int x,int z,int dir){
        Cell p=new Cell(x,z);
        int size=run(p,dir);
        for(int j=1;j<=size;j++)tiles.add(p.step(dir,j));
    }
    /** Fill a corner only where two perpendicular seams and their outside
     * pavements meet. The second pass is never used to expand a third time. */
    private void corners(){
        if(tiles.isEmpty())return;
        Set<Cell> across=new HashSet<>(),along=new HashSet<>();
        for(Cell p:tiles)for(int i=0;i<4;i++){
            if(tiles.contains(p.next(i)))continue;
            int k=run(p,i);
            for(int j=1;j<=k;j++)(i<2?across:along).add(p.step(i,j));
        }
        across.retainAll(along);tiles.addAll(across);
    }
    Set<Cell> connect(Plan plan){
        if(limit==0)return Set.of();
        int x0=plan.minX(),x1=plan.maxX(),z0=plan.minZ(),z1=plan.maxZ();
        // Sweep only from the outline. Never close courtyards or paths inside a plot.
        for(int z=z0;z<=z1;z++){
            int l=x0,r=x1;
            while(l<=r&&plan.get(l,0,z).equals("air"))l++;
            if(l>r)continue;
            while(r>l&&plan.get(r,0,z).equals("air"))r--;
            ray(l,z,1);ray(r,z,0);
        }
        for(int x=x0;x<=x1;x++){
            int l=z0,r=z1;
            while(l<=r&&plan.get(x,0,l).equals("air"))l++;
            if(l>r)continue;
            while(r>l&&plan.get(x,0,r).equals("air"))r--;
            ray(x,l,3);ray(x,r,2);
        }
        corners();
        tiles.removeIf(c->!plan.get(c.x,0,c.z).equals("air"));
        return tiles;
    }
    private int boundary(Cell c,int dir){
        for(int i=1;i<=limit;i++){
            Cell other=c.step(dir,i);
            if(kind(other)!=GROUND)return edge(other,dir)?i:0;
        }
        return 0;
    }
    private boolean strip(Cell c){
        if(kind(c)!=GROUND)return false;
        for(int i=0;i<4;i+=2){
            int a=boundary(c,i);
            if(a>0){
                int b=boundary(c,i+1);
                if(b>0&&a+b-1<=limit)return true;
            }
        }
        return false;
    }
    // A fully enclosed island is safe to fill even when the bordering walls
    // are not parallel. Stop on unknown terrain, never flood an open plain.
    private Set<Cell> courtyard(Cell start){
        var q=new ArrayDeque<Cell>();
        var island=new LinkedHashSet<Cell>();
        q.add(start);island.add(start);
        int faces=0;
        while(!q.isEmpty()){
            Cell a=q.poll();
            for(int i=0;i<4;i++){
                Cell b=a.next(i);
                if(island.contains(b))continue;
                int k=kind(b);
                if(k==WALL)return Set.of();
                if(k!=GROUND){if(edge(b,i))faces|=1<<i;continue;}
                if(Math.abs(b.x)>128||Math.abs(b.z)>128||island.size()>=8192)return Set.of();
                island.add(b);q.add(b);
            }
        }
        return faces==15?island:Set.of();
    }
    Set<Cell> repair(){
        if(limit==0)return Set.of();
        Cell start=new Cell(0,0);
        if(kind(start)!=GROUND)return Set.of();
        var area=courtyard(start);
        if(!area.isEmpty())return area;
        // A manual click may span a wider recess than the automatic gap
        // setting. Only bridge between two verified opposite edges.
        return limit<24?new Seams(read,24).corridor():corridor();
    }
    private Set<Cell> corridor(){
        Cell start=new Cell(0,0);
        if(limit==0||kind(start)!=GROUND)return Set.of();
        var queue=new ArrayDeque<Cell>();
        var seen=new HashSet<Cell>();
        if(strip(start))queue.add(start);
        else{
            // The player may be pointing at the turn between two strips.
            for(int a=0;a<4;a++)for(int k=1;k<=limit;k++){
                var near=start.step(a,k);
                if(kind(near)!=GROUND)break;
                if(strip(near)){queue.add(near);break;}
            }
        }
        while(!queue.isEmpty()&&tiles.size()<8192){
            var cell=queue.remove();
            if(Math.abs(cell.x)>128||Math.abs(cell.z)>128||!seen.add(cell)||!strip(cell))continue;
            tiles.add(cell);
            for(int i=0;i<4;i++){
                Cell near=cell.next(i);
                if(!seen.contains(near))queue.add(near);
            }
            // Step around a corner where both legs are visible from the bend.
            {
                for(int i=0;i<4;i++)if(edge(cell.next(i),i)){
                    for(int j=i<2?2:0;j<(i<2?4:2);j++){
                        if(kind(cell.next(j))!=GROUND||kind(cell.next(j).next(i))!=GROUND)continue;
                        for(int k=1;k<=limit;k++){
                            Cell elbow=cell.step(j,k);
                            if(kind(elbow)!=GROUND)break;
                            if(kind(elbow.next(i))==GROUND&&strip(elbow.next(i))){queue.add(elbow.next(i));break;}
                        }
                    }
                }
            }
        }
        corners();
        if(!tiles.contains(start)||tiles.size()>8192)return Set.of();
        return tiles;
    }
}