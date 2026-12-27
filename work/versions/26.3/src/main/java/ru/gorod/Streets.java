package ru.gorod;

import java.util.Arrays;
import java.util.Random;

/** Road plans start on the centre line facing +Z. All walking surfaces share y=0. */
public final class Streets {
    private final String PAVING,KERB,ASPHALT,STRIPE;
    private static final String GOLD = "yellow_concrete";
    private static final String HEDGE = "azalea_leaves[persistent=true]";
    private final Plan plan;
    private final Settings s;
    private final Random random;
    private final int road, half, offset;

    public static void generate(Plan p, Settings settings) {
        Streets streets = new Streets(p, settings);
        if(settings.special()){
            if(settings.bridge())Bridges.make(p,settings);
            else{
                streets.network=new Transport(p,settings);
                if(settings.path())streets.route();
                else{
                    p.spine.add(new double[]{0,0});p.spine.add(new double[]{0,settings.length-1});
                    for(int z=0;z<settings.length;z++)for(int x=-streets.half;x<=streets.half;x++)streets.network.cell(x,z,x,z);
                }
                streets.network.finish();
            }
        }else if (settings.mode == 2) streets.grid(true);
        else switch (settings.bend) {
            case 1 -> streets.bend(1);
            case 2 -> streets.bend(-1);
            case 3, 5 -> streets.grid(false);
            case 4 -> streets.route();
            default -> streets.straight();
        }
    }

    public static int width(Settings s) {
        if(s.special())return Transport.width(s);
        return 4*s.lanes + 1 + 2*s.walk + (s.divider>0&&s.lanes%2==0?2:0);
    }

    /** A tight corner still needs room for its inner pavement and the approaches. */
    public static int length(Settings s) {
        return switch (s.bend) {
            case 1, 2 -> Math.max(s.length, width(s) + 6);
            case 3, 5 -> Math.max(s.length, Math.max(width(s)-2*s.walk+14,width(s)+6));
            default -> s.length;
        };
    }

    private Transport network;
    private Spaces path;
    private Plan specimen;
    static void walkway(Plan p,Settings s,Spaces a){
        Streets street=new Streets(p,s);street.path=a;street.route();
    }
    Streets(Plan plan, Settings s) {
        this.plan = plan;
        this.s = s;
        this.random = new Random(s.seed);
        String[] material=Buildings.palette(s);
        plan.palette(material);
        PAVING=material[12];ASPHALT=material[13];KERB=material[14];STRIPE=material[15];
        road = (width(s)-1)/2-s.walk;
        half = s.ribbon()?s.width/2:road+s.walk;
        offset = road + Math.min(s.walk, s.mode==1&&s.variant==5?4:s.grass==1?1:2);
    }

    /** Signed distance from the road centre, distance travelled, and zebra position. */
    String material(int across, int along, boolean zebra) {
        along=s.stripePhase+s.phaseDirection*along;
        int d = Math.abs(across);
        if (d>road){
            int edge=d-road;
            if(s.mode==1&&s.variant==5&&s.walk>=4&&edge<=2)return edge==2&&Math.floorMod(along,5)==1?"white_concrete":"red_terracotta";
            if(s.mode==1&&s.variant==4&&zebra&&edge<=2)return "polished_granite";
            if(edge<=s.grass)return "moss_block";
            if(s.sidewalk==3&&edge==s.grass+1)return KERB;
            if(s.sidewalk==2&&(edge==s.grass+1||edge==s.walk))return KERB;
            if(s.sidewalk==4&&Math.floorMod(along,4)==0)return KERB;
            return PAVING;
        }
        if(zebra&&s.crosswalk)return d<road && d%2==1 ? STRIPE:ASPHALT;
        boolean median=s.divider>0&&s.lanes%2==0;
        if(median&&d==0)return s.divider==1?KERB:"moss_block";
        if(s.marking==2)return ASPHALT;
        int line=median?1:2*(s.lanes%2);
        if(d==line&&s.marking==1)return GOLD;
        if(d==road || d==line&&(s.marking==3||median))return STRIPE;
        if((road-d)%4!=0)return ASPHALT;
        return Math.floorMod(along,6)<3?STRIPE:ASPHALT;
    }

    private void pave(int x,int z,int d,int along,boolean crossing) {
        String tile=material(d,along,crossing);
        plan.set(x,0,z,tile);
        if(s.divider==3&&d==0&&tile.equals("moss_block"))plan.set(x,1,z,HEDGE);
    }

    private void straight() {
        for (int z = 0; z < s.length; z++) {
            int end = s.length > 35 ? Math.min(z, s.length - 1 - z) : z;
            for (int x = -half; x <= half; x++)
                pave(x,z,x,z,end>=1&&end<=3);
        }
        if(s.mode==1)Transport.streetDetail(plan,s,road,half);
        straightFurniture(true, 0, 0, s.length - 1);
    }

