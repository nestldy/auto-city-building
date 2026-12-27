package ru.gorod;

import java.util.*;

final class StreetEnds {
    record End(int x,int z,int r){
        int x(int u,int v){return x+Plan.rx(u,v,r);}
        int z(int u,int v){return z+Plan.rz(u,v,r);}
    }
    static List<End> ends(Settings s){
        if(s.edits.length>0||s.closed()||s.special()&&!s.motorBridge())return List.of();
        if(s.mode==2){
            int width=Streets.width(s),margin=width/2-s.walk+7;
            int pitchX=s.width+2*s.setbackX()+width;
            int pitchZ=s.depth+2*s.setbackZ()+width;
            var out=new ArrayList<End>();
            for(int i=-1;i<=1;i++){
                out.add(new End(i*pitchX,0,2));out.add(new End(i*pitchX,2*(margin+pitchZ),0));
                out.add(new End(-pitchX-margin,margin+(i+1)*pitchZ,1));
                out.add(new End(pitchX+margin,margin+(i+1)*pitchZ,3));
            }
            return out;
        }
        if(s.mode!=1)return List.of();
        if(s.bend==1||s.bend==2){
            int n=Streets.length(s)-Streets.width(s)/2-1;
            return List.of(new End(0,0,2),new End(s.bend==1?n:-n,n,s.bend==1?3:1));
        }
        if(s.bend==3||s.bend==5){
            int len=Streets.length(s),mid=len/2;
            var result=new ArrayList<>(List.of(new End(0,0,2),new End(-mid,mid,1),new End(len-1-mid,mid,3)));
            if(s.bend==3)result.add(new End(0,len-1,0));
            return result;
        }
        if(s.bend==0)return List.of(new End(0,0,2),new End(0,s.length-1,0));
        if(s.bend!=4||s.route.length<2)return List.of();
        int[] a=s.route;int i=a.length-2;
        return List.of(new End(0,0,direction(-a[0],-a[1])),
            new End(a[i],a[i+1],direction(a[i]-(i>0?a[i-2]:0),a[i+1]-(i>0?a[i-1]:0))));
    }
    static int direction(int x,int z){return Math.abs(x)>Math.abs(z)?x<0?1:3:z<0?2:0;}

