package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;

/** The preview and server use the same positions, including corners and setbacks. */
final class Rig {
    interface Painter {void box(float x,float y,float z,float w,float h,float d,int rgb);}
    record Block(int x,int y,int z,boolean deck){}
    final List<Block> cells=new ArrayList<>();
    Rig(List<Plan.Run> lines){
        var seen=new HashSet<Long>();
        for(var line:lines){
            int n=Math.abs(line.dx())+Math.abs(line.dz());

            for(int step=0;step<=n;step++){
                int x=line.x()+Integer.signum(line.dx())*step;
                int z=line.z()+Integer.signum(line.dz())*step;
                boolean pillar=step%4==0||step==n;
                int deck=line.rise()-1;
                for(int j=pillar?0:deck;j<=deck;j++){
                    int y=line.y()+j;
                    long key=((long)(x+1024)<<32)|((long)(z+1024)<<16)|y;
                    if(seen.add(key))cells.add(new Block(x,y,z,j==deck));
                }
            }
        }
        cells.sort(java.util.Comparator.comparingInt(Block::y));
    }
    void draw(float level,Painter out){
        for(var a:cells){
            if(a.y()>level)break;
            float x=a.x(),z=a.z(),y=a.y();
            out.box(x,y+.875f,z,1,.125f,1,0xe5cc79);
            if(a.deck())out.box(x,y,z,1,.08f,1,0xd4b356);
            for(float i=.04f;i<1;i+=.8f)for(float j=.04f;j<1;j+=.8f)
                out.box(x+i,y,z+j,.12f,.88f,.12f,0xdbc16d);
        }
    }
    static boolean supported(Settings s,int top){
        return s.building()||Parts.hasBuildings(s)||s.arena()||s.mode==4&&!s.ribbon()&&top>=10&&
            (s.space>=28&&s.space<=35||s.space==37||s.space==41);
    }
    static void retrace(Plan p,Settings s){
        p.runs.clear();
        if(s.speed==3||!s.scaffold||!supported(s,p.maxY()))return;
        int pad=s.clearance+4,left=p.minX()-pad,near=p.minZ()-pad;
        int w=p.maxX()-left+1+pad,d=p.maxZ()-near+1+pad;
        int[] top=new int[w*d];
        boolean[] occupied=new boolean[top.length],filled=new boolean[top.length],outside=new boolean[top.length];
        p.forEach((x,y,z,b)->{
            if(y<1||b.equals("cave_air"))return;
            int k=(z-near)*w+x-left;
            occupied[k]=true;
            // Keep the clearance around plants, lamps and furniture. They
            // never generate a facade or determine its required height.
            if(y<3||Sequence.foliage(b)||b.contains("_log[")||b.endsWith("_leaves")||
                b.equals("moss_block")||b.contains("_tulip")||b.equals("allium"))return;
            top[k]=Math.max(top[k],y);
        });
        int gap=s.clearance,reach=gap+1;
        for(int i=0;i<top.length;i++)if(occupied[i])
            for(int j=-gap;j<=gap;j++)
                java.util.Arrays.fill(filled,i+j*w-gap,i+j*w+gap+1,true);
        int[] queue=new int[top.length],dir={-1,1,-w,w};
        int[] full={-1,1,-w,w,-w-1,-w+1,w-1,w+1};
        var visited=new boolean[w*d];
        // Test the size of the actual structure before padding. A street
        // light near a tower cannot become a tower by joining its margin.
        for(int i=0;i<top.length;i++)if(top[i]>0&&!visited[i]){
            int height=0,n=1;queue[0]=i;visited[i]=true;
            for(int j=0;j<n;j++){
                int k=queue[j];height=Math.max(height,top[k]);
                for(int v:full)if(top[k+v]>0&&!visited[k+v]){
                    visited[k+v]=true;queue[n++]=k+v;
                }
            }
            if(height<4||n<12)for(int j=0;j<n;j++)top[queue[j]]=0;
        }
        int n=1;queue[0]=0;outside[0]=true;
        for(int j=0;j<n;j++){
            int k=queue[j];
            for(int v:dir){
                int a=k+v;
                if(a<0||a>=top.length||filled[a]||outside[a])continue;
                outside[a]=true;queue[n++]=a;
            }
        }
        // Each scaffold position takes its own roof height from the nearest
        // facade. Low wings, neighbouring buildings and trees are independent.
        int[] ring=new int[w*d];
        for(int k=0;k<top.length;k++)if(top[k]>0){
            int high=Math.min(top[k],344);
            for(int i=-reach;i<=reach;i++)for(int sign:new int[]{-1,1}){
                int u=k+i+sign*w*reach,v=k+i*w+sign*reach;
                if(outside[u])ring[u]=Math.max(ring[u],high);
                if(outside[v])ring[v]=Math.max(ring[v],high);
            }
        }
        long cost=0;
        for(int k=0;k<ring.length;k++)if(ring[k]>0)cost+=ring[k];
        if(cost>360000)return;
        // Split runs at height changes to keep every vertical post continuous.
        for(int i=w+1;i<ring.length-w-1;i++)if(ring[i]>0){
            int high=ring[i];
            boolean a=ring[i-1]==high||ring[i+1]==high,b=ring[i-w]==high||ring[i+w]==high;
            if(ring[i-1]!=high&&(a||!b)){
                int k=i;while(ring[k+1]==high)k++;
                decks(p,i%w+left,i/w+near,k-i,0,high);
            }
            if(b&&ring[i-w]!=high){
                int k=i;while(ring[k+w]==high)k+=w;
                decks(p,i%w+left,i/w+near,0,(k-i)/w,high);
            }
        }
    }
    private static void decks(Plan p,int x,int z,int dx,int dz,int high){
        for(int y=1;y<=high;y+=4)p.runs.add(new Plan.Run(x,y,z,dx,dz,Math.min(4,high-y+1)));
    }
}