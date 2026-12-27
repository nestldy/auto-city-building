package ru.gorod;

import java.util.*;
import net.minecraft.util.math.BlockPos;
import ru.gorod.StreetEnds.End;

/** Pair terminals in the same coordinate system, including the closed arms of a district. */
final class NetworkFit {
    record Match(End here,End there,End source,Gorod.Build old,int shift,int gap){}
    static End local(Request req,Gorod.Build old,End e){
        var at=AutoWalk.at(old.site,old.turn,e.x(),e.z());
        int dx=at.getX()-req.origin().getX(),dz=at.getZ()-req.origin().getZ();
        return new End(Plan.rx(dx,dz,-req.rotation()),Plan.rz(dx,dz,-req.rotation()),(old.turn+e.r()-req.rotation())&3);
    }
    static int cost(Match m){return Math.abs(m.gap)+Math.abs(m.shift)*2;}
    static List<Match> matches(Request req,List<Gorod.Build> older){
        var s=req.settings();
        var result=new ArrayList<Match>();
        for(var a:StreetEnds.ends(s)){
            Match best=null;
            for(var old:older){
                if(old.street.edits.length>0||old.imported||old.street.closed())continue;
                for(var e:StreetEnds.ends(old.street)){
                    var b=local(req,old,e);
                    if(((b.r()-a.r())&3)!=2)continue;
                    int x=Plan.rx(b.x()-a.x(),b.z()-a.z(),-a.r()),z=Plan.rz(b.x()-a.x(),b.z()-a.z(),-a.r());
                    if(Math.abs(x)>StreetJoin.tolerance(s)||z>25||z< -Math.max(4,StreetEnds.depth(old.street,e)))continue;
                    var m=new Match(a,b,e,old,x,z);
                    if(best==null||cost(m)<cost(best))best=m;
                }
            }
            if(best!=null)result.add(best);
        }
        result.sort(Comparator.comparingInt(NetworkFit::cost));return result;
    }
    static int sign(End e){return e.x()==0&&e.z()==0?-1:1;}
    static Request align(CityLog log,Request req,Plan p){
        Settings s=req.settings();
        if(s.mode!=1||s.closed()||s.special()&&!s.motorBridge()||s.edits.length!=0)return req;
        var list=matches(req,log.roads(req,p));
        if(list.isEmpty())return req;
        var a=list.getFirst();
        if(StreetEnds.junction(s)){
            // Each pair of opposed arms constrains one coordinate. Pin both
            // axes independently, including an exact match (zero shift).
            int x=0,z=0;
            boolean hasX=false,hasZ=false;
            for(var m:list){
                if((m.here.r()&1)==0&&!hasX){
                    x=Plan.rx(m.shift,0,m.here.r());hasX=true;
                }else if((m.here.r()&1)!=0&&!hasZ){
                    z=Plan.rz(m.shift,0,m.here.r());hasZ=true;
                }
            }
            // Avoid overlapping the two approach markings when the cursor is
            // inside a previous arm. Adjacent tips are one block apart.
            if(a.gap<=0){
                if(!hasX)x=Plan.rx(0,a.gap-1,a.here.r());
                if(!hasZ)z=Plan.rz(0,a.gap-1,a.here.r());
            }
            return new Request(false,AutoWalk.at(req.origin(),req.rotation(),x,z),req.rotation(),s);
        }
        var old=a.old.street;
        if(s.motorBridge()&&s.bridgeStyle==old.variant&&!old.special()&&s.lanes==old.lanes)Transport.profile(s,old);
        if(s.lanes==old.lanes&&s.divider!=0&&old.divider!=0)s.divider=old.divider;
        if(s.fixtures&&old.fixtures&&s.lamp==old.lamp&&s.variant==old.variant)s.spacing=old.spacing;
        int otherT=StreetEnds.atEnd(old,a.source,old.bend==4?Projects.generate(old.copy()):new Plan());
        int hereT=StreetEnds.atEnd(s,a.here,p);
        int orientation=-sign(a.source)*sign(a.here);
        int pos=otherT+sign(a.source)*a.gap;
        s.phaseDirection=orientation*old.phaseDirection;
        s.stripePhase=Math.floorMod(old.stripePhase+old.phaseDirection*pos-s.phaseDirection*hereT,30);
        s.lampPhase=Math.floorMod(hereT+orientation*(old.lampPhase-pos),s.spacing);
        int dx=0,dz=0;
        for(var m:list)if(m.shift!=0&&(s.bend==4||m==a||(m.here.r()&1)!=(a.here.r()&1))){
            int x=Plan.rx(m.shift,0,m.here.r()),z=Plan.rz(m.shift,0,m.here.r());
            if(s.bend==4&&s.route.length>=2){
                if(sign(m.here)<0){
                    dx=x;dz=z;
                    for(int i=0;i<s.route.length;i+=2){s.route[i]-=x;s.route[i+1]-=z;}
                }else{s.route[s.route.length-2]+=x;s.route[s.route.length-1]+=z;}
            }else{
                if((m.here.r()&1)==0)dx=x;else dz=z;
            }
        }
        s.clamp();
        return new Request(false,AutoWalk.at(req.origin(),req.rotation(),dx,dz),req.rotation(),s);
    }
    static void restore(Plan p,End target,End source,Settings s){
        if(s.motorBridge())return;
        Plan part=new Plan();
        if(s.bend==4)part.spine.addAll(Projects.generate(s.copy()).spine);
        StreetEnds.open(part,s,source);
        int turn=(target.r()-source.r())&3;
        part.forEach((x,y,z,b)->{
            int X=target.x()+Plan.rx(x-source.x(),z-source.z(),turn);
            int Z=target.z()+Plan.rz(x-source.x(),z-source.z(),turn);
            p.set(X,y,Z,b);
        });
    }
    static void connect(Plan p,Settings s,Match m){
        var a=m.here;var old=m.old.street;
        restore(p,m.there,m.source,old);
        StreetEnds.open(p,s,a);
        if(StreetEnds.shortLink(p,s,a,old,m.source,m.gap,m.shift))return;
        int wa=Streets.width(s)/2-s.walk,wb=Streets.width(old)/2-old.walk;
        var profile=s.copy();
        if(profile.motorBridge()){profile.network=0;profile.variant=s.bridgeStyle;}
        var paint=new Streets(p,profile);
        int along=StreetEnds.atEnd(s,a,p);
        int gap=m.gap;
        if(wa!=wb&&m.shift==0&&!s.motorBridge()&&!old.motorBridge()){
            taper(p,s,m,wa,wb,along);return;
        }
        int start=wa!=wb||m.shift!=0?Math.min(StreetEnds.depth(s,a),4):0;
        if(StreetEnds.junction(s))start=Math.min(start,Math.max(0,StreetEnds.depth(s,a)-6));
        if(s.motorBridge())start=0;
        for(int j=-start;j<gap;j++){
            double t=(j+start)/(double)(gap+start);
            int move=(int)Math.round(t*m.shift),r=(int)Math.round(wa+(wb-wa)*t);
            int walk=(int)Math.round(s.walk+(old.walk-s.walk)*t);
            int step=along+j*sign(a);
            for(int u=-r-walk;u<=r+walk;u++){
                int x=a.x(u+move,j),z=a.z(u+move,j);
                int d=Math.abs(u)>r?wa+Math.abs(u)-r:(int)Math.round((double)u*wa/r);
                String tile=paint.material(d,step,false);
                if(wa!=wb&&Math.abs(u)<r&&Math.abs(u)>1)tile=Buildings.palette(s)[13];
                if(wa!=wb&&Math.abs(u)==r&&s.marking!=2)tile=Buildings.palette(s)[15];
                p.set(x,0,z,tile);
            }
            if(j>0&&s.fixtures&&walk>0&&Math.floorMod(step-s.lampPhase,s.spacing)==0)
                for(int side:new int[]{-1,1}){
                    int u=move+side*(r+Math.min(walk,profile.variant==5?4:s.grass==1?1:2));
                    StreetLights.place(p,a.x(u,j),a.z(u,j),Plan.rx(-side,0,a.r()),Plan.rz(-side,0,a.r()),s.lamp,Buildings.palette(s)[14]);
                }
        }
        p.note("Продолжения дорог");
    }
    // Blend from the open section to the last row before the zebra.
    // Repaint the whole old and new width, including any previous cap.
    private static void taper(Plan p,Settings s,Match m,int wa,int wb,int along){
        var a=m.here;var old=m.old.street;
        int depth=StreetEnds.depth(s,a),other=StreetEnds.depth(old,m.source);
        int start=StreetEnds.junction(s)?0:-Math.min(depth,Math.abs(wa-wb)*2+2);
        int end=m.gap+(StreetEnds.junction(old)?0:Math.min(other,Math.abs(wa-wb)*2+2));
        if(end<=start)return;
        var wide=wa>wb?s:old;
        var narrow=wa>wb?old:s;
        var material=Buildings.palette(wide);
        int max=Math.max(wa+s.walk,wb+old.walk);
        for(int j=start;j<=end;j++){
            double t=(j-start)/(double)(end-start);
            int radius=(int)Math.round(wa+(wb-wa)*t);
            int window=wa>wb?j-start:end-j;
            boolean divider=(wide.divider>0&&wide.lanes%2==0)&&window<(end-start)*.46;
            boolean endMark=divider&&window+1>=(end-start)*.46;
            for(int u=-max;u<=max;u++){
                int x=a.x(u,j),z=a.z(u,j),d=Math.abs(u);
                String tile=d>radius+1?material[12]:d==radius+1?material[14]:
                    d==radius&&wide.marking!=2?material[15]:material[13];
                if(d<radius){
                    if(divider&&d==0)tile=endMark?material[14]:wide.divider==1?material[14]:"moss_block";
                    if(divider&&d==1&&wide.marking!=2)tile=wide.marking==1?"yellow_concrete":material[15];
                    if(!divider&&narrow.lanes==2&&d==0&&narrow.marking!=2&&
                        Math.floorMod(s.stripePhase+s.phaseDirection*(along+j*sign(a)),6)<3&&window<end-start-1)tile=material[15];
                }
                p.set(x,0,z,tile);
                if(p.get(x,1,z).contains("_leaves"))p.set(x,1,z,"air");
            }
        }
        p.note("Плавные переходы");
    }
    static void branches(Request req,Plan p,List<Gorod.Build> older,List<StreetCorner> corners){
        Settings s=req.settings();
        if(s.bend!=0||s.mode!=1||s.special())return;
        int radius=StreetJoin.radius(s);
        for(var old:older)if(!old.street.special())for(var a:StreetEnds.ends(old.street)){
            End e=local(req,old,a);
            if((e.r()&1)==0||e.x()*Plan.rx(0,1,e.r())>=0)continue;
            if(corners.stream().anyMatch(c->c.covers(e.z(),s)))continue;
            int d=Math.abs(e.x()),r=StreetJoin.radius(old.street);
            if(d<radius-1||d>radius+s.walk+12)continue;
            var link=new RoadLinks.Link(e,d,s);
            if(e.z()<r+3||e.z()+r+3>=s.length){
                if(RoadLinks.corner(p,s,old.street,link))restore(p,e,a,old.street);
                continue;
            }
            restore(p,e,a,old.street);
            RoadLinks.attach(p,old.street,link);
        }
    }
}
