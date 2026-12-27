package ru.gorod;

import java.util.ArrayList;
import java.util.Arrays;

/** Operations are in local coordinates so a blueprint can be rotated in the world.
 * Rectangles use inclusive base coordinates and positive lengths. */
final class Parts {
    static final int N=13,MAX=N*64;
    static final int MOVE=0,COPY=1,REMOVE=2,TILE=3,ADD=4;
    record Voxel(int x,int y,int z,String block,int role){}
    static int[] add(int[] history,int... op){
        if(op.length!=N||history.length>=MAX)throw new IllegalArgumentException("Лимит — 64 правки");
        int[] a=Arrays.copyOf(history,history.length+N);
        System.arraycopy(op,0,a,history.length,N);
        return a;
    }
    static Settings child(int mode,int item,int width,int depth,int floors,int seed){
        return child(mode,item,width,depth,floors,seed,0);
    }
    static Settings child(int mode,int item,int width,int depth,int floors,int seed,int preset){
        if(mode<0||mode>4||mode==2||item<0||item>=Catalog.items(mode).length)
            throw new IllegalArgumentException("Неизвестный тип постройки");
        Settings q=Catalog.fresh(mode,seed);
        if(preset==0)Catalog.pick(q,item); // 1.6 blueprints have no variant field
        else Designs.select(q,item,Math.clamp(preset-1,0,3));
        q.width=width;q.depth=depth;q.floors=floors;
        if(mode==1){q.length=depth;q.lanes=width;}
        q.speed=3;q.clamp();return q;
    }
    static boolean hasBuildings(Settings s){
        for(int i=0;i+N<=s.edits.length;i+=N)if(s.edits[i+11]==ADD&&(s.edits[i+4]==0||s.edits[i+4]==3))return true;
        return false;
    }
    static void apply(Plan p,Settings s){
        int[] a=s.edits;
        if(a.length==0)return;
        String tile=Buildings.palette(s)[12];
        int budget=1_000_000;
        for(int i=0;i<a.length;i+=N){
            int x=a[i],z=a[i+1],w=a[i+2],d=a[i+3],y=a[i+4],h=a[i+5];
            int tx=a[i+6],tz=a[i+7],W=a[i+8],D=a[i+9],H=a[i+10],op=a[i+11],r=a[i+12];
            if(op==ADD){
                if(r<0||r>3||x< -511||x>510||z< -511||z>510)throw new IllegalArgumentException("Вне границ участка");
                Settings q=y>=5?null:child(y,h,w,d,tx,s.seed+tz,W);
                Plan sub=q==null?Props.create(y,h,w,d):Projects.generate(q);
                budget-=sub.size()*3;if(budget<0)throw new IllegalArgumentException("Слишком много объектов");
                int ux=Plan.rx(sub.minX(),sub.minZ(),r),uz=Plan.rz(sub.minX(),sub.minZ(),r);
                int vx=Plan.rx(sub.maxX(),sub.maxZ(),r),vz=Plan.rz(sub.maxX(),sub.maxZ(),r);
                int dx=x-Math.min(ux,vx),dz=z-Math.min(uz,vz);
                int right=x+Math.abs(vx-ux),bottom=z+Math.abs(vz-uz);
                if(right>510||bottom>510)throw new IllegalArgumentException("Вне границ участка");
                if(q==null){
                    sub.forEach((xx,yy,zz,b)->{
                        int X=dx+Plan.rx(xx,zz,r),Z=dz+Plan.rz(xx,zz,r);
                        String old=p.get(X,yy,Z);
                        if(yy>0&&!old.equals("air")&&!old.contains("leaves")&&!old.equals("short_grass")&&!old.equals("cave_air"))
                            throw new IllegalArgumentException("Здесь занят объём объекта");
                    });
                    p.paste(sub,dx,0,dz,r);p.note(Props.label(y,h));continue;
                }
                if(y!=1&&!q.ribbon())RoadCut.inPlan(p,x,z,right,bottom);
                var erase=new ArrayList<int[]>();
                p.forEach((xx,yy,zz,block)->{
                    if(yy>0&&xx>=x&&xx<=right&&zz>=z&&zz<=bottom)erase.add(new int[]{xx,yy,zz});
                });
                for(int[] at:erase)p.set(at[0],at[1],at[2],"air");
                StreetLights.prune(p);
                p.paste(sub,dx,0,dz,r);p.note(Catalog.label(q));
                continue;
            }
            if(x< -511||z< -511||y<0||y>350||tx< -511||tz< -511||w<1||d<1||h<1||W<1||D<1||H<1||
               w>720||d>720||h>350||W>720||D>720||H>350||x+w>512||z+d>512||y+h>351||y+H>351||
               tx+((r&1)==0?W:D)>512||tz+((r&1)==0?D:W)>512||op<0||op>TILE||r<0||r>3)
                throw new IllegalArgumentException("Правка выходит за границы плана");
            if(op==TILE){
                budget-=w*d;if(budget<0)throw new IllegalArgumentException("Слишком много правок");
                p.fill(x,0,z,x+w-1,0,z+d-1,tile);continue;
            }
            if(y==0)for(var g:java.util.List.copyOf(p.gates)){
                if(g.x()<x||g.x()>=x+w||g.z()<z||g.z()>=z+d)continue;
                if(op!=COPY)p.gates.remove(g);
                if(op!=REMOVE){
                    int u=((g.x()-x)*2+1)*W/(w*2),v=((g.z()-z)*2+1)*D/(d*2);
                    int bx=tx+Plan.rx(u,v,r)+(r==1?D-1:r==2?W-1:0);
                    int bz=tz+Plan.rz(u,v,r)+(r==2?D-1:r==3?W-1:0);
                    int hw=(g.dir()&1)==0?g.half()*W/w:g.half()*D/d;
                    p.gates.add(new Plan.Gate(bx,bz,(g.dir()+r)&3,Math.clamp(hw,1,5),g.asphalt(),g.paint(),g.main()));
                }
            }
            var voxels=new ArrayList<Voxel>();
            p.forEach((u,v,t,b)->{
                if(u>=x&&u<x+w&&v>=y&&v<y+h&&t>=z&&t<z+d)
                    voxels.add(new Voxel(u-x,v-y,t-z,b,p.role(u,v,t)));
            });
            if(op!=COPY)for(Voxel b:voxels){
                int j=b.y+y;
                p.set(x+b.x,j,z+b.z,j==0&&(s.mode==4&&!s.ribbon()||s.mode==0||s.mode==2||s.mode==3)?tile:"air");
            }
            if(op==REMOVE)continue;
            if(y+h>4&&(s.mode==2||s.mode==1))RoadCut.inPlan(p,tx,tz,tx+((r&1)==0?W:D)-1,tz+((r&1)==0?D:W)-1);
            for(Voxel b:voxels){
                int l=b.x*W/w,t=b.z*D/d,f=b.y*H/h;
                int u1=(b.x+1)*W/w,t1=(b.z+1)*D/d,f1=(b.y+1)*H/h;
                budget-=(u1-l)*(t1-t)*(f1-f);
                if(budget<0)throw new IllegalArgumentException("Слишком много блоков в правках");
                String block=r==0?b.block:Plan.turn(b.block,r);
                for(int u=l;u<u1;u++)for(int v=t;v<t1;v++)for(int j=f;j<f1;j++){
                    int X=tx+Plan.rx(u,v,r)+(r==1?D-1:r==2?W-1:0);
                    int Z=tz+Plan.rz(u,v,r)+(r==2?D-1:r==3?W-1:0);
                    p.set(X,y+j,Z,block);
                    p.role(X,y+j,Z,b.role);
                }
            }
        }
        if(s.paveGap>0&&(s.mode==0||s.mode==3||s.mode==4&&!s.ribbon()))bridge(p,tile,s.paveGap);
        p.note("Правки плана",a.length/N);
    }
    // Only bridge bounded, level seams. Do not pave the outside of an L-shaped site.
    private static void bridge(Plan p,String tile,int gap){
        int l=p.minX(),r=p.maxX(),b=p.minZ(),t=p.maxZ();
        for(int axis=0;axis<2;axis++){
            int left=axis==0?l:b,right=axis==0?r:t;
            for(int j=axis==0?b:l;j<=(axis==0?t:r);j++){
                int edge=left-gap-2;
                for(int i=left;i<=right;i++){
                    if(p.get(axis==0?i:j,0,axis==0?j:i).equals("air"))continue;
                    if(i-edge>1&&i-edge<=gap+1)for(int k=edge+1;k<i;k++)
                        p.set(axis==0?k:j,0,axis==0?j:k,tile);
                    edge=i;
                }
            }
        }
    }
}