    /**
     * Rasterise an annulus between two tangent road segments. Lane dividers follow
     * the same radius as the surface, and dash phase continues through both joins.
     */
    private void bend(int turn) {
        int span = length(s) - half - 1;
        int radius = Math.clamp(s.radius,half+2,span-4);
        int lead = span - radius;
        int curved = (int)Math.round(radius * Math.PI / 2);
        for (int a = 0; a < lead; a++) {
            for (int d = -half; d <= half; d++) {
                boolean zebra = a >= 1 && a <= 3;
                pave(-turn*d,a,d,a,zebra);
                pave(turn*(span-a),span+d,d,2*lead+curved-a,zebra);
            }
        }
        for (int x = -half; x <= radius; x++) {
            for (int z = 0; z <= radius + half; z++) {
                int d = (int)Math.round(Math.hypot(radius - x, z) - radius);
                if (Math.abs(d) > half) continue;
                int t = lead + (int)Math.round(radius * Math.atan2(z, radius - x));
                pave(turn*x,lead+z,d,t,false);
            }
        }
        // Measure the spacing separately on each side so poles never bunch on the inner curve.
        for (int side : new int[]{-1, 1}) {
            int r = radius + side * offset;
            double arc = r * Math.PI / 2;
            furnish(0, 2 * lead + arc, side, (t, lamp) -> {
                if (t <= lead) {
                    fixture(-turn * side * offset, (int)Math.round(t), turn * side, 0, lamp);
                } else if (t >= lead + arc) {
                    fixture(turn * (radius + (int)Math.round(t - lead - arc)), span + side * offset, 0, -side, lamp);
                } else {
                    double angle = (t - lead) / r;
                    int x = radius - (int)Math.round(r * Math.cos(angle));
                    int z = lead + (int)Math.round(r * Math.sin(angle));
                    boolean early = angle < Math.PI / 4;
                    fixture(turn * x, z, early ? turn * side : 0, early ? 0 : -side, lamp);
                }
            });
        }
    }

