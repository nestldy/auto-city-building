package ru.gorod;

/** Street houses use a common party wall plane. Relief projects only into the street. */
final class Architecture {
    private static final String[] STYLES={
        "bricks smooth_quartz light_gray_stained_glass stone_bricks andesite white_concrete",
        "bricks smooth_sandstone gray_stained_glass deepslate_tiles stone_bricks stripped_dark_oak_wood",
        "white_terracotta smooth_quartz light_gray_stained_glass deepslate_tiles smooth_sandstone chiseled_sandstone",
        "bricks polished_andesite gray_stained_glass polished_deepslate tuff_bricks oxidized_copper",
        "pink_terracotta white_concrete gray_stained_glass polished_andesite polished_blackstone red_concrete",
        "smooth_sandstone bone_block light_gray_stained_glass dark_prismarine tuff_bricks oxidized_copper",
        "orange_terracotta smooth_sandstone white_stained_glass bricks stone_bricks cyan_terracotta",
        "mud_bricks smooth_quartz gray_stained_glass deepslate_tiles polished_andesite green_terracotta",
        "white_concrete smooth_quartz light_blue_stained_glass smooth_stone polished_deepslate cyan_terracotta",
        "gray_concrete white_concrete gray_stained_glass moss_block polished_blackstone lime_terracotta",
        "gray_concrete white_concrete black_stained_glass polished_andesite deepslate_tiles stripped_spruce_wood",
        "cyan_terracotta quartz_pillar cyan_stained_glass polished_deepslate polished_blackstone smooth_quartz",
        "light_gray_concrete white_concrete light_blue_stained_glass smooth_stone gray_concrete blue_terracotta",
        "bricks smooth_stone gray_stained_glass polished_deepslate polished_blackstone red_terracotta",
        "smooth_quartz white_concrete gray_stained_glass smooth_quartz polished_deepslate light_gray_concrete",
        "white_concrete smooth_sandstone cyan_stained_glass smooth_stone gray_concrete waxed_cut_copper"
    };
    private static final String[] NEW={
        "white_concrete smooth_quartz gray_stained_glass smooth_stone polished_deepslate gray_concrete",
        "smooth_quartz white_concrete light_blue_stained_glass polished_andesite gray_concrete stripped_spruce_wood",
        "white_concrete smooth_quartz light_gray_stained_glass smooth_stone gray_concrete moss_block",
        "white_terracotta smooth_quartz cyan_stained_glass smooth_stone dark_prismarine waxed_cut_copper",
        "bricks white_concrete glass smooth_stone polished_andesite red_terracotta",
        "polished_deepslate white_concrete gray_stained_glass gray_concrete black_concrete oxidized_copper",
        "smooth_sandstone smooth_quartz gray_stained_glass deepslate_tiles stone_bricks stripped_dark_oak_wood",
        "bricks cut_sandstone gray_stained_glass deepslate_tiles mud_bricks dark_oak_planks",
        "bricks smooth_quartz glass stone_bricks polished_andesite warped_planks",
        "stripped_spruce_wood smooth_quartz gray_stained_glass dark_oak_planks polished_deepslate dark_prismarine",
        "orange_terracotta smooth_sandstone light_blue_stained_glass bricks dark_prismarine pink_terracotta",
        "smooth_quartz quartz_pillar light_gray_stained_glass white_concrete polished_andesite light_gray_concrete"
    };
    static String[] palette(int id){
        if(id>=60)return NEW[id-60].split(" ");
        return STYLES[id<52?id-36:Designs.GROUPS[id-52][0]].split(" ");
    }
    static void generate(Plan p,Settings s){
        if(!s.group()){new Architecture(p,s).house(false);return;}
        int w=s.width,d=s.depth,form=s.arrangement;
        boolean back=form>=2,wings=form==1||form==2;
        int deep=Designs.houseDepth(s);
        int left=3,right=w-4,first=3+deep,last=back?d-4-deep:d-4;
        String[] a=Buildings.palette(s);p.palette(a);
        p.fill(0,0,0,w-1,0,d-1,a[12]);
        for(int x=0;x<w;x++){
            p.set(x,0,0,a[14]);p.set(x,0,d-1,a[14]);
            if(s.style==52&&Math.abs(x-w/2)>2){
                p.set(x,0,0,"cyan_stained_glass");p.set(x,0,1,"dark_prismarine");
            }
        }
        int k=form==4?Math.min(s.sections,3):s.sections;
        for(int r=0;r<(back?2:1);r++){
            int length=w-6-(k-1)*s.spacingHomes;
            for(int i=0;i<k;i++){
                int x=3+length*i/k+i*s.spacingHomes,span=length*(i+1)/k-length*i/k;
                int index=r*6+i;
                unit(p,s,index,r,span,deep,r==0?x:x+span-1,r==0?3:d-4,2*r,
                     r==0&&s.spacingHomes<3&&i==k/2&&form!=4);
            }
        }
        if(wings){
            int span=last-first+1,blocks=Designs.wingCount(s);
            int wing=Math.min(13,(w-6-17)/2);
            if(k==2)wing=Math.min(wing,(w-6-s.spacingHomes)/4-2);
            for(int i=0;i<blocks;i++){
                int z=first+span*i/blocks,len=span*(i+1)/blocks-span*i/blocks;
                unit(p,s,12+i,2+i,len,wing,left,z+len-1,3,false);
                unit(p,s,18+i,2+i,len,wing,right,z,1,false);
            }
            left+=wing;right-=wing;
        }
        // At internal corners a rear door can face the wing's party wall.
        // Keep the street door and turn that blocked rear doorway into a window.
        if(wings)for(int xx=3;xx<w-3;xx++)for(int zz:new int[]{first-1,last+1}){
            String door=p.get(xx,1,zz);
            if(!door.contains("_door[")||!door.contains("half=lower"))continue;
            int side=zz==first-1?1:-1;
            if(p.get(xx,1,zz+side).equals("air")&&p.get(xx,2,zz+side).equals("air"))continue;
            p.set(xx,1,zz,a[0]);p.set(xx,2,zz,a[2]);
        }
        // Keep a continuous walk outside the rear doors of all four facades.
        if(s.court>0)Courts.add(p,s,left+1,first+1,right-left-1,last-first-1);
        for(int z=0;z<d;z++){p.set(0,0,z,a[14]);p.set(w-1,0,z,a[14]);}
        if(s.lights)for(int z=5;z<d-3;z+=12)for(int x:new int[]{0,w-1})Garden.light(p,x,z,1);
    }
    private static void unit(Plan p,Settings s,int i,int rank,int w,int d,int x,int z,int r,boolean arch){
        Settings a=s.copy();a.seed+=i*34993+rank*72211;
        a.style=s.fronts[i]==0?Designs.defaultFace(s,i):Designs.faceId(s.fronts[i]);
        a.width=w;a.depth=d;
        a.floors=s.heights[i]!=0?s.heights[i]:Math.clamp(s.floors+(s.mix?Math.floorMod(i*2+rank+(s.seed&3),3)-1:0),1,18);
        Plan sub=new Plan();new Architecture(sub,a).house(arch);
        p.paste(sub,x,0,z,r);
        p.units.add(new Plan.Unit(i,x+Plan.rx(w/2,d/2,r),sub.maxY(),z+Plan.rz(w/2,d/2,r)));
    }

