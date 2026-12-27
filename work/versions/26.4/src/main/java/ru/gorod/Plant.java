package ru.gorod;

import java.util.ArrayList;
import java.util.List;

/** A compact, immutable description of the construction equipment. All distances in blocks. */
record Plant(int stage,int foot,int roof,int work,int done,int end,List<Track> tracks) {
    static final int TOWER=0,ROLLER=1,LOADER=2,BARRIER=3,CONE=4;
    record Key(int t,float x,float y,float z,int color){}
    record Track(int type,float x,float z,float span,float height,int index,List<Key> keys){}
    static final Plant EMPTY=new Plant(0,0,0,0,0,0,List.of());
    static float lerp(float a,float b,float t){return a+(b-a)*t;}
    static float sat(float a){return Math.clamp(a,0f,1f);}
    static float ease(float t){t=sat(t);return t*t*(3-2*t);}
    static void point(List<Key> line,double x,double z){
        int dist=0;
        if(!line.isEmpty()){
            var old=line.getLast();double delta=Math.hypot(x-old.x,z-old.z);
            if(delta<.15)return;
            dist=old.t+Math.max(1,(int)Math.round(delta));
        }
        line.add(new Key(dist,(float)x,0,(float)z,0));
    }
    static List<Key> path(Settings s,Plan p){
        var line=new ArrayList<Key>();
        if(s.path()&&!p.spine.isEmpty()){
            for(var pt:p.spine)point(line,pt[0]+.5,pt[1]+.5);
        }else if(s.mode==1&&(s.bend==1||s.bend==2)){
            int side=s.bend==1?1:-1,h=Streets.width(s)/2,len=Streets.length(s)-h-1;
            int r=Math.clamp(s.radius,h+2,len-4);
            point(line,.5,.5);
            for(int i=0;i<=24;i++){
                double a=i*Math.PI/48;
                point(line,.5+side*r*(1-Math.cos(a)),.5+len-r+r*Math.sin(a));
            }
            point(line,.5+side*len,.5+len);
        }else{
            point(line,.5,p.minZ()+.5);point(line,.5,p.maxZ()+.5);
        }
        return line;
    }
    static float[] progress(List<Key> line,int left,int near,int w,int d,int bend,int width){
        float[] t=new float[w*d];
        if(line.size()<=2&&line.getFirst().x==line.getLast().x){
            for(int z=0;z<d;z++)java.util.Arrays.fill(t,z*w,z*w+w,(z+.5f)/d);
            return t;
        }
        float[] dist=new float[w*d];java.util.Arrays.fill(dist,Float.POSITIVE_INFINITY);
        int radius=Math.max(22,width+10);
        for(int i=1;i<line.size();i++){
            var a=line.get(i-1);var b=line.get(i);
            float dx=b.x-a.x,dz=b.z-a.z,den=dx*dx+dz*dz;
            int u=Math.max(0,(int)Math.min(a.x,b.x)-left-radius),U=Math.min(w-1,(int)Math.max(a.x,b.x)-left+radius);
            int v=Math.max(0,(int)Math.min(a.z,b.z)-near-radius),V=Math.min(d-1,(int)Math.max(a.z,b.z)-near+radius);
            for(int z=v;z<=V;z++)for(int x=u;x<=U;x++){
                float X=x+left+.5f-a.x,Z=z+near+.5f-a.z;
                float f=sat((X*dx+Z*dz)/den),rx=X-f*dx,rz=Z-f*dz;
                int k=z*w+x;
                if(rx*rx+rz*rz<dist[k]){
                    dist[k]=rx*rx+rz*rz;t[k]=lerp(a.t,b.t,f)/Math.max(1,line.getLast().t);
                }
            }
        }
        return t;
    }
    static Plant design(Settings s,Plan p,Sequence q,List<Key> path){
        List<Track> all=new ArrayList<>();
        int a=q.left,b=q.near,c=a+q.w,e=b+q.d;
        float cx=(a+c)*.5f,cz=(b+e)*.5f;
        int pad=s.clearance+5;
        if(s.machines&&q.tower){
            int count=q.arena&&q.w>=43?4:q.mode==2?4:q.w>=50||q.d>=72?2:1;
            for(int i=0;i<count;i++){
                boolean right=i%2==1,far=(i>=2||i==1&&count==2);
                float x=(right?c+pad:a-pad)+.5f;
                float z=count==1?cz+q.d*.08f:cz+(far?1:-1)*q.d*.28f;
                int stride=Math.max(13,Math.round(q.pace*2.35f));
                int start=q.foot+stride/2+(i*3)%stride;
                int span=Math.max(1,(q.work-start)/stride+1);
                Key[] best=new Key[span];double[] score=new double[span];java.util.Arrays.fill(score,Double.MAX_VALUE);
                final int id=i;
                p.forEach((xx,y,zz,block)->{
                    if(y<1||block.equals("cave_air")||Sequence.foliage(block))return;
                    if(count>=2&&(xx+.5f>=cx)!=right||count==4&&(zz+.5f>=cz)!=far)return;
                    int tick=q.cue(xx,y,zz,block);
                    if(tick>q.work||tick<q.foot+3)return;
                    int index=Math.clamp(Math.round((tick-start)/(float)stride),0,span-1);
                    double aimX=cx+(right?1:-1)*q.w*(count==1?.02:.24)+.17*q.w*Math.sin(index*2.9+id);
                    double aimZ=cz+(count==4?(far?.22:-.22):0)*q.d+.22*q.d*Math.cos(index*2.23+id);
                    double k=Math.abs(tick-start-index*stride)*3+Math.hypot(xx-aimX,zz-aimZ)*.33-y*.08;
                    if(k<score[index]){
                        score[index]=k;
                        int color=block.contains("glass")?0x71bacc:block.contains("wood")||block.contains("planks")?0xb48454:
                            block.contains("brick")?0xc56642:block.contains("blue")?0x477ac0:0xc2c5c6;
                        best[index]=new Key(tick,xx+.5f,y+1,zz+.5f,color);
                    }
                });
                float reach=12;
                var lifts=new ArrayList<Key>();
                for(var goal:best)if(goal!=null&&(lifts.isEmpty()||lifts.getLast().t+10<=goal.t)){
                    lifts.add(goal);reach=Math.max(reach,(float)Math.hypot(goal.x-x,goal.z-z)+2);
                }
                if(lifts.isEmpty())lifts.add(new Key(q.roof,cx,q.top+1,cz,0xb7bdbe));
                reach=Math.max(reach,(float)Math.hypot(lifts.getFirst().x-x,lifts.getFirst().z-z)+2);
                all.add(new Track(TOWER,x,z,reach,q.top+11+i*3,i,List.copyOf(lifts)));
            }
        }else if(s.machines&&q.road){
            boolean joint=s.mode==1&&(s.bend==3||s.bend==5);
            int finish=joint?q.stage+(int)((q.foot-q.stage)*.58):q.foot;
            float size=s.ribbon()?Math.min(1,s.width/4f):1;
            all.add(vehicle(ROLLER,path,q.stage,finish,size,0));
            if(joint){
                var cross=new ArrayList<Key>();point(cross,a+.5,q.crossAxis()+.5);point(cross,c-.5,q.crossAxis()+.5);
                all.add(vehicle(ROLLER,cross,q.stage+(int)((q.foot-q.stage)*.42),q.foot,1,1));
            }
        }else if(s.machines){
            var route=new ArrayList<Key>();
            point(route,a+2,b+2);point(route,c-2,b+2);point(route,c-2,cz);point(route,a+2,cz);
            point(route,a+2,e-2);point(route,c-2,e-2);
            all.add(vehicle(LOADER,route,q.stage,q.foot,1,0));
        }
        if(s.safety){
            var positions=new ArrayList<Key>();
            if(q.road){
                float half=s.ribbon()?s.width*.5f:Streets.width(s)*.5f-s.walk;
                for(int n=2;n<path.getLast().t;n+=9){
                    Key pos=at(path,n),next=at(path,n+.6f);double theta=Math.atan2(next.z-pos.z,next.x-pos.x);
                    for(int side:new int[]{1,-1})positions.add(new Key(n,pos.x+side*half*(float)Math.sin(theta),0,pos.z-side*half*(float)Math.cos(theta),0));
                }
                all.add(new Track(CONE,0,0,0,0,0,positions));
            }else{
                float margin=q.rig?s.clearance+3.5f:1.55f;
                for(int n=0;n<2;n++){
                    float l=(n==0?a:b)-margin,r=(n==0?c:e)+margin,mid=(l+r)/2;
                    for(float v=l+2;v<r-1;v+=5)for(int side:new int[]{0,1}){
                        if(Math.abs(v-mid)<3.9&&side==0)continue;
                        float xx=n==0?v:side==0?a-margin:c+margin,zz=n==1?v:side==0?b-margin:e+margin;
                        positions.add(new Key(n,xx,0,zz,0));
                    }
                }
                all.add(new Track(BARRIER,0,0,0,0,0,positions));
            }
        }
        return new Plant(q.stage,q.foot,q.roof,q.work,q.done,q.end,List.copyOf(all));
    }
    static Track vehicle(int kind,List<Key> route,int from,int to,float scale,int index){
        return new Track(kind,from,to,scale,0,index,route);
    }
    static Key at(List<Key> path,float time){
        if(time<=0)return path.getFirst();
        for(int i=1;i<path.size();i++){
            var b=path.get(i);if(time>b.t)continue;
            var a=path.get(i-1);float f=sat((time-a.t)/Math.max(1,b.t-a.t));
            return new Key((int)time,lerp(a.x,b.x,f),0,lerp(a.z,b.z,f),0);
        }
        return path.getLast();
    }
}