    private record Point(double x,double z){
        double dist(Point b){return Math.hypot(x-b.x,z-b.z);}
        Point to(Point p,double t){return new Point(x+(p.x-x)*t,z+(p.z-z)*t);}
    }
    private record Section(Point a,Point b,double t,double len,double nx,double nz){}
    // Round the joins with tangent-continuous quadratic arcs. Every voxel belongs to
    // the closest sampled segment, so the outside sidewalk and the dashes follow the bend.
    private void route(){
        var points=new java.util.ArrayList<Point>();
        points.add(new Point(0,0));
        int[] data=s.route;
        boolean loop=s.closed();
        if(loop&&s.loop==2){
            int r=data.length<2?Math.max(s.radius,half+8):(int)Math.round(Math.hypot(data[0],data[1]));
            if(r<half+3||r>85)throw new IllegalArgumentException("Для круга нужен радиус от "+(half+3)+" до 85 блоков.");
            int n=(int)Math.ceil(Math.PI*r);
            for(int i=0;i<n;i++)points.add(new Point(r*Math.cos(2*Math.PI*i/n),r*Math.sin(2*Math.PI*i/n)));
            points.removeFirst();points.add(points.getFirst());
            data=new int[0];
        }else if(loop&&data.length==0){
            int span=Math.max(2*half+12,Math.min(96,s.length));
            data=new int[]{0,span,span,span,span,0};
        }else if(data.length<2){
            int span=s.ribbon()?s.depth:length(s);
            data=new int[]{0,span/2,span/2,span,span/2,span+span/3};
        }
        double raw=0;int bound=half+1;
        int x0=-bound,x1=bound,z0=-bound,z1=bound;
        for(int i=0;i<data.length;i+=2){
            int x=data[i],z=data[i+1];
            Point p=new Point(x,z);
            double distance=points.getLast().dist(p);
            if(distance<1)continue;
            raw+=distance;
            x0=Math.min(x0,x-bound);x1=Math.max(x1,x+bound);
            z0=Math.min(z0,z-bound);z1=Math.max(z1,z+bound);
            points.add(p);
        }
        if(loop&&s.loop==1){
            if(points.getLast().dist(points.getFirst())<2){
                var last=points.removeLast();
                raw-=points.getLast().dist(last);
            }
            if(points.size()<3)throw new IllegalArgumentException("Для кольца укажи минимум три точки.");
            raw+=points.getLast().dist(points.getFirst());
            var mid=points.getFirst().to(points.getLast(),.5);
            points.addFirst(mid);points.add(mid);
        }
        if(raw>540)throw new IllegalArgumentException("Маршрут длиннее 540 блоков");
        if(points.size()<2)throw new IllegalArgumentException("Нужна вторая точка");
        var samples=new java.util.ArrayList<Point>();
        if(loop&&s.loop==2)samples.addAll(points);
        else{
        samples.add(points.getFirst());
        for(int i=1;i<points.size()-1;i++){
            Point prev=points.get(i-1),q=points.get(i),next=points.get(i+1);
            double cut=Math.min(Math.max(half+2,s.radius),Math.min(prev.dist(q),q.dist(next))*.46);
            Point a=q.to(prev,cut/q.dist(prev)),b=q.to(next,cut/q.dist(next));
            int steps=Math.max(3,(int)Math.ceil(cut*.86));
            for(int j=0;j<=steps;j++){
                double t=(double)j/steps;
                samples.add(a.to(q,t).to(q.to(b,t),t));
            }
        }
        samples.add(points.getLast());
        }
        if(!loop&&network==null&&path==null){
            // Flatten the last few metres at either end while preserving both anchor points.
            squareEnds(samples);
        }
        for(Point a:samples){
            plan.spine.add(new double[]{a.x,a.z});
            x0=Math.min(x0,(int)Math.floor(a.x)-bound);x1=Math.max(x1,(int)Math.ceil(a.x)+bound);
            z0=Math.min(z0,(int)Math.floor(a.z)-bound);z1=Math.max(z1,(int)Math.ceil(a.z)+bound);
        }
        var chain=new java.util.ArrayList<Section>();
        double total=0;
        for(int i=1;i<samples.size();i++){
            Point a=samples.get(i-1),b=samples.get(i);
            double len=a.dist(b);
            if(len<.001)continue;
            chain.add(new Section(a,b,total,len,(b.z-a.z)/len,(a.x-b.x)/len));
            total+=len;
        }
        int w=x1-x0+1,area=w*(z1-z0+1);
        float[] near=new float[area],dist=new float[area],along=new float[area];
        Arrays.fill(near,Float.MAX_VALUE);
        boolean[] crossing=new boolean[area];
        for(Section line:chain){
            int minX=(int)Math.floor(Math.min(line.a.x,line.b.x))-bound;
            int maxX=(int)Math.ceil(Math.max(line.a.x,line.b.x))+bound;
            int minZ=(int)Math.floor(Math.min(line.a.z,line.b.z))-bound;
            int maxZ=(int)Math.ceil(Math.max(line.a.z,line.b.z))+bound;
            for(int z=minZ;z<=maxZ;z++)for(int x=minX;x<=maxX;x++){
                double dx=x-line.a.x,dz=z-line.a.z;
                double t=line.nx*dz-line.nz*dx;
                if(!loop&&((line==chain.getFirst()&&t<-.49)||(line==chain.getLast()&&t>line.len+.49)))continue;
                double d=dx*line.nx+dz*line.nz;
                double l=Math.clamp(t,0.0,line.len);
                double distance=d*d+(t-l)*(t-l);
                // A short second segment must not project a rounded bank behind
                // the shared cut plane. Restrict only the local end of a hairpin.
                if(!loop&&s.river()){
                    Section a=chain.getFirst(),b=chain.getLast();
                    if(line.t+l<2*bound&&(z-a.a.z)*a.nx-(x-a.a.x)*a.nz<-.49)continue;
                    if(total-line.t-l<2*bound&&(z-b.b.z)*b.nx-(x-b.b.x)*b.nz>.49)continue;
                }
                if(distance>=(path!=null&&half==0?.50001:(half+.5)*(half+.5)))continue;
                int index=x-x0+(z-z0)*w;
                if(index<0||index>=area)continue;
                if(near[index]<Float.MAX_VALUE&&Math.abs(line.t+l-along[index])>4*half+5&&(!loop||Math.abs(line.t+l-along[index])<total-4*half-5)
                        &&distance<(road+.5)*(road+.5)&&near[index]<(road+.5)*(road+.5))crossing[index]=true;
                if(near[index]<=distance)continue;
                near[index]=(float)distance;
                dist[index]=(float)Math.copySign(Math.sqrt(distance),d);
                along[index]=(float)(line.t+l);
            }
        }
        for(int i=0;i<area;i++)if(near[i]<Float.MAX_VALUE){
            int u=x0+i%w,v=z0+i/w;
            if(network!=null)network.cell(u,v,Math.round(dist[i]),Math.round(along[i]));
            else if(path!=null)path.surface(u,v,Math.round(dist[i]),Math.round(along[i]));
            else if(crossing[i])plan.set(u,0,v,ASPHALT);
            else{
                int progress=loop?(int)Math.round(along[i]*6*Math.round(total/6)/total):Math.round(along[i]);
                int d=Math.round(dist[i]);
                if(dashed(d))plan.set(u,0,v,ASPHALT);
                else pave(u,v,d,progress,false);
            }
        }
        if(network!=null)return;
        if(path!=null){
            for(Section line:chain){
                for(int t=(int)Math.ceil(line.t);t<line.t+line.len&&t<=total-2;t++){
                    Point u=line.a.to(line.b,(t-line.t)/line.len);
                    for(int side:new int[]{1,-1}){
                        int a=(half-1)*side;
                        int x=(int)Math.round(u.x+line.nx*a),z=(int)Math.round(u.z+line.nz*a);
                        if(!plan.get(x,0,z).equals("air"))path.streetDetail(x,z,a,t,
                            Math.abs(line.nx)>.7?(line.nx*side>0?1:3):(line.nz*side>0?2:0));
                    }
                }
            }
            return;
        }
        if(s.marking!=2)for(int lane=1-road;lane<road;lane++)if(dashed(lane))
            dashes(chain,total,lane,loop,x0,z0,w,crossing);
        if(loop&&s.loop==2){
            int radius=(int)Math.round(points.getFirst().x);
            for(int side:new int[]{-1,1}){
                int r=radius+side*offset;
                int count=Math.max(1,(int)Math.round(2*Math.PI*r/s.spacing));
                for(int k=0;k<count*2&&s.walk>0;k++){
                    boolean lamp=k%2==0;
                    if(lamp?!s.fixtures:!s.trees||r<5||s.spacing<7)continue;
                    double a=Math.PI*k/count;
                    int x=(int)Math.round(r*Math.cos(a)),z=(int)Math.round(r*Math.sin(a));
                    boolean ew=Math.abs(x)>Math.abs(z);
                    fixture(x,z,ew?-side*Integer.signum(x):0,ew?0:-side*Integer.signum(z),lamp);
                }
            }
            return;
        }
        if(loop){
            if(s.walk>0)for(int side:new int[]{-1,1})loopFurniture(chain,side);
            return;
        }
        for(int side:new int[]{-1,1})furnish(0,total,side,(t,lamp)->{
            for(Section line:chain)if(line.t+line.len>=t){
                Point u=line.a.to(line.b,(t-line.t)/line.len);
                int x=(int)Math.round(u.x+line.nx*offset*side);
                int z=(int)Math.round(u.z+line.nz*offset*side);
                boolean vert=Math.abs(line.nx)>Math.abs(line.nz);
                fixture(x,z,vert?-(int)Math.signum(line.nx)*side:0,vert?0:-(int)Math.signum(line.nz)*side,lamp);
                break;
            }
        });
    }

