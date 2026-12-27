package ru.gorod;

import java.util.List;
import static ru.gorod.Plant.*;

/** Articulated construction plant. The editor and the world consume the same oriented faces. */
final class Equipment {
    record V(float x,float y,float z){
        V plus(V p){return new V(x+p.x,y+p.y,z+p.z);}
        V sub(V p){return new V(x-p.x,y-p.y,z-p.z);}
        V mul(float s){return new V(x*s,y*s,z*s);}
        V cross(V p){return new V(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x);}
        float length(){return (float)Math.sqrt(x*x+y*y+z*z);}
        V unit(){return mul(1f/Math.max(.00001f,length()));}
    }
    interface Mesh {void face(V a,V b,V c,V d,int rgb);}
    private static final V UP=new V(0,1,0),NORTH=new V(0,0,1);
    private static final int GOLD=0xffbc28,OCHRE=0xeb8b12,IRON=0x505766,DARK=0x262d38,STEEL=0x9ca6ad,
        IVORY=0xf5f2e7,RED=0xeb422a,ORANGE=0xf9741d,GLASS=0x70bace,BLACK=0x171d24;
    final Mesh mesh;
    V pivot,axis,side;
    float size=1;
    Equipment(Mesh mesh){this.mesh=mesh;}
    void basis(float x,float y,float z,double angle,float scale){
        pivot=new V(x,y,z);axis=new V((float)Math.cos(angle),0,(float)Math.sin(angle));
        side=new V(-axis.z,0,axis.x);size=scale;
    }
    V at(float x,float y,float z){return pivot.plus(axis.mul(x*size)).plus(UP.mul(y*size)).plus(side.mul(z*size));}
    static int light(int c,float k){
        return Math.min(255,(int)((c>>16&255)*k))<<16 |Math.min(255,(int)((c>>8&255)*k))<<8 | Math.min(255,(int)((c&255)*k));
    }
    void quad(V a,V b,V c,V d,int color,V normal){
        float k=.79f+.19f*normal.y-.11f*normal.z-.06f*normal.x;
        mesh.face(a,b,c,d,light(color,k));
    }
    void solid(V c,V u,V v,V w,int color){
        var a=c.sub(u).sub(v).sub(w);var b=c.plus(u).sub(v).sub(w);
        var e=c.sub(u).plus(v).sub(w);var f=c.plus(u).plus(v).sub(w);
        var g=c.sub(u).sub(v).plus(w);var h=c.plus(u).sub(v).plus(w);
        var i=c.sub(u).plus(v).plus(w);var j=c.plus(u).plus(v).plus(w);
        var x=u.unit();var y=v.unit();var z=w.unit();
        quad(a,e,f,b,color,z.mul(-1));quad(g,h,j,i,color,z);
        quad(a,b,h,g,color,y.mul(-1));quad(e,i,j,f,color,y);
        quad(a,g,i,e,color,x.mul(-1));quad(b,f,j,h,color,x);
    }
    void box(float x,float y,float z,float w,float h,float d,int color){
        solid(at(x,y,z),axis.mul(.5f*w*size),UP.mul(.5f*h*size),side.mul(.5f*d*size),color);
    }
    void bar(float x,float y,float z,float a,float b,float c,float width,int color){
        V from=at(x,y,z),to=at(a,b,c),u=to.sub(from).mul(.5f);
        if(u.length()<.006f)return;
        V w=u.cross(Math.abs(u.y)>.98f*u.length()?NORTH:UP).unit(),v=w.cross(u).unit();
        solid(from.plus(u),u,v.mul(width*.5f*size),w.mul(width*.5f*size),color);
    }
    static void render(Plant plant,float frame,Mesh mesh){
        if(plant==null||plant.tracks().isEmpty()||frame<0||frame>=plant.end())return;
        var model=new Equipment(mesh);
        for(Track t:plant.tracks()){
            if(t.keys().isEmpty())continue;
            switch(t.type()){
                case TOWER->model.crane(plant,t,frame);
                case ROLLER,LOADER->model.truck(t,frame);
                case BARRIER,CONE->model.safety(plant,t,frame);
            }
        }
    }
    void safety(Plant p,Track t,float f){
        float k=Math.min(sat((f+1)/p.stage()),sat((p.end()-f)*2/Math.max(1,p.end()-p.done())));
        if(k<=0)return;
        int n=(int)Math.ceil(t.keys().size()*k);
        for(int i=0;i<n;i++){
            Key a=t.keys().get(i);
            if(t.type()==CONE){
                basis(a.x(),1.02f,a.z(),0,1);
                box(0,.045f,0,.62f,.09f,.62f,BLACK);box(0,.21f,0,.41f,.27f,.41f,ORANGE);
                box(0,.4f,0,.29f,.13f,.29f,IVORY);box(0,.57f,0,.18f,.24f,.18f,ORANGE);
            }else{
                basis(a.x(),1,a.z(),a.t()*Math.PI/2,1);
                for(int sign:new int[]{-1,1}){
                    box(2*sign,.1f,0,.62f,.2f,.74f,DARK);
                    box(2*sign,.69f,0,.13f,1.3f,.14f,IRON);
                }
                box(0,.55f,0,4.2f,.12f,.1f,ORANGE);
                box(0,1.04f,0,4.35f,.38f,.16f,IVORY);
                for(int j=-1;j<=1;j++)bar(j*1.35f-.13f,.92f,0,j*1.35f+.13f,1.18f,0,.25f,RED);
                if(i%3==0)box(2,1.38f,0,.24f,.26f,.23f,f%12<6?0xffe87b:ORANGE);
            }
        }
    }
    void crane(Plant p,Track t,float f){
        int index=t.index();
        float assembly=ease((f-1-index*.65f)/Math.max(3,p.foot()*.66f));
        float pack=ease((p.end()-f)/Math.max(3,p.end()-p.done()));
        if(assembly<=.01f||pack<=.01f)return;
        List<Key> points=t.keys();
        int i=0;while(i<points.size()&&f>points.get(i).t())i++;
        Key goal=points.get(Math.min(i,points.size()-1));
        Key prior=points.get(Math.max(0,i-1));
        float from=i==0?p.foot()*.66f:prior.t(),until=i>=points.size()?p.done():goal.t();
        float phase=sat((f-from)/Math.max(1,until-from));
        double toAngle=Math.atan2(goal.z()-t.z(),goal.x()-t.x());
        double fromAngle=Math.atan2(prior.z()-t.z(),prior.x()-t.x());
        double pick=toAngle+((index&1)==0?1:-1)*(.78+.18*Math.sin(i));
        double rot=angle(fromAngle,pick,ease((phase-.05f)*4.4f));
        rot=angle(rot,toAngle,ease((phase-.43f)*2.65f));
        float r0=(float)Math.hypot(prior.x()-t.x(),prior.z()-t.z());
        float r1=(float)Math.hypot(goal.x()-t.x(),goal.z()-t.z());
        float trolley=lerp(r0,3.8f,ease((phase-.05f)*4.4f));
        trolley=lerp(trolley,r1,ease((phase-.43f)*2.65f));
        float progress=sat((f-p.foot())/(float)Math.max(1,p.roof()-p.foot()));
        float current=13+index*3+(t.height()-11-index*3)*progress;
        float target=Math.max(11,lerp(prior.y(),goal.y(),ease(phase*1.8f))+9);
        float h=Math.min(t.height()+1,Math.max(current,target))*assembly*pack;
        int steel=index%2==1?0xffad29:GOLD;
        basis(t.x(),1,t.z(),0,1);
        box(0,.24f,0,3.6f,.48f,3.6f,STEEL);
        if(h<1)return;
        for(int a:new int[]{-1,1})for(int b:new int[]{-1,1})box(a*.78f,h*.5f,b*.78f,.21f,h,.21f,steel);
        for(int j=0;j<h;j+=3){
            float top=Math.min(j+3f,h);
            for(int a:new int[]{-1,1}){
                float k=a*.78f,r=(j%2==0?.77f:-.77f);
                bar(k,j,-r,k,top,r,.15f,OCHRE);bar(-r,j,k,r,top,k,.15f,steel);
                box(k,top,0,.17f,.17f,1.65f,steel);box(0,top,k,1.65f,.17f,.17f,steel);
            }
        }
        float extend=Math.min(assembly,pack);
        if(extend<.72f)return;
        float span=t.span()*ease((extend-.72f)/.28f);if(span<2)return;
        float back=Math.clamp(span*.29f,4.7f,11);
        basis(t.x(),h+1,t.z(),rot,1);
        box(0,.15f,0,2.55f,.52f,2.55f,IRON);
        box(0,.6f,0,2.3f,.4f,2.3f,steel);
        box(.66f,.55f,-1.34f,1.7f,1.5f,1.12f,IVORY);
        box(.91f,.65f,-1.36f,1.32f,.92f,1.17f,GLASS);
        box(.65f,1.4f,-1.34f,1.95f,.24f,1.28f,steel);
        for(int sign:new int[]{-1,1}){
            float zz=sign*.65f;
            box((span-back)*.5f,1.65f,zz,back+span,.22f,.2f,steel);
            bar(-1,1.74f,zz,0,6.6f,0,.22f,steel);bar(1,1.74f,zz,0,6.6f,0,.21f,steel);
            bar(0,6.55f,0,span*.78f,2.9f,0,.085f,IRON);
            bar(0,6.55f,0,-back+.4f,2.8f,zz,.085f,IRON);
        }
        box((span-back)*.5f,2.88f,0,back+span,.19f,.2f,steel);
        for(float u=-back;u<span;u+=2.2f){
            int c=u>span-4?RED:steel;
            float next=Math.min(span,u+2.2f);
            for(float z:new float[]{-.65f,.65f}){
                bar(u,1.65f,z,(u+next)*.5f,2.88f,0,.14f,c);
                bar((u+next)*.5f,2.88f,0,next,1.65f,z,.14f,c);
            }
            bar(u,1.65f,-.65f,u,1.65f,.65f,.12f,OCHRE);
        }
        box(-back+1,1.19f,0,2.36f,2.27f,1.94f,STEEL);
        for(int j=0;j<3;j++)box(-back+j*.85f,1.1f,0,.1f,2.2f,2,IRON);
        box(-back*.46f,2.24f,0,2.3f,1,1.28f,RED);
        box(span,2.24f,0,.43f,1.4f,1.5f,RED);box(0,6.7f,0,.35f,.48f,.35f,f%16<8?0xff4b29:IVORY);
        if(extend<.98f)return;
        trolley=Math.min(trolley,span-1);
        box(trolley,1.36f,0,1.02f,.4f,1.5f,BLACK);
        float cargoFloor=lerp(prior.y(),goal.y(),ease(phase*2));
        float drop=3.0f+Math.max(0,h-cargoFloor-3)*Math.max(1-ease(phase*6),ease((phase-.77f)*4.35f));
        if(i>=points.size())drop=lerp(drop,2.8f,ease(phase*4));
        float sway=phase>.42f&&phase<.86f?.32f*(float)Math.sin((phase-.42f)*14.28):0;
        for(float sign:new float[]{-1,1})bar(trolley+sign*.29f,1.3f,0,trolley,-drop+1.35f,sway,.075f,DARK);
        box(trolley,1.14f-drop,sway,.56f,.6f,.54f,RED);
        box(trolley,.74f-drop,sway,.19f,.38f,.18f,BLACK);
        if(i<points.size()&&phase>.29f&&phase<.995f){
            for(float sign:new float[]{-1,1})bar(trolley,.65f-drop,sway,trolley+sign*.88f,-drop-.24f,sway,.07f,DARK);
            box(trolley,-.75f-drop,sway,2.24f,.22f,1.46f,0x95633e);
            box(trolley,-.3f-drop,sway,2.08f,.75f,1.28f,goal.color());
            for(float sign:new float[]{-1,1})box(trolley+sign*.68f,-.3f-drop,sway,.11f,.8f,1.31f,IRON);
        }
    }
    static double angle(double a,double b,float t){return a+Math.atan2(Math.sin(b-a),Math.cos(b-a))*t;}
    void truck(Track t,float f){
        if(f<t.x()||f>t.z()+1)return;
        float dist=t.keys().getLast().t()*sat((f-t.x())/Math.max(1,t.z()-t.x()));
        var center=Plant.at(t.keys(),dist);var a=Plant.at(t.keys(),dist-.8f);var b=Plant.at(t.keys(),dist+.8f);
        float scale=t.span();basis(center.x(),1.03f,center.z(),Math.atan2(b.z()-a.z(),b.x()-a.x()),scale);
        boolean roller=t.type()==ROLLER;
        box(0,.87f,0,4.18f,.69f,2.45f,roller?GOLD:ORANGE);
        box(-1.18f,1.5f,0,1.74f,.79f,2.08f,GOLD);
        box(-2.08f,1.45f,0,.15f,.57f,1.77f,BLACK);
        for(int i=0;i<5;i++)box(-2.19f,1.42f,-.6f+i*.3f,.12f,.47f,.085f,STEEL);
        box(.26f,1.79f,0,1.65f,1.42f,1.96f,GLASS);
        for(float j:new float[]{-1,1})for(float k:new float[]{-1,1})
            box(.26f+.78f*j,1.92f,k*.94f,.13f,1.7f,.13f,IRON);
        box(.24f,2.8f,0,2,.22f,2.25f,GOLD);
        box(.05f,3.04f,0,.29f,.33f,.32f,f%12<6?0xffeb74:ORANGE);
        box(-1.46f,2.24f,.75f,.2f,1.48f,.22f,BLACK);
        for(int sign:new int[]{-1,1}){
            float z=1.19f*sign;
            box(-1.23f,.58f,z,1.35f,1.14f,.52f,BLACK);box(-1.23f,.58f,z*1.23f,.74f,.74f,.12f,IRON);
            box(-1.23f,.58f,z*1.32f,.42f,.42f,.12f,GOLD);
            box(1.7f,1.19f,sign*.91f,.37f,.32f,.38f,IVORY);
        }
        if(roller){
            for(int i=0;i<8;i++){
                double spin=i*Math.PI/4+dist*1.52;
                float r=.56f;
                bar(1.47f+r*(float)Math.cos(spin),.66f+r*(float)Math.sin(spin),-1.42f,
                     1.47f+r*(float)Math.cos(spin),.66f+r*(float)Math.sin(spin),1.42f,.4f,i%2==0?STEEL:0x848f96);
            }
            box(1.47f,.66f,0,1.04f,1.05f,2.9f,IRON);
            for(int sign:new int[]{-1,1})bar(.44f,.98f,sign*1.49f,1.54f,.64f,sign*1.49f,.31f,GOLD);
        }else{
            float bob=.52f+.28f*(float)Math.cos(dist/3);
            box(1.32f,.5f,0,1.04f,1.0f,2.6f,BLACK);
            for(int n:new int[]{-1,1})bar(.67f,1.56f,n*1.13f,2.66f,bob,n*1.13f,.27f,GOLD);
            box(2.83f,bob+.12f,0,.36f,.84f,2.92f,IRON);box(3.21f,bob-.2f,0,.92f,.22f,2.92f,STEEL);
        }
    }
}