    static boolean junction(Settings s){return s.mode==2||s.bend==3||s.bend==5;}
    static int depth(Settings s,End e){
        int road=Streets.width(s)/2-s.walk;
        if(s.mode==2)return 7;
        if(junction(s)){
            int mid=Streets.length(s)/2;
            return Math.max(2,((e.r==2||e.r==1)?mid:Streets.length(s)-mid-1)-road);
        }
        int limit=(s.length-1)/2;
        if(s.bend==1||s.bend==2){
            int span=Streets.length(s)-Streets.width(s)/2-1;
            limit=span-Math.clamp(s.radius,Streets.width(s)/2+2,span-4);
        }
        if(s.bend==4&&s.route.length>=2){
            int[] a=s.route;int i=a.length-2;
            int x=e.x==0&&e.z==0?a[0]:a[i]-(i>0?a[i-2]:0);
            int z=e.x==0&&e.z==0?a[1]:a[i+1]-(i>0?a[i-1]:0);
            limit=(int)(Math.hypot(x,z)*(x==0||z==0?.32:.18));
        }
        return Math.max(1,Math.min(road+1,limit));
    }
    static int atEnd(Settings s,End e,Plan p){
        if(e.x==0&&e.z==0)return 0;
        if(s.bend==4&&p.spine.size()>1){
            double t=0;
            for(int i=1;i<p.spine.size();i++){
                var a=p.spine.get(i-1);var b=p.spine.get(i);
                t+=Math.hypot(b[0]-a[0],b[1]-a[1]);
            }
            return (int)Math.round(t);
        }
        if(s.bend==1||s.bend==2){
            int span=Streets.length(s)-Streets.width(s)/2-1;
            int r=Math.clamp(s.radius,Streets.width(s)/2+2,span-4);
            return 2*(span-r)+(int)Math.round(r*Math.PI/2);
        }
        return (e.r&1)==0?e.z:e.x;
    }
    static int roundedWidth(int r,int n,int j){
        return (int)Math.round(r*Math.sqrt(Math.max(0,1-Math.pow((double)(n-j)/n,2))));
    }
    static void cap(Plan p,Settings s){
        if(s.special())return;
        int h=Streets.width(s)/2,r=h-s.walk;
        String[] material=Buildings.palette(s);
        for(var e:ends(s)){
            int n=depth(s,e);
            for(int j=0;j<=n;j++){
                int edge=roundedWidth(r,n,j);
                for(int u=-h;u<=h;u++){
                    int x=e.x(u,-j),z=e.z(u,-j),a=Math.abs(u);
                    if(p.get(x,0,z).equals("air"))continue;
                    if(junction(s)){
                        if(j==n&&a<=r)p.set(x,0,z,s.marking==2?material[13]:material[15]);
                        else if(j<n){
                            // A closed arm has a continuous, level pavement right up to the kerb.
                            p.set(x,0,z,j==n-1?material[14]:material[12]);
                        }
                        if(j<n&&a<=r+1)for(int y=1;y<=10;y++)p.set(x,y,z,"air");
                    }else if(a<=r){
                        String tile=a>edge?a==edge+1?material[14]:material[12]:
                            s.marking!=2&&(a==edge||j==0) ?material[15]:material[13];
                        p.set(x,0,z,tile);
                        if(p.get(x,1,z).contains("_leaves"))p.set(x,1,z,"air");
                    }
                }
            }
        }
        StreetLights.prune(p);
    }
    // Two very close junctions share one crossing. Do not start a divider or
    // change the lane width in the middle of its stripes.
    static boolean shortLink(Plan p,Settings s,End near,Settings old,End far,int gap,int shift){
        if(!junction(s)||!junction(old)||shift!=0)return false;
        int a=-depth(s,near),b=gap+depth(old,far);
        if(b-a<8||b-a>17)return false;
        int mid=Math.floorDiv(a+b,2);
        int ra=Streets.width(s)/2-s.walk,rb=Streets.width(old)/2-old.walk;
        if(Math.abs(ra-rb)>1)return false;
        String[] now=Buildings.palette(s),then=Buildings.palette(old);
        boolean zebra=s.crosswalk||old.crosswalk;
        for(int j=a+1;j<b;j++){
            int t=j-mid;
            boolean first=ra>rb?t<=-3:t<=2;
            var materials=first?now:then;
            int r=first?ra:rb,walk=first?s.walk:old.walk;
            for(int u=-r-walk;u<=r+walk;u++){
                int x=near.x(u,j),z=near.z(u,j),d=Math.abs(u);
                if(d>r){
                    if(j-a>=3&&b-j>=3)p.set(x,0,z,d==r+1?materials[14]:materials[12]);
                    continue;
                }
                boolean edge=d==r&&j-a>1&&b-j>1&&(first?s:old).marking!=2;
                boolean crossing=zebra&&Math.abs(t)<=1&&d<r&&d%2==1;
                boolean stop=zebra&&Math.abs(t)==2&&u*t>0&&d<r;
                p.set(x,0,z,materials[edge||crossing||stop?15:13]);
                if(u==0&&p.get(x,1,z).contains("_leaves"))p.set(x,1,z,"air");
            }
        }
        p.note("Общий переход");return true;
    }
    static void open(Plan p,Settings s,End e){
        if(s.motorBridge())return;
        int h=Streets.width(s)/2,rad=h-s.walk,n=depth(s,e);
        var road=new Streets(p,s);String[] m=Buildings.palette(s);
        int start=atEnd(s,e,p),sign=e.x==0&&e.z==0?1:-1;
        for(int j=0;j<=n;j++)for(int u=-h;u<=h;u++){
            int x=e.x(u,-j),z=e.z(u,-j);
            // The corner belongs to both approaches. Never pave over the opposite lane edge.
            if(Math.abs(u)>rad&&(!junction(s)||n-j<=Math.abs(u)-rad))continue;
            int delta=n-j;
            String b=road.material(u,start+sign*j,junction(s)&&delta>=2&&delta<=4);
            if(junction(s)&&Math.abs(u)<=rad){
                if(delta<=1)b=m[13];
                if(delta==5&&s.crosswalk&&u>0)b=m[15];
            }
            p.set(x,0,z,b);
            if(s.divider==3&&u==0&&b.equals("moss_block"))p.set(x,1,z,"azalea_leaves[persistent=true]");
        }
        if(junction(s)&&s.detail>0&&s.walk>0&&s.fixtures&&n>=5)
            road.signal(e.x(0,-n-rad),e.z(0,-n-rad),e.r);
    }
}