    private boolean dashed(int d){
        return Math.abs(d)<road&&(road-Math.abs(d))%4==0&&s.marking!=2
            &&material(d,-s.stripePhase*s.phaseDirection,false).equals(STRIPE)
            &&material(d,(3-s.stripePhase)*s.phaseDirection,false).equals(ASPHALT);
    }
    private static Point offsetPoint(java.util.List<Section> chain,double t,int lane,boolean loop){
        int lo=0,hi=chain.size()-1;
        while(lo<hi){int m=(lo+hi)/2;if(chain.get(m+1).t<=t)lo=m+1;else hi=m;}
        Section e=chain.get(lo),a=lo>0?chain.get(lo-1):loop?chain.getLast():e,
            b=lo+1<chain.size()?chain.get(lo+1):loop?chain.getFirst():e;
        double f=Math.clamp((t-e.t)/e.len,0.,1.);
        Point centre=e.a.to(e.b,f);
        double x=e.nx+a.nx*(1-f)+b.nx*f,z=e.nz+a.nz*(1-f)+b.nz*f;
        double scale=lane/Math.max(.5,Math.hypot(x,z));
        return new Point(centre.x+x*scale,centre.z+z*scale);
    }
    // Fit a whole number of periods around the loop. Each dash has exactly
    // one pixel per step on its major axis, including at the closing seam.
    private void dashes(java.util.List<Section> chain,double total,int lane,boolean loop,int x0,int z0,int w,boolean[] crossing){
        double period=loop?total/Math.max(1,Math.round(total/6)):6;
        double phase=Math.floorMod((1-s.stripePhase)*s.phaseDirection,6)*period/6;
        for(double c=phase-period;c<=total+period;c+=period){
            double t1=c-period/6,t2=c+period/6;
            if(t2<0||t1>total||loop&&(c<0||c>=total-.0001))continue;
            if(loop&&t1<0)t1+=total;
            if(loop&&t2>total)t2-=total;
            Point a=offsetPoint(chain,t1,lane,loop),b=offsetPoint(chain,t2,lane,loop);
            double dx=b.x-a.x,dz=b.z-a.z,scale=Math.max(Math.abs(dx),Math.abs(dz));
            if(scale<1.e-6)continue;
            Point mid=offsetPoint(chain,c,lane,loop);
            // Quantise around the centre. Rounding both tips first made every
            // other diagonal stroke one block shorter than its neighbours.
            for(int j=-1;j<=1;j++){
                if(!loop&&(c+j<-.01||c+j>total+.01))continue;
                int u=(int)Math.round(mid.x+j*dx/scale),v=(int)Math.round(mid.z+j*dz/scale),i=u-x0+(v-z0)*w;
                if(i>=0&&i<crossing.length&&!crossing[i]&&plan.get(u,0,v).equals(ASPHALT))plan.set(u,0,v,STRIPE);
            }
        }
    }

