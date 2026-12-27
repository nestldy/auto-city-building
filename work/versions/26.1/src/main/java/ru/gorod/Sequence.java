package ru.gorod;

/** Shared 20 Hz construction schedule, used by server, plant and the editor. */
final class Sequence {
    final int pace,foot,roof,done,end,height,top,work,stage,lag;
    final int left,near,w,d,mode,kind,style;
    final boolean animate,rig,road,arena,building,tower,green;
    final Plant scene;
    private final float[] order;
    private final int floors,rows,lot,arms;
    private final String marking;
    Sequence(Settings s,Plan p){
        top=Math.max(0,p.maxY());mode=s.mode;kind=s.space;style=s.bend;
        animate=s.speed!=3;
        road=(mode==1||s.ribbon())&&!Parts.hasBuildings(s);building=s.building()||Parts.hasBuildings(s);arena=s.arena();
        tower=building||arena||mode==4&&!road&&Rig.supported(s,top);
        green=(mode==4||mode==5)&&!tower&&!road;
        rig=animate&&s.scaffold&&!p.runs.isEmpty();
        left=p.minX();near=p.minZ();w=p.maxX()-left+1;d=p.maxZ()-near+1;
        int span=Math.max(w,d);
        floors=Parts.hasBuildings(s)?Math.max(s.floors,(top+3)/4):s.floors;rows=s.rowCount;lot=s.width+s.gap;
        arms=mode==1?Streets.width(s)/2:0;
        marking=Buildings.palette(s)[15];
        pace=s.speed==1?5:s.speed==2?19:10;
        height=Math.min(348,((top+3)/4)*4);
        stage=animate?Math.max(3,pace*3/4):0;
        var path=road?Plant.path(s,p):java.util.List.<Plant.Key>of();
        order=road&&animate?Plant.progress(path,left,near,w,d,style,arms):null;
        int route=path.isEmpty()?span:path.getLast().t();
        foot=!animate?0:stage+(road?Math.max(pace*3,Math.min(50*pace,(route+18)*pace/11)):pace*(2+Math.min(4,span/40)));
        lag=mode==2?pace*3:mode==0&&rows>1?pace*Math.min(4,rows-1):0;
        int length=building?Math.max(floors*pace,(height-4)*pace/4)+lag:
            arena?pace*(9+span/12):tower?pace*(6+top/4):green?pace*(4+Math.min(7,span/13)):pace*2;
        roof=!animate?0:foot+length;
        work=!animate?0:roof+(road?0:pace*(tower?2:1));
        done=!animate?0:work+Math.max(4,pace*(road?1:2));
        end=!animate?0:done+(rig?Math.max(10,(height/4+4)*pace/5):Math.max(4,pace/2));
        scene=animate&&(s.machines||s.safety)?Plant.design(s,p,this,path):Plant.EMPTY;
    }
    static boolean foliage(String b){
        return b.contains("leaves")||b.endsWith("_log")&&!b.startsWith("stripped")||b.contains("azalea");
    }
    static boolean detail(String b){
        return b.contains("glass")||b.contains("door")||b.contains("bars")||b.contains("fence")||b.startsWith("ladder")
            ||b.endsWith("lantern")||b.contains("trapdoor")||b.endsWith("froglight");
    }
    int cue(int x,int y,int z,String block){
        if(!animate||block.equals("cave_air"))return 0;
        int a=x-left,b=z-near;
        double u=(a+.5)/w,v=(b+.5)/d;
        double sweep=(u*.32+v*.68);
        int k=Math.floorMod(x*73+z*131,7);
        if(road){
            double t=order==null?sweep:order[b*w+a];
            if(mode==1&&(style==3||style==5)){
                double mid=crossAxis();
                t=Math.abs(x)<=arms&&Math.abs(z-mid)>arms?(z+.5)/Math.max(1,d)*.58:.42+.58*u;
            }
            t=Math.clamp(t,0d,1d);
            int base=stage+(int)(t*(foot-stage));
            if(y<=0){
                if(block.equals("water"))return Math.min(done-1,foot+(int)(t*Math.max(1,work-foot-1)));
                boolean stripe=block.equals(marking)||block.equals("yellow_concrete");
                return Math.min(roof,base+(stripe?pace:0));
            }
            if(foliage(block))return work+(int)((done-work-1)*(.6*t+.4*y/Math.max(1,top)));
            return Math.min(work,base+pace+(int)(y*pace/(double)Math.max(1,top)));
        }
        if(y<=0){
            if(block.equals("moss_block")&&green)return work+(int)(sweep*(done-work)/3);
            return stage+(int)(sweep*(foot-stage));
        }
        if(foliage(block)&&!arena){
            return Math.min(done-1,work+(int)((done-work-1)*(.48*sweep+.52*Math.min(1,y/9.))));
        }
        if(building){
            int zone=mode==2?((x>=0?1:0)+(v>.5?2:0))*pace:mode==0&&rows>1?Math.clamp(x/lot,0,rows-1)*pace:0;
            int floor=(y-1)/4,level=(y-1)%4;
            if(y>4*floors){
                return Math.min(work-1,foot+zone+floors*pace+(y-4*floors)*pace/4+(int)(sweep*pace));
            }
            // Posts and slabs lead the in-fill panels and glazing by several pours.
            boolean column=(Math.floorMod(x,5)==0||Math.floorMod(z,5)==0)&&!detail(block);
            int start=foot+floor*pace+zone;
            int delay=level==3?pace-1:column?level*pace/5:detail(block)?pace*2+level*pace/6:pace+level*pace/6;
            return Math.min(work-1,start+delay+k*pace/18);
        }
        if(arena){
            double around=(Math.atan2(v-.5,u-.5)+Math.PI)/(2*Math.PI);
            double high=y/(double)Math.max(1,top);
            double sector=(around*4)%1.0;
            if(block.contains("stairs"))return foot+(int)((roof-foot)*(.45+.28*high+.16*sector));
            if(detail(block))return Math.min(work-1,foot+(int)((work-foot)*(.58+.27*high+.14*sector)));
            return foot+(int)((roof-foot)*(.78*high+.21*sector));
        }
        if(tower){
            int base=foot+(int)((roof-foot)*(.84*(y-1)/Math.max(1,top)+.15*sweep));
            return Math.min(work-1,base+(detail(block)?pace*2:0));
        }
        // Small sites grow in work sections. Trees and finishing pieces follow installation.
        int section=(int)((roof-foot)*(.51*sweep+.41*(y-1)/Math.max(1,top)));
        return Math.min(work-1,foot+section+(detail(block)?pace:0));
    }
    double crossAxis(){return style==5?Math.max(0,near+d-1-arms):near+d/2;}
    float level(double t){
        if(!rig||t<stage||t>=end)return 0;
        if(t>done)return (float)(height*(end-t)/(end-done));
        if(t<foot)return (float)(4*(t-stage)/Math.max(1,foot-stage));
        double rise=building?(t-foot)*4.0/pace:(t-foot)*height/Math.max(1,roof-foot)*1.25;
        return (float)Math.min(height,5+rise);
    }
    String label(int t){
        if(t>=end)return "Готово";
        if(t>=done)return rig?"Разборка лесов":"Снятие ограждений";
        if(t<stage)return "Подготовка";
        if(road)return t<foot?"Укладка покрытия":t<work?"Разметка и фонари":"Завершение";
        if(t<foot)return "Основание";
        if(t>=work)return "Благоустройство";
        if(t>=roof)return building?"Крыша и фасад":"Отделка";
        if(arena)return t<foot+(roof-foot)/2?"Каркас арены":"Трибуны и навесы";
        if(building)return "Этаж "+Math.min(floors,1+(t-foot)/pace)+" из "+floors;
        return tower?"Сборка конструкции":"Монтаж оборудования";
    }
}