    private final Plan p;
    private final Settings s;
    private final int w,d,h,m,id,top;
    private final boolean modern;
    private final String wall,trim,glass,roof,base,accent,lamp,rail;
    private final String[] a;
    private static final String SLAB="smooth_quartz_slab[type=top]",CAP="smooth_quartz_slab",IRON="iron_bars";
    Architecture(Plan plan,Settings settings){
        p=plan;s=settings;w=s.width;d=s.depth;h=s.floors;m=w/2;top=h*4;id=s.style;modern=id>=44&&(id<66||id==69||id==71);
        a=Buildings.palette(s);p.palette(a);
        wall=a[0];trim=a[1];glass=a[2];roof=a[3];base=a[4];accent=a[5];lamp=s.lights?"sea_lantern":trim;
        rail=switch(s.rail){case 1->IRON;case 2->"glass_pane";case 3->"dark_oak_fence";default->modern?"light_blue_stained_glass_pane":id==36?accent:IRON;};
    }
    private void house(boolean arch){
        p.note(Catalog.HOMES[id].name());
        p.fill(0,0,0,w-1,0,d-1,base);
        for(int f=0;f<h;f++){
            int y=f*4;
            p.fill(0,y+4,0,w-1,y+4,d-1,f==h-1?roof:modern?trim:"smooth_stone");
            for(int x=0;x<w;x++){
                panel(x,y,0,x,w,f);panel(x,y,d-1,x,w,f);
            }
            for(int z=1;z<d-1;z++)for(int x:new int[]{0,w-1})panel(x,y,z,z,d,f);
            if(id>=60)collection(f,y);else if(modern)tower(f,y);else classic(f,y);
            if(s.lights)for(int x=3;x<w-2;x+=6)for(int z=3;z<d-2;z+=6)p.set(x,y+4,z,lamp);
        }
        courtyardFace();
        crown();
        if(arch){
            p.fill(m-1,1,-2,m+1,3,d-1,"air");
            for(int i:new int[]{-2,2}){
                p.fill(m+i,1,0,m+i,3,d-1,base);
                p.fill(m+i,1,-1,m+i,3,-1,trim);
                p.set(m+i/2,3,-1,"smooth_quartz_stairs[half=top,facing="+(i<0?"west":"east")+"]");
                p.set(m+i,1,d/2,"air");p.set(m+i,2,d/2,"air");
            }
            for(int z=1;z<d;z+=4)p.set(m,4,z,lamp);
            p.note("Сквозная арка");
        }else{
            entrance(m);
            if(id==36&&w>=25){entrance(m/2);entrance(m+m/2);}
            door(m,d-1,"south");
        }
        if(h>1&&!Stairwell.build(p,s,arch?m-6:m,d/2+2,h)){
            int stair=arch?1:w-3;
            p.fill(stair,1,d-1,stair,top-1,d-1,wall);
            p.fill(stair,1,d-2,stair,top-1,d-2,"ladder[facing=north]");
            p.fill(stair,1,d-3,stair,2,d-3,"air");
        }
        Rooms.home(p,s);
    }
    private void collection(int f,int y){
        int bay=Math.max(4,Math.min(7,w/5));
        for(int x=0;x<w;x++){
            int t=Math.min(x,w-1-x),u=Math.abs(x-m);
            boolean end=x==0||x==w-1;
            if(id>=66&&id<=68||id==70){
                String pier=id==68?new String[]{wall,"yellow_terracotta","blue_terracotta","bricks","mud_bricks"}[Math.floorMod(x/6+s.seed,5)]:wall;
                boolean frame=id==68?x%6==0||end:t%4==0;
                if(id==68||id==70){
                    p.fill(x,y+1,0,x,y+4,0,pier);
                    if(!frame)p.fill(x,y+(f==0?1:2),0,x,y+3,0,glass);
                    if(frame)p.fill(x,y+1,-1,x,y+4,-1,trim);
                    if(id==68&&x%6==3&&f==h-1)p.fill(x-2,y+5,0,Math.min(w-1,x+2),y+5,0,pier);
                }
                if(id==66||id==67){
                    if(frame&&s.frame!=1){
                        p.fill(x,y+1,-1,x,y+4,-1,trim);
                        p.set(x,y+3,-2,"smooth_quartz_stairs[half=top,facing=south]");
                        p.set(x,y+4,-2,trim);
                    }else if(!frame){
                        p.fill(x,y+(f==0?1:2),0,x,y+3,0,glass);
                        if(f>0)p.set(x,y+1,-1,trim);
                        if(t%4==2)p.set(x,y+3,-1,id==67?"chiseled_sandstone":CAP);
                    }
                    if(s.cornice!=1)p.set(x,y+4,-1,id==66?trim:"cut_sandstone");
                }
                if(f==0&&u>2&&!frame&&s.ground!=2){
                    String cloth=id==70?"orange_wool":id==68?accent:"dark_prismarine";
                    p.fill(x,3,-2,x,3,-1,x%2==0?cloth:"white_wool");
                    if(s.detail>0&&x%4==1)p.set(x,1,-1,Garden.FLOWER);
                }else if(f>0&&!frame&&balcony(f)&&(id==66||id==70||f%2==1)){
                    p.fill(x,y,-2,x,y,-1,a[11]);
                    p.set(x,y+1,-2,id==70&&x%3==0?Garden.FLOWER:rail);
                }
                continue;
            }
            boolean spine=switch(id){
                case 60->u<=1;
                case 62->t%10==0||t==1;
                case 63->t%4==0;
                case 64->t%9<2;
                case 65->u==1||end;
                case 69->x%7==0;
                case 71->t%3==0;
                default->false;
            };
            if(f==0&&u>2){
                p.fill(x,1,0,x,3,0,t%5==0?base:glass);
                if(t%5==0)p.fill(x,1,-1,x,4,-1,base);
                if(s.cornice!=1)p.set(x,4,-1,trim);
            }
            if(f>0&&spine&&s.frame!=1){
                String mat=switch(id){case 60,65->base;case 63->accent;case 64->wall;default->trim;};
                p.fill(x,y+1,-1,x,y+4,-1,mat);
                if(id==64&&t%9==1)p.fill(x,y+1,-2,x,y+4,-2,trim);
                if(id==71&&f>h*2/3)p.fill(x,y+1,0,x,y+4,0,wall);
            }
            boolean balcony=balcony(f)&&f>0&&!spine&&switch(id){
                case 60,61,63,69->true;
                case 62->t%10<7;
                case 64->t%9>4;
                case 65->t%7<5;
                case 71->false;
                default->x%bay!=0;
            };
            if(balcony){
                p.fill(x,y,-2,x,y,-1,id==61&&f%3!=0?accent:a[11]);
                p.set(x,y+1,-2,id==69||id==62&&(x+f)%4==0?Garden.BUSH:rail);
                if(t==0||id==64&&t%9==5)p.set(x,y+1,-1,rail);
                if(x%4==2&&t>0){
                    p.set(x,y+1,0,"dark_oak_door[facing=north,half=lower]");
                    p.set(x,y+2,0,"dark_oak_door[facing=north,half=upper]");
                }
                if(id==62&&f%3==0||id==65)p.set(x,y+4,-2,trim);
                if(s.detail>0&&(x+f*7)%13==0)p.set(x,y+1,-1,Garden.FLOWER);
            }
            if(f>0&&id==71){
                if(f<h/2)p.set(x,y+1,0,(x+f)%3==0?trim:glass);
                if(f>=h-3||f==h*2/3)p.set(x,y+4,-1,s.lights&&x%3==1?lamp:trim);
            }
            if(id==69&&f==h-1){
                p.fill(x,top,-2,x,top,-1,accent);
                if(x%5==0)p.fill(x,top+1,-1,x,top+3,-1,"spruce_fence");
                p.fill(x,top+4,-1,x,top+4,2,x%2==0?"spruce_slab":"air");
            }
        }
        if((id==60||id==61||id==69)&&f>0&&balcony(f)){
            for(int side:new int[]{0,w-1})for(int z=1;z<d-2;z++){
                int inner=side==0?1:w-2;
                p.set(side,y,z,id==61?accent:trim);p.set(side,y+1,z,rail);
                p.fill(side,y+2,z,side,y+3,z,"air");
                p.fill(inner,y+1,z,inner,y+3,z,z%5==0?wall:glass);
            }
        }
    }
    private void panel(int x,int y,int z,int t,int width,int f){
        boolean corner=t==0||t==width-1;
        int period=s.pitch!=0?2+s.pitch:s.windows==1?3:s.windows==2?5:modern?5:4;
        boolean pier=corner||Math.min(t,width-1-t)%period==0;
        String post=corner?(s.corners==1||s.frame==1?wall:s.corners==3?accent:a[6]):wall;
        if(!corner&&s.windows==1&&t%3!=1)pier=true;
        boolean lobby=f==0&&(s.ground==1||s.ground==0&&id!=36&&id!=41);
        for(int v=1;v<=3;v++)p.set(x,y+v,z,pier?post:v==1&&!modern&&!lobby&&s.windows!=3?wall:glass);
        if(!modern&&!corner&&s.detail>0&&id!=36&&t%4==0)p.set(x,y+3,z,accent);
        if(!modern)p.set(x,y+4,z,corner||id==38?trim:wall);
        if(modern&&id==49&&Math.abs(t-width/2)<2)p.fill(x,y+1,z,x,y+4,z,glass);
        if(corner&&modern&&(id==44||id==48)&&s.frame==0)p.fill(x,y+1,z,x,y+3,z,glass);
        if(corner&&s.corners>=2&&z==0)p.fill(x,y+1,-1,x,y+4,-1,post);
        if(t==0||t==width-1)return;
        if(z==0&&s.detail>0&&s.frame!=1&&(s.frame==2&&pier||s.frame==3&&t==1))
            p.fill(x,y+1,-1,x,y+4,-1,a[6]);
    }
    private void classic(int f,int y){
        boolean shop=f==0&&(s.ground==1||s.ground==0&&id!=36&&id!=41);
        int period=id==36?5:4;
        for(int x=0;x<w;x++){
            int t=Math.min(x,w-1-x);
            boolean post=t%period==0;
            if(id==36){
                if(t==0||t%10==0)p.fill(x,y+1,0,x,y+4,0,s.design==1?base:wall);
                if(f>0&&balcony(f)&&t%10>=2&&t%10<=5){
                    p.set(x,y,-1,trim);p.set(x,y+1,-1,rail);
                    if(t%10==3)p.set(x,y+1,0,glass);
                    if(t%10==5&&s.design==3)p.fill(x,y+2,-1,x,y+3,-1,glass);
                }
                if(t%10==8&&f%2==0&&s.detail>0)p.set(x,y+1,-1,"light_gray_concrete");
                continue;
            }
            if(post){
                String pier=id==38?"quartz_pillar":id==41?accent:id==39?base:trim;
                if(s.frame!=1&&(t==0||id==38||id==40||shop||id==39)){
                    p.fill(x,y+1,-1,x,y+3,-1,pier);
                    p.set(x,y+1,-1,shop?base:trim);p.set(x,y+3,-1,trim);
                }
            }else if(shop){
                p.set(x,y+3,-1,t%2==0?trim:accent);
                p.set(x,y+3,-2,t%2==0?"white_concrete":id==40?"red_concrete":"green_terracotta");
            }else if(s.detail>0){
                p.set(x,y+1,-1,SLAB);
                if(s.cornice!=1)p.set(x,y+4,-1,t%4==2&&id!=40?trim:CAP);
                if((id==37||id==41)&&t%4==1)p.fill(x,y+2,0,x,y+3,0,accent);
                if((id==42||id==38)&&t%4!=2)p.set(x,y+3,-1,"smooth_quartz_stairs[half=top,facing="+(x<m?"west":"east")+"]");
                if(t%4==2&&(f+x+s.seed)%3==0)p.set(x,y+2,-1,Garden.FLOWER);
            }
            if(f>0&&balcony(f)&&(id==39&&t<5||id==40||id==42&&t%4!=0||id==38&&f==1||id==41&&t<=3)){
                p.fill(x,y,-2,x,y,-1,id==39?accent:a[11]);
                p.set(x,y+1,-2,rail);
                if(t==0)p.set(x,y+1,-1,rail);
                if(s.detail>0&&id!=39&&t%5==1)p.set(x,y+1,-2,Garden.BUSH);
                if(id==39&&t==2){
                    p.fill(x,y+1,-1,x,y+3,-1,"ladder[facing=north]");
                    p.fill(x,y+1,0,x,y+3,0,accent);
                }
            }
        }
        if(id==39&&f>0&&balcony(f)&&w>=9){
            // Alternating iron flights link the landings along the cast-iron frontage.
            for(int t=0;t<4;t++){
                int x=(f%2==0?1+t:4-t);
                p.set(x,y+t,-2,"waxed_oxidized_cut_copper_stairs[facing="+(f%2==0?"east":"west")+"]");
                p.set(x,y+t+1,-2,IRON);
            }
        }
        if(id==40&&s.signs&&f<4){
            p.fill(1,y+1,-2,1,y+4,-2,accent);p.set(1,y+2,-2,lamp);
            p.set(1,y+3,-2,"white_concrete");p.set(1,y+3,-1,base);
        }
        if(id==41&&f>0){
            p.fill(m-1,y+1,-1,m+1,y+3,-1,glass);
            p.fill(m-2,y+4,-1,m+2,y+4,-1,accent);
            for(int x:new int[]{m-2,m+2})p.fill(x,y+1,-1,x,y+3,-1,trim);
        }
    }
    private boolean balcony(int f){return s.balconies&&f%Math.max(1,s.balconyStep)==0;}
    private void tower(int f,int y){
        for(int x=0;x<w;x++){
            int t=Math.min(x,w-1-x);
            boolean fin=switch(id){
                case 45->x%6==0;
                case 46->t<2||Math.abs(x-m)<2;
                case 47->t%4==0;
                case 49->t%5==0||t==1;
                case 50->x%3==0;
                case 51->t==0||t%7==0;
                default->t%9==0&&t>1;
            };
            boolean pod=id==45&&((x/6+f)%3==0);
            boolean deck=balcony(f)&&(id==44||id==46&&t>=2||id==48&&f%3!=0||id==51||pod);
            int reach=id==44&&t<2?1:2;
            if(fin&&s.frame!=1){
                p.fill(x,y+1,-1,x,y+4,-1,id==49?wall:id==46?base:id==45||id==51?accent:trim);
                if(id==47&&f%4==3)p.set(x,y+4,-1,lamp);
            }
            if(f>0&&deck){
                p.fill(x,y,-reach,x,y,-1,pod?accent:a[11]);
                p.set(x,y+1,-reach,rail);
                if(t==0||pod&&x%6==0)p.set(x,y+1,-1,rail);
                if(pod){
                    p.set(x,y+1,-2,x%3==1?Garden.FLOWER:Garden.BUSH);
                    p.set(x,y+4,-2,accent);
                    if(x%6==0||x%6==5)p.fill(x,y+1,-2,x,y+3,-2,accent);
                }else if(s.detail>0&&Math.floorMod(x+f+s.seed,9)==0)p.set(x,y+1,-1,Garden.BUSH);
            }else if((id==48&&f%3==0||id==46&&f%4==0||id==50||id==51&&f>=h-2)&&s.cornice!=1){
                p.set(x,y+4,-1,id==51?accent:a[10]);
            }
            if(id==50&&t%3==2&&f>0)p.set(x,y+1,0,wall);
            if(id==49&&Math.abs(x-m)<2)p.fill(x,y+1,-1,x,y+3,-1,glass);
            if(f==0&&s.ground==2&&x%4==0)p.fill(x,1,-2,x,4,-2,"quartz_pillar");
            if(f==0&&s.ground==3&&Math.abs(x-m)>2)p.set(x,1,-2,Garden.FLOWER);
        }
        if((id==44||id==48)&&balcony(f)&&f>0&&s.terrace!=1){
            // Recess the side glazing one block so the terraces wrap both corners
            // without projecting into the next house.
            for(int x:new int[]{0,w-1})for(int z=1;z<d-2;z++){
                int inner=x==0?1:w-2;
                p.set(x,y,z,trim);p.set(x,y+1,z,rail);p.fill(x,y+2,z,x,y+3,z,"air");
                p.fill(inner,y+1,z,inner,y+3,z,z%5==0?accent:glass);
            }
        }
    }
    private void courtyardFace(){
        if(s.detail>0)for(int f=0;f<h;f++){
            int y=f*4;
            if(id==36&&w>15)for(int c:new int[]{m,m/2,m+m/2}){
                if(c!=m&&w<25)continue;
                p.fill(c,y+1,0,c,y+4,0,f%2==0?trim:base);
                if(f>0)p.fill(c,y+1,0,c,y+2,0,glass);
                if(f>0&&s.lights&&s.detail==2)p.set(c,y+3,0,lamp);
            }
            // Recess balcony bays on the courtyard side. The outer wall stays inside the lot.
            for(int x=1;x<w-1;x++){
                int u=Math.min(x,w-1-x);
                if(f>0&&x<w-4&&u>1&&balcony(f)&&(modern&&id!=50||id==36||id==40)){
                    boolean bay=id==45?(f+x/5)%2==0:id==36?x%9<4:x%7<5;
                    if(bay){
                        p.fill(x,y+1,d-2,x,y+3,d-2,x%5==1?wall:glass);
                        p.set(x,y,d-1,id==45?accent:trim);
                        p.set(x,y+1,d-1,(x+f)%8==0?Garden.BUSH:rail);
                        p.fill(x,y+2,d-1,x,y+3,d-1,"air");
                    }
                }else if(!modern&&id!=36&&x%4==1){
                    p.fill(x,y+1,d-1,x,y+3,d-1,id==39?base:trim);
                    p.set(x,y+4,d-1,accent);
                }
            }
            if(modern&&f>0&&id!=44&&id!=48&&id!=60&&id!=61&&id!=69)for(int side:new int[]{0,w-1}){
                for(int z=2;z<d-2;z++){
                    int t=Math.min(z,d-1-z);
                    boolean fin=id==47?t%4==0:id==50?t%3==0:t%6==0;
                    if(fin)p.fill(side,y+1,z,side,y+4,z,id==45||id==51?accent:id==49?wall:trim);
                    if(id==46&&f%4==0)p.set(side,y+4,z,base);
                    if(id==49&&Math.abs(z-d/2)<2)p.fill(side,y+1,z,side,y+4,z,glass);
                    if(id==45&&((z/6+f)%3)==1&&t>2&&s.balconies){
                        int in=side==0?1:w-2;
                        p.fill(in,y+1,z,in,y+3,z,glass);
                        p.set(side,y,z,accent);p.set(side,y+1,z,z%2==0?Garden.FLOWER:Garden.BUSH);
                        p.fill(side,y+2,z,side,y+3,z,z%6==0?accent:"air");
                    }
                }
            }
            if(modern&&balcony(f)&&f>0&&s.terrace!=0){
                for(int x=1;x<w-1;x++){
                    if(s.terrace==1&&x%4==1)p.set(x,y+1,-1,Garden.BUSH);
                    if(s.terrace==2)p.set(x,y+1,-2,"light_blue_stained_glass_pane");
                    if(s.terrace==3&&x%5==2)p.set(x,y,-1,lamp);
                    if(s.terrace<=2)p.fill(x,y,-2,x,y,-1,a[11]);
                }
            }
            if(id==44&&s.balconies&&w>=13&&f>0){
                for(int x:new int[]{0,w-1}){
                    int sign=x==0?1:-1;
                    p.fill(x,y+1,0,x,y+3,0,"air");
                    p.set(x,y+1,0,rail);
                    p.fill(x+sign,y+1,1,x+sign,y+3,1,glass);
                    p.set(x,y,-1,"air");p.set(x,y+1,-1,"air");
                    p.set(x+sign,y+1,-1,rail);
                }
            }
        }
        if(s.mural>1)for(int side:new int[]{0,w-1})for(int z=1;z<d-1;z++)for(int y=1;y<=top;y++)
            p.set(side,y,z,Buildings.paint(z,d,y,h,s.mural,a,wall,s.seed));
    }
    private void entrance(int x){
        p.fill(x-1,1,-2,x+1,2,-1,"air");
        door(x,0,"north");
        if(s.porch==1)return;
        for(int u=-1;u<=1;u++){
            p.fill(x+u,0,-2,x+u,0,-1,a[12]);
            p.fill(x+u,3,-2,x+u,3,-1,s.porch==2?glass:trim);
            if(u!=0)p.fill(x+u,1,-1,x+u,2,-1,s.porch==3?base:glass);
        }
        p.set(x,3,-1,lamp);
    }
    private void door(int x,int z,String dir){
        p.set(x,1,z,"dark_oak_door[facing="+dir+",half=lower]");
        p.set(x,2,z,"dark_oak_door[facing="+dir+",half=upper]");
        p.set(x,3,z,glass);
    }
    private void crown(){
        int y=top;
        for(int x=0;x<w;x++){
            p.set(x,y+1,0,trim);p.set(x,y+1,d-1,trim);
            if(s.cornice!=1){
                p.set(x,y,-1,a[10]);
                p.set(x,y+1,-1,s.cornice==3||id==38||id==43?trim:CAP);
                if(x%2==0&&!modern&&s.detail>0&&id!=36&&id!=40)p.set(x,y+1,-2,"smooth_quartz_stairs[half=top,facing=south]");
            }
        }
        for(int x:new int[]{0,w-1})p.fill(x,y+1,1,x,y+1,d-2,trim);
        boolean gable=s.roof==0&&(id==37||id==41);
        boolean pitched=s.roof==2||s.roof==0&&(id==38||id==42||id==43||id==66||id==67||id==70);
        if(id==67&&s.roof==0){
            for(int x:new int[]{2,w-3}){
                p.fill(x-1,y+1,0,x+1,y+4,3,wall);
                p.fill(x-1,y+4,-1,x+1,y+4,3,trim);p.set(x,y+3,-1,lamp);
                for(int k=0;k<3;k++)p.fill(x-2+k,y+5+k*2,-1+k,x+2-k,y+6+k*2,3-k,roof);
                p.set(x,y+11,1,"lightning_rod");
            }
            p.fill(m-2,y+1,-1,m+2,y+5,-1,base);
            p.fill(m-1,y+2,-2,m+1,y+4,-2,lamp);
            p.set(m,y+3,-2,accent);p.set(m,y+4,-2,accent);p.set(m-1,y+3,-2,accent);
        }
        if(gable){
            int rise=Math.min(9,m+(id==41?2:0));
            for(int i=1;i<=rise;i++){
                int inset=Math.min((w-1)/2,(int)((long)i*(w-1)/(2*rise)));
                if(id==37)inset=inset/2*2;
                int right=w-1-inset;
                p.fill(inset,y+i,0,right,y+i,d-1,roof);
                p.fill(inset,y+i,0,right,y+i,0,wall);
                for(int x:new int[]{inset,right})p.set(x,y+i,-1,trim);
                if(i%3!=1&&inset<m-1)p.set(m,y+i,0,glass);
            }
            p.fill(m-1,y+rise+1,-1,m+1,y+rise+1,0,trim);
            p.fill(m,y+rise+2,-2,m,y+rise+2,1,accent);
            if(id==41)p.fill(m,y+rise+3,0,m,y+rise+4,0,"lightning_rod");
        }else if(pitched){
            int rise=Math.min((d-1)/2,3+s.pitch);
            for(int i=1;i<=rise;i++)p.fill(0,y+i,i,w-1,y+i,d-1-i,roof);
            for(int x=2;x<w-1;x+=4){
                p.fill(x-1,y+1,0,x+1,y+3,2,trim);
                p.fill(x,y+1,0,x,y+2,0,glass);
                p.set(x,y+4,1,accent);p.set(x,y+3,-1,CAP);
            }
            p.fill(1,y+1,d-4,2,y+rise+1,d-3,wall);
            p.fill(1,y+rise+2,d-4,2,y+rise+2,d-3,base);
        }else{
            int inset=Math.min(3,(Math.min(w,d)-3)/2);
            int levels=id==51?2:modern?1:0;
            if(levels!=0){
                int left=inset,right=w-1-inset,back=d-1-inset;
                for(int t=0;t<levels;t++){
                    int b=y+1+t*4;
                    for(int x=left;x<=right;x++)for(int z=inset;z<=back;z++){
                        if(x==left||x==right||z==inset||z==back)
                            p.fill(x,b,z,x,b+2,z,(x+z)%4==0?accent:glass);
                        p.set(x,b+3,z,id==51?accent:trim);
                    }
                }
            }else{
                p.fill(m-1,y+1,d/2,m+1,y+2,d/2+2,base);
                p.fill(m-1,y+3,d/2,m+1,y+3,d/2+2,"smooth_stone_slab");
                if(s.attic==0&&s.detail>0&&w>=11)for(int x=1;x<m-2;x+=3){
                    p.fill(x,y+1,2,x+1,y+1,3,"polished_andesite");
                    p.set(x,y+2,2,"iron_trapdoor");
                }
            }
            if(id==47){
                for(int x=0;x<w;x+=4)p.fill(x,y+1,-1,x,y+7,-1,trim);
                p.fill(0,y+7,-1,w-1,y+7,1,trim);p.fill(0,y+6,0,w-1,y+6,0,lamp);
            }
            if(s.attic==1){
                int up=y+levels*4+1;
                for(int x=inset;x<w-inset;x++)if(x%4!=0)
                    for(int z=inset;z<d-inset;z+=3)if(p.get(x,up,z).equals("air"))p.set(x,up,z,"blue_stained_glass");
            }else if(s.attic==2){
                int up=y+levels*4+1;
                for(int x=inset;x<w-inset-1;x+=4){
                    p.fill(x,up,d/2,x+1,up,d/2+1,base);
                    p.fill(x,up+1,d/2,x+1,up+1,d/2+1,"iron_trapdoor");
                }
            }else if(s.attic==3){
                int up=y+levels*4+1;
                for(int x:new int[]{m-2,m+2})for(int z:new int[]{d/2-2,d/2+2})
                    p.fill(x,up,z,x,up+2,z,"dark_oak_fence");
                for(int z=d/2-2;z<=d/2+2;z+=2)p.fill(m-2,up+3,z,m+2,up+3,z,"spruce_slab");
                for(int x:new int[]{m-2,m+2})p.fill(x,up+3,d/2-2,x,up+3,d/2+2,accent);
            }
            if(s.roof==4||id==45||id==51||s.terrace==1){
                for(int x=1;x<w-1;x++)for(int z:new int[]{1,d-2}){
                    p.set(x,y+1,z,(x%5==1)?Garden.FLOWER:Garden.BUSH);
                    if(s.lights&&x%5==0)p.set(x,y+1,z,lamp);
                }
            }
            if(s.roof==3){
                int q=y+Math.max(3,levels*4);
                p.fill(m,q,d/2,m,q+3,d/2,accent);
                p.fill(m,q+4,d/2,m,q+8,d/2,IRON);
                p.set(m,q+9,d/2,lamp);
            }
        }
    }
}