    // Walk the actual inner and outer kerbs. Their perimeters are different,
    // so the last interval back to the first pole has to be fitted on each side.
    private void loopFurniture(java.util.List<Section> chain,int side){
        var ring=new java.util.ArrayList<Point>();
        var distances=new double[chain.size()+1];
        for(int i=0;i<chain.size();i++){
            var a=chain.get(i);var prev=chain.get(Math.floorMod(i-1,chain.size()));
            double x=a.nx+prev.nx,z=a.nz+prev.nz;
            double scale=side*offset/Math.max(.001,Math.hypot(x,z));
            ring.add(new Point(a.a.x+x*scale,a.a.z+z*scale));
        }
        ring.add(ring.getFirst());
        for(int i=1;i<ring.size();i++)distances[i]=distances[i-1]+ring.get(i-1).dist(ring.get(i));
        double length=distances[chain.size()];
        if(length<3)return;
        int n=Math.max(1,(int)Math.round(length/(s.fixtures?s.spacing:s.planting)));
        for(int k=0;k<2*n;k++){
            boolean lamp=k%2==0;
            if(lamp?!s.fixtures:!s.trees||s.fixtures&&length/n<7)continue;
            double t=k*length/(2*n);
            int i=0;while(i+1<chain.size()&&distances[i+1]<=t)i++;
            var u=ring.get(i).to(ring.get(i+1),(t-distances[i])/Math.max(.001,distances[i+1]-distances[i]));
            var a=chain.get(i);boolean vert=Math.abs(a.nx)>Math.abs(a.nz);
            fixture((int)Math.round(u.x),(int)Math.round(u.z),vert?-(int)Math.signum(a.nx)*side:0,vert?0:-(int)Math.signum(a.nz)*side,lamp);
        }
    }

    // Give each diagonal a flat lead as long as the removable cap. Compute both
    // tangents from the unmodified line, even on a single short diagonal.
    private void squareEnds(java.util.ArrayList<Point> path){
        if(path.size()<2)return;
        var ends=StreetEnds.ends(s);
        if(ends.size()!=2)return;
        var raw=new java.util.ArrayList<>(path);
        path.clear();path.add(raw.getFirst());
        for(int i=1;i<raw.size();i++){
            var a=raw.get(i-1);var b=raw.get(i);
            boolean start=i==1,finish=i==raw.size()-1;
            double len=a.dist(b),dx=b.x-a.x,dz=b.z-a.z;
            if((!start&&!finish)||Math.abs(dx)<.01||Math.abs(dz)<.01||len<4){
                path.add(b);continue;
            }
            int tx=Math.abs(dx)>Math.abs(dz)?(int)Math.signum(dx):0,tz=tx==0?(int)Math.signum(dz):0;
            int first=start?StreetEnds.depth(s,ends.getFirst()):0,last=finish?StreetEnds.depth(s,ends.getLast()):0;
            Point l=new Point(a.x+first*tx,a.z+first*tz),r=new Point(b.x-last*tx,b.z-last*tz);
            if(start)path.add(l);
            double reach=Math.min(l.dist(r)*.33,Math.max(4,half*1.6));
            Point left=new Point(l.x+reach*(start?tx:dx/len),l.z+reach*(start?tz:dz/len));
            Point right=new Point(r.x-reach*(finish?tx:dx/len),r.z-reach*(finish?tz:dz/len));
            int steps=Math.max(4,(int)Math.ceil(l.dist(r)/2));
            for(int j=1;j<steps;j++){
                double t=(double)j/steps;
                var m=left.to(right,t);
                path.add(l.to(left,t).to(m,t).to(m.to(right.to(r,t),t),t));
            }
            path.add(r);if(finish)path.add(b);
        }
    }

    /** Merge a new straight avenue with a previously placed perpendicular road. */
    static void cross(Plan p,Settings current,Settings previous,int center){cross(p,current,previous,center,0);}
    static void cross(Plan p,Settings current,Settings previous,int center,int closed){
        Streets a=new Streets(p,current), b=new Streets(p,previous);
        int limitX=a.road+7,limitZ=b.road+7;
        for(int z=-limitZ;z<=limitZ;z++)for(int x=-limitX;x<=limitX;x++){
            int u=Math.abs(x),v=Math.abs(z);
            if(u>a.half&&v>b.half)continue;
            int k=z+center;
            if(closed*z>b.road)continue;
            if(closed*z==b.road){b.pave(x,k,z,x,false);continue;}
            for(int y=1;y<=10;y++)if(!p.get(x,y,k).equals("air"))p.set(x,y,k,"air");
            if(u<=a.road+1&&v<=b.road+1||u>a.road&&v>b.road&&u+v<=a.road+b.road+3&&u<=a.half&&v<=b.half)
                p.set(x,0,k,a.ASPHALT);
            else{
                boolean north=u-a.road<=v-b.road;
                int delta=north?v-b.road:u-a.road;
                Streets st=north?a:b;
                int across=north?x:z;
                if(delta==5&&st.s.crosswalk&&Math.abs(across)<=st.road&&(north?z*across>0:x*across<0))
                    p.set(x,0,k,st.STRIPE);
                else st.pave(x,k,across,north?k:x,delta>=2&&delta<=4);
            }
        }
    }

