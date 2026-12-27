package ru.gorod;

/** Approaches and the opposite abutment share the ground level. The grade
 * never exceeds one block per step, including the ascending vanilla rails. */
final class Bridges {
    static void make(Plan p,Settings s){
        int kind=s.variant,len=s.length,half=Transport.width(s)/2;
        boolean highway=kind<2,rail=s.byRail(),wood=kind==5;
        int rise=Math.min(s.deckHeight,(len-8)/2);
        int ramp=Math.min((len-8)/2,rise*2);
        int far=len-1-ramp, run=far-ramp,count=Math.max(1,(int)Math.round((double)run/s.span));
        var m=Buildings.palette(s);p.palette(m);
        String stone=wood?"stripped_spruce_log":kind==1?"bricks":"stone_bricks";
        String post=wood?"spruce_fence":kind==3?"red_concrete":"polished_andesite";
        String beam=kind==3?"red_concrete":wood?"spruce_planks":"smooth_stone";
        int reach=(s.tracks-1)*3;
        for(int z=0;z<len;z++){
            int t=Math.min(z,len-1-z),y=Math.min(rise,t*rise/ramp);
            int next=Math.min(rise,(t+1)*rise/ramp);
            boolean sloped=next>y;
            int local=z-ramp,part=(int)Math.round(local*count/(double)run);
            int delta=Math.abs(local-(int)Math.round(part*run/(double)count));
            double fraction=Math.min(1,2.0*delta*count/run);
            boolean pier=z>=ramp&&z<=far&&delta==0;
            if(pier)p.note("Опоры");
            for(int x=-half;x<=half;x++){
                int a=Math.abs(x);
                String tile=m[12];
                if(highway&&a<=s.lanes*2)tile=a==s.lanes*2?m[15]:a==0&&s.lanes%2==0?"yellow_concrete":
                    (s.lanes*2-a)%4==0&&z%6<3?m[15]:m[13];
                if(rail&&a<=reach+2)tile=z%2==0?"dark_oak_planks":"cobblestone";
                if(a==half)tile=beam;
                p.set(x,y,z,tile);
                if(y>0)p.set(x,y-1,z,beam);
                if(t<ramp&&y>1&&(a==half||t%4==0))p.fill(x,0,z,x,y-2,z,stone);
                if(rail&&a<=reach&&(x+reach)%6==0)
                    p.set(x,y+1,z,"rail[shape="+(sloped?z<ramp?"ascending_south":"ascending_north":"north_south")+"]");
                if(t>=ramp&&(kind==0||kind==2)){
                    int arch=(int)Math.round((rise-2)*(1-Math.sqrt(Math.max(0,1-Math.pow(1-fraction,2)))));
                    if(arch>=1)p.fill(x,rise-1-arch,z,x,rise-2,z,stone);
                }
                if(pier&&(a>=half-1||a==0&&half>5)){
                    p.fill(x,0,z,x,rise-1,z,stone);
                    p.set(x,0,z,beam);
                }
                if(a<half)continue;
                p.set(x,y+1,z,wood?"spruce_fence[north=true,south=true]":"iron_bars[north=true,south=true]");
                if(t%6==0){
                    p.set(x,y+1,z,post);
                    p.set(x,y+2,z,s.fixtures&&t%12==0?"sea_lantern":wood?"spruce_slab":"stone_brick_slab");
                }
                if(kind==1||kind==4){
                    int tower=kind==1?13:8;
                    int cable=t<ramp?Math.max(y+2,(int)Math.round((rise+tower)*(double)t/ramp)):
                        rise+3+(int)Math.round((tower-3)*Math.pow(2.0*(z-ramp)/run-1,2));
                    if(z%3==0&&cable>y+2)p.fill(x,y+2,z,x,cable-1,z,"iron_bars");
                    p.set(x,cable,z,"smooth_quartz");
                    if(z+1<len){
                        int nt=Math.min(z+1,len-2-z);
                        int top=nt<ramp?Math.max(Math.min(rise,nt*rise/ramp)+2,(int)Math.round((rise+tower)*(double)nt/ramp)):
                            rise+3+(int)Math.round((tower-3)*Math.pow(2.0*(z+1-ramp)/run-1,2));
                        if(Math.abs(cable-top)>1)p.fill(x,cable,z,x,top,z,"smooth_quartz");
                    }
                }
                if(kind==3&&t>=ramp){
                    p.set(x,rise+7,z,beam);
                    int k=local%10;
                    p.set(x,rise+2+Math.min(k,10-k),z,beam);
                    if(k==0||z==far){
                        p.fill(x,rise+1,z,x,rise+7,z,beam);
                        p.fill(-half,rise+7,z,half,rise+7,z,beam);
                    }
                }
            }
        }
        if(kind==1||kind==4)for(int z:new int[]{ramp,far}){
            int top=rise+(kind==1?13:8);
            for(int side:new int[]{-1,1}){
                int x=half*side;
                p.fill(x,rise+1,z-1,x,top+1,z+1,stone);
                p.fill(x,top-1,z-1,x,top,z+1,"chiseled_stone_bricks");
                if(s.fixtures)p.set(x,top+2,z,"sea_lantern");
                p.set(x,top+(s.fixtures?3:2),z,"stone_brick_slab");
            }
            if(kind==1){
                p.fill(-half+1,top-3,z,half-1,top-2,z,"bricks");
                for(int side:new int[]{-1,1})for(int i=1;i<=2;i++)
                    p.set(side*(half-i),top-6+i,z,"stone_bricks");
            }
            p.note("Пилоны",2);
        }
        p.note("Пролёты",count);
    }
}