    private static int nearest(int v, int[] axes) {
        int distance = v - axes[0];
        for (int i = 1; i < axes.length; i++) {
            int next = v - axes[i];
            if (Math.abs(next) < Math.abs(distance)) distance = next;
        }
        return distance;
    }

    /** A single junction or a grid of nine junctions with four independent plots. */
    private void grid(boolean district) {
        int lotWidth = s.width + 2*s.setbackX();
        int lotDepth = s.depth + 2*s.setbackZ();
        int pitchX = lotWidth + width(s);
        int pitchZ = lotDepth + width(s);
        int approach = district ? road + 7 : length(s) / 2;
        int tail = district ? approach : length(s) - 1 - approach;
        int[] xs = district ? new int[]{-pitchX, 0, pitchX} : new int[]{0};
        int[] zs = district ? new int[]{approach, approach + pitchZ, approach + 2 * pitchZ} : new int[]{approach};
        int minX = xs[0] - approach, maxX = xs[xs.length - 1] + tail;
        boolean tee=!district&&s.bend==5;
        int maxZ = tee ? approach+half : zs[zs.length - 1] + tail;
        for (int z = 0; z <= maxZ; z++) {
            int dz = nearest(z, zs);
            for (int x = minX; x <= maxX; x++) {
                int dx = nearest(x, xs);
                if(tee&&dz>=road){
                    pave(x,z,dz,x,false);continue;
                }
                boolean vertical = Math.abs(dx) <= Math.abs(dz);
                int across = vertical ? dx : dz;
                if(Math.abs(across)>half){
                    if(!district&&s.walk>0&&Math.abs(dx)+Math.abs(dz)<=2*half+3)
                        plan.set(x,0,z,PAVING);
                    continue;
                }
                int fromCross = Math.abs(vertical ? dz : dx) - road;
                String tile;
                if(fromCross<=0 || Math.abs(across)>road&&Math.abs(dx)+Math.abs(dz)<2*road+4)tile=ASPHALT;
                else if(fromCross==5&&s.crosswalk&&(vertical?dz*across>0:dx*across<0)&&Math.abs(across)<=road)tile=STRIPE;
                else if (fromCross == 1 && Math.abs(across) <= road) tile = ASPHALT;
                else tile = material(across, vertical ? z : x, fromCross >= 2 && fromCross <= 4);
                plan.set(x,0,z,tile);
                if(tile.equals("moss_block")&&s.divider==3&&across==0)plan.set(x,1,z,HEDGE);
            }
        }
        for (int x : xs) alongAxis(true, x, zs, 0, tee?approach:maxZ);
        for (int z : zs) alongAxis(false, z, xs, minX, maxX);
        if(s.detail>0&&s.walk>0&&s.fixtures){
            for(int x:xs)for(int z:zs)signals(x,z);
        }
        if (!district) return;
        boolean[] used = new boolean[Catalog.HOMES.length];
        for (int j = 0; j < 2; j++) {
            for (int i = 0; i < 2; i++) {
                lot(xs[i] + half + 1, zs[j] + half + 1, lotWidth, lotDepth,
                        i + j * 2, used);
            }
        }
    }

    private void signals(int x,int z){
        for(int i=0;i<4;i++){
            if(s.mode==1&&s.bend==5&&i==0)continue;
            signal(x,z,i);
        }
    }
    void signal(int x,int z,int i){
        int u=x+Plan.rx(road+1,road+4,i),v=z+Plan.rz(road+1,road+4,i);
        if(plan.get(u,0,v).equals("air"))return;
        plan.fill(u,1,v,u,5,v,"polished_blackstone_wall");
        int a=u+Plan.rx(-1,0,i),b=v+Plan.rz(-1,0,i);
        plan.set(a,5,b,"black_concrete");
        for(int j=0;j<3;j++){
            plan.set(a,4-j,b,"black_concrete");
            int X=a+Plan.rx(0,1,i),Z=b+Plan.rz(0,1,i);
            plan.set(X,4-j,Z,j==0?"red_concrete":j==1?"yellow_concrete":"lime_concrete");
        }
        plan.note("Светофоры");
    }
    private void alongAxis(boolean vertical, int axis, int[] nodes, int min, int max) {
        int start = min + 1;
        int buffer = road + (s.crosswalk ? 6 : 4);
        for (int node : nodes) {
            straightFurniture(vertical, axis, start, node - buffer);
            start = node + buffer;
        }
        straightFurniture(vertical, axis, start, max - 1);
    }

    private interface Slot { void place(double distance, boolean lamp); }

    private void furnish(double low, double high, int side, Slot slot) {
        if(s.walk==0||high<low)return;
        boolean align=s.mode==1&&(s.bend==0||s.bend==4&&!s.closed()||s.bend==1||s.bend==2);
        double first=align?low+Math.floorMod(s.lampPhase-(int)low,s.spacing):low;
        if(s.fixtures)for(double p=first;p<=high;p+=s.spacing)slot.place(p,true);
        if(s.trees){
            if(s.mode==2&&s.nature!=0)return;
            double p=(s.fixtures?first:low)+(s.fixtures?Math.min(s.spacing/2.0,s.planting/2.0):0);
            for(;p<=high;p+=s.planting){
                double near=Math.abs(Math.IEEEremainder(p-first,s.spacing));
                if(s.fixtures&&near<2.1)continue;
                slot.place(p,false);
            }
        }
    }

    private void straightFurniture(boolean vertical, int axis, int start, int end) {
        for (int side : new int[]{-1, 1}) {
            int outer = axis + side * offset;
            furnish(start, end, side, (distance, lamp) -> {
                int t = (int)Math.round(distance);
                if (vertical) fixture(outer, t, -side, 0, lamp);
                else fixture(t, outer, 0, -side, lamp);
            });
            if(s.mode==2&&s.trees&&s.nature!=0){
                if(specimen==null)specimen=Frontage.plant(s,13);
                int reach=Math.max(specimen.maxX()-specimen.minX(),specimen.maxZ()-specimen.minZ())+1;
                int step=Math.max(s.planting,reach+3);
                if(s.fixtures)step=(step+s.spacing-1)/s.spacing*s.spacing;
                int margin=Math.max(reach/2+1,s.fixtures?s.spacing/2:0);
                for(int t=start+margin;t<=end-reach/2-1;t+=step){
                    int across=axis+side*(road+1+s.walk/2);
                    int x=(vertical?across:t)-(specimen.minX()+specimen.maxX())/2;
                    int z=(vertical?t:across)-(specimen.minZ()+specimen.maxZ())/2;
                    StreetLights.tree(plan,x,z,specimen);
                }
            }
        }
    }

    private boolean pavement(int x, int z) {
        String base = plan.get(x, 0, z);
        return (base==KERB || base==PAVING || base.equals("moss_block")) && plan.get(x, 1, z).equals("air");
    }

    private void fixture(int x, int z, int dx, int dz, boolean lamp) {
        // Rounding both coordinates of an arc can move a pole one voxel off a narrow walk.
        if (!pavement(x, z)) {
            if (pavement(x + dx, z + dz)) { x += dx; z += dz; }
            else if (pavement(x - dx, z - dz)) { x -= dx; z -= dz; }
            else if (pavement(x + dz, z + dx)) { x += dz; z += dx; }
            else if (pavement(x - dz, z - dx)) { x -= dz; z -= dx; }
            else return;
        }
        plan.note(lamp?"Фонари":"Деревья");
        if(lamp){
            if(s.detail==2&&s.walk>=4){
                int ax=x+dz*2,az=z+dx*2;
                if(pavement(ax,az)&&plan.get(ax,1,az).equals("air")){plan.set(ax,1,az,"polished_blackstone");plan.set(ax,2,az,"iron_trapdoor");plan.note("Урны");}
            }
            StreetLights.place(plan,x,z,dx,dz,s.lamp,KERB);
        }else{
            var tree=new Plan();
            if(s.mode==1&&s.variant==5)Transport.palm(tree);
            else if(s.tree>=5)Props.tree(tree,0,0,s.tree,1,true);
            else{
                String species=switch(s.tree){case 1->"birch";case 2->"oak";case 3->"spruce";case 4->"cherry";default->random.nextBoolean()?"oak":"birch";};
                streetTree(tree,species,4+random.nextInt(2));
            }
            // If the canopy would fall beyond the outside edge, move the
            // entire tree one block inward when there is a second paving row.
            if(!roomForCrown(x,z)&&pavement(x+dx,z+dz)){x+=dx;z+=dz;}
            if(roomForCrown(x,z))StreetLights.tree(plan,x,z,tree);
        }
    }

    private boolean roomForCrown(int x,int z){
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
            if(plan.get(x+i,0,z+j).equals("air"))return false;
        return true;
    }

    static void streetTree(Plan tree,String species,int h){
        tree.set(0,0,0,"moss_block");
        tree.fill(0,1,0,0,h,0,species+"_log");
        String leaves=species+"_leaves[persistent=true]";
        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++){
            int d=Math.abs(a)+Math.abs(b);
            int lo=d==0?h+1:d==2?h:h-1;
            int hi=d==0?h+2:d==2?h:h+1;
            if(species.equals("spruce")){if(d!=0)lo--;hi+=d==0?1:0;}
            if(species.equals("cherry")){hi++;if(d!=0)lo--;}
            tree.fill(a,lo,b,a,hi,b,leaves);
        }
    }

    /** Keep a five-block setback for entrances, projections, and a landscaped apron. */
    private void lot(int x, int z, int w, int d, int index, boolean[] used) {
        int use=s.plots[index];
        if(use!=0){
            Settings local=s.copy();local.rowCount=1;local.edits=new int[0];local.court=0;local.design=0;local.seed+=index*34993;
            boolean outdoors=use==1||use==2||use==8||use==9||use==12||use==14||use==15||use>=19&&use<22;
            local.mode=outdoors?4:3;
            int marginX=outdoors?0:1,marginZ=outdoors?0:1;
            if(use==22)Designs.select(local,s.services[index],s.frontVariants[index]);
            local.clearX=local.clearZ=0;
            local.width=w-2*marginX;local.depth=d-2*marginZ;
            if(outdoors){
                local.space=switch(use){case 1->6;case 2->8;case 8->20;case 9->17;case 12->15;case 19->30;case 20->28;case 21->36;default->12;};
            }else if(use==22){
                local.floors=s.heights[index]>0?s.heights[index]:Math.min(s.floors,local.floors);
            }else{
                local.service=switch(use){case 3->2;case 4->0;case 5->6;case 6->8;case 7->12;case 10->9;case 11->11;case 16->28;case 17->25;case 18->27;default->5;};
                local.floors=s.heights[index]>0?s.heights[index]:Math.min(s.floors,Catalog.SERVICES[local.service].floors());
            }
            plan.fill(x,0,z,x+w-1,0,z+d-1,PAVING);
            if(use==15){plan.fill(x+1,0,z+1,x+w-2,0,z+d-2,"moss_block");return;}
            local.clamp();
            var sub=Projects.generate(local);
            if(index<2)plan.paste(sub,x+w-1-marginX,0,z+d-1-marginZ,2);
            else plan.paste(sub,x+marginX,0,z+marginZ,0);
            return;
        }
        plan.fill(x, 0, z, x + w - 1, 0, z + d - 1, PAVING);
        for (int side : new int[]{0, w - 1}) {
            int edge = x + side;
            plan.fill(edge, 0, z, edge, 0, z + d - 1, KERB);
            int bed = edge + (side == 0 ? 1 : -1);
            for (int n = 3; n < d - 3; n++) {
                if (Math.abs(n - d / 2) <= 2) continue;
                plan.set(bed, 0, z + n, "moss_block");
                if (s.trees)
                    plan.set(bed, 1, z + n, n % 4 == 0 ? "flowering_azalea_leaves[persistent=true]" : HEDGE);
            }
            String bench = side == 0 ? "spruce_stairs[facing=west]" : "spruce_stairs[facing=east]";
            plan.fill(bed, 1, z + d / 2 - 1, bed, 1, z + d / 2 + 1, bench);
            plan.set(bed, 1, z + d / 2 - 2, KERB);
            plan.set(bed, 1, z + d / 2 + 2, KERB);
            if (s.lights) {
                plan.set(edge, 0, z + 1, "sea_lantern");
                plan.set(edge, 0, z + d - 2, "sea_lantern");
            }
        }
        // Changing the number of roadside trees must not regenerate the buildings.
        Random lotSeed = new Random(s.seed ^ (0x9E3779B97F4A7C15L * (index + 1)));
        Settings house = s.copy();
        house.mode = 0;house.clearX=house.clearZ=0;
        house.width = Math.clamp(w-2*s.setbackX()+2*s.growX(),15,51);
        house.depth = Math.clamp(d-2*s.setbackZ()+2*s.growZ()+(s.yard(index)==0&&s.hasYards()?12:0),13,45);
        house.floors = Math.min(s.floors, 12);
        if (index > 0) {
            house.seed = lotSeed.nextInt();
            house.floors = Math.max(1, house.floors - lotSeed.nextInt(1 + house.floors / 2));
            if (s.mix) {
                do house.style = lotSeed.nextInt(used.length); while (Designs.groupId(house.style)||used[house.style]);
                house.shape = house.roof = house.mural = 0;
                Arrays.fill(house.materials, "");
                if (Catalog.HOMES[house.style].group()==1) house.floors = Math.min(house.floors, 3);
            }
        }
        if(s.fronts[index]!=0)house.style=Designs.faceId(s.fronts[index]);
        if(s.heights[index]!=0)house.floors=s.heights[index];
        house.court=0;house.rowCount=1;
        used[house.style] = true;
        Plan building = new Plan();
        Buildings.generate(building, house);
        int left = x + (w - house.width) / 2;
        int front = z + (d - house.depth) / 2;
        if(s.yard(index)!=0){
            int offset=5,depth=d-house.depth-offset-3;
            front=index<2?z+d-house.depth-offset:z+offset;
            house.court=s.yard(index);
            Courts.add(plan,house,x+2,index<2?z+1:front+house.depth+2,w-4,depth);
        }
        // Entries in both rows face the central boulevard.
        if (index < 2) plan.paste(building, left + house.width - 1, 0, front + house.depth - 1, 2);
        else plan.paste(building, left, 0, front, 0);
    }
}
