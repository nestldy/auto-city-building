package ru.gorod;

public final class Settings implements Cloneable {
    public int mode = 0, style = 0, shape = 0, floors = 9, width = 29, depth = 19, seed = 3257, roof = 0, mural = 0;
    public boolean balconies = true, lights = true;
    public String[] materials = new String[16];
    public int speed=0, rowCount=1, gap=7, pitch=0, windows=0, frame=0, cornice=0, rail=0, porch=0, corners=0;
    public boolean scaffold=true,machines=true,safety=true;
    public int clearance=1;
    public int sidewalk=3, lamp=1, spacing=14, tree=1, planting=14, grass=0, divider=0, radius=18;
    public boolean fixtures=true;
    public int[] route=new int[0];
    // Land uses, streetscape, architecture and saved drawing options.
    public int treeHeight,treeSpan;
    public int nature,bridgeStyle,loop,roomSeed;
    public boolean replace=true,approaches=true,autoProfile=true,bufferStops=true,stairs=true,woodland=false;
    // The packet contains only recipe data. The history stores the actual blocks of a painted forest.
    transient int[] forestSites=new int[0];
    public int forestMix=7,forestMin=75,forestMax=115,forestMargin=2;
    public boolean crossing(){return mode==1&&network==2&&variant==3;}
    public boolean footbridge(){return bridge()&&variant>=4;}
    public int crossingRadius(){return 2*lanes+(divider!=0&&lanes%2==0?1:0);}
    public int crossingHalf(){return crossingRadius()+walk;}
    public int crossingLength(){return Math.max(26,2*crossingHalf()+7);}
    public boolean closed(){return mode==1&&network==0&&bend==4&&loop>0;}
    public boolean motorBridge(){return bridge()&&variant<2;}
    public int stripePhase,lampPhase=5;
    public int phaseDirection=1;
    public int design, court, courtDepth=19, arrangement, sections=4, spacingHomes;
    static final int SLOTS=24; // six persistent indices on each side of the block
    public int[] fronts=new int[SLOTS],heights=new int[SLOTS];
    public boolean group(){return mode==0&&Designs.groupId(style);}
    public int service=0,space=0,theme=0,ground=0,attic=0,terrace=0,balconyStep=0;
    public int paving=0,pathWidth=3,pattern=0,layout=0,amenity=0,density=2;
    public int[] edits=new int[0];
    public boolean cars=true;
    public int paveGap=8;
    public int detail=1,clearX=0,clearZ=0;
    public boolean separate=false;
    public int gx(){return clearX;}
    public int gz(){return separate?clearZ:clearX;}
    public int setbackX(){return gx()==0?4:Math.clamp(gx(),4,16);}
    public int setbackZ(){return Math.max(hasYards()?11:4,Math.clamp(gz(),4,16));}
    public int growX(){return Math.max(0,setbackX()-5);}
    public int growZ(){return Math.max(0,setbackZ()-(hasYards()?11:5));}
    public boolean lots(){
        return mode==4&&(space>=6&&space<=23||space>=36&&space<=42);
    }
    public boolean oneAxis(){return mode==4&&(space==20||space==42);}
    public boolean repeatGrid(){return mode==4&&(space==14||space==15||space==19||space==23||space==36||space==38);}
    public boolean towers(){return mode==0&&(shape==3||shape==5||shape==0&&style==30);}
    public int maxTowerGap(){return Math.min(20,shape==5?width<23?width-12:(width-18)/2:width-12);}
    public int towerGap(){return Math.max(2,Math.min(maxTowerGap(),clearX==0?Math.max(3,Math.min(width/7,6)):clearX));}
    public boolean arena(){return mode==4&&(space>=24&&space<=27||space==44);}
    public int[] plots={0,0,0,0};
    public int[] services=new int[4],frontVariants=new int[4],yards=new int[4];
    int yard(int k){return yards[k]==0?court:yards[k]-1;}
    boolean hasYards(){
        if(mode==2)for(int i=0;i<4;i++)if(plots[i]==0&&yard(i)>0)return true;
        return false;
    }
    public boolean interior=true,signs=true,canopy=true,benches=true,beds=true,edge=true;
    public boolean repeated=false,curves=false;
    public boolean openSpace(){return mode==4;}
    public boolean ribbon(){return mode==4&&space<6;}
    public boolean building(){return mode!=4&&mode!=1&&mode!=5;}
    public boolean path(){return mode==1&&bend==4||ribbon()&&curves;}
    public int minWidth(){
        if(group())return 47;
        if(mode!=4)return mode==3?21:15;
        if(space<24)return space==0?1:ribbon()?7:13;
        return switch(space){case 24,25,26,44->43;case 27,31->31;case 36,38,43->15;case 37->35;default->23;};
    }
    public int minDepth(){
        if(group())return 43;
        if(mode!=4)return mode==3?17:13;
        if(space<24)return ribbon()?4:13;
        return switch(space){case 24,25,26,44->55;case 27,37->31;case 30,31,36,38,43->15;default->23;};
    }
    // Networks share the road editor and the same control point coordinates.
    public int network, variant, tracks=2, waterWidth=13, waterDepth=5, deckHeight=5, span=18;
    public boolean special(){return mode==1&&network!=0;}
    public boolean river(){return mode==1&&network==4;}
    public boolean bridge(){return mode==1&&network==3;}
    public boolean byRail(){return special()&&(network<=2||bridge()&&(variant==2||variant==3));}
    public Settings(){java.util.Arrays.fill(materials,"");}
    public int lanes = 2, walk = 4, length = 36, bend = 0, marking = 0;
    public boolean trees = true, crosswalk = true, mix = true;

    public Settings copy() {
        try {
            Settings s = (Settings) super.clone();
            s.forestSites=forestSites.clone();s.services=services.clone();s.frontVariants=frontVariants.clone();s.yards=yards.clone();
            s.fronts=fronts.clone();s.heights=heights.clone();s.edits=edits.clone();s.materials = materials.clone();s.route=route.clone();s.plots=plots.clone();
            return s;
        } catch (CloneNotSupportedException ex) { throw new AssertionError(ex); }
    }

    public void clamp() {
        forestMix&=15;if(forestMix==0)forestMix=1;
        forestMin=Math.clamp(forestMin,50,125);forestMax=Math.clamp(forestMax,forestMin,150);forestMargin=Math.clamp(forestMargin,0,10);
        phaseDirection=phaseDirection<0?-1:1;
        stripePhase=Math.floorMod(stripePhase,30);lampPhase=Math.floorMod(lampPhase,Math.max(1,spacing));
        nature=Math.clamp(nature,0,Catalog.NATURE.length);
        loop=Math.clamp(loop,0,2);
        bridgeStyle=Math.clamp(bridgeStyle,0,Transport.NAMES[0].length-1);
        detail=Math.clamp(detail,0,2);clearX=Math.clamp(clearX,0,24);clearZ=Math.clamp(clearZ,0,24);
        if(edits==null||edits.length>Parts.MAX||edits.length%Parts.N!=0)edits=new int[0];
        paveGap=Math.clamp(paveGap,0,24);
        mode = Math.clamp(mode,0,5);
        style = Math.clamp(style,0,Catalog.HOMES.length-1);
        service=Math.clamp(service,0,Catalog.SERVICES.length-1);space=Math.clamp(space,0,(mode==5?Catalog.NATURE:Catalog.SPACES).length-1);
        if(Forest.active(this)){
            var m=Forest.current(this);
            if(treeHeight!=0)treeHeight=Math.clamp(treeHeight,3,m.maxHeight());
            if(treeSpan!=0)treeSpan=Math.clamp(treeSpan,3,m.maxSpan());
        }else treeHeight=treeSpan=0;
        if(mode==2&&Designs.groupId(style))style=37;
        if(fronts==null||fronts.length!=SLOTS)fronts=fronts==null?new int[SLOTS]:java.util.Arrays.copyOf(fronts,SLOTS);
        if(heights==null||heights.length!=SLOTS)heights=heights==null?new int[SLOTS]:java.util.Arrays.copyOf(heights,SLOTS);
        for(int i=0;i<SLOTS;i++){
            fronts[i]=Math.clamp(fronts[i],0,Designs.FACES.length-1);
            heights[i]=Math.clamp(heights[i],0,mode==2?12:18);
        }
        court=Math.clamp(court,0,Designs.COURTS.length-1);
        courtDepth=Math.clamp(courtDepth,13,41)|1;
        design=Math.clamp(design,0,mode==2?7:3);
        arrangement=Math.clamp(arrangement,0,4);sections=Math.clamp(sections,2,6);
        if(group())rowCount=1;
        theme=Math.clamp(theme,0,7);ground=Math.clamp(ground,0,3);attic=Math.clamp(attic,0,3);
        terrace=Math.clamp(terrace,0,3);balconyStep=Math.clamp(balconyStep,0,4);
        paving=Math.clamp(paving,0,6);pathWidth=Math.clamp(pathWidth,1,7)|1;
        pattern=Math.clamp(pattern,0,4);layout=Math.clamp(layout,0,3);amenity=Math.clamp(amenity,0,4);
        density=Math.clamp(density,0,3);
        if(plots==null||plots.length!=4)plots=new int[4];
        if(services==null||services.length!=4)services=new int[4];
        if(frontVariants==null||frontVariants.length!=4)frontVariants=new int[4];
        if(yards==null||yards.length!=4)yards=new int[4];
        for(int i=0;i<4;i++){
            services[i]=Math.clamp(services[i],0,Catalog.SERVICES.length-1);
            frontVariants[i]=Math.clamp(frontVariants[i],0,3);
            yards[i]=Math.clamp(yards[i],0,Designs.COURTS.length);
        }
        for(int i=0;i<4;i++)plots[i]=Math.clamp(plots[i],0,Catalog.ZONES.length-1);
        rowCount = Math.clamp(rowCount,1,5);
        gap = Math.clamp(gap,6,32);
        shape = Math.clamp(shape,0,15);
        floors = Math.clamp(floors,1,maxFloors());
        width = Math.clamp(width,minWidth(),maxWidth())|1;
        depth = Math.clamp(depth,minDepth(),maxDepth())|(ribbon()?0:1);
        if(group()){
            sections=Math.min(arrangement==4?Math.min(sections,3):sections,(width-6)/(arrangement==4?11:7));
            spacingHomes=Math.clamp(spacingHomes,0,maxSpacing());
        }
        roof = Math.clamp(roof,0,4);
        mural = Math.clamp(mural,0,7);
        lanes = Math.clamp(lanes,1,6);
        walk = Math.clamp(walk,0,6);
        if(mode==2)walk=Math.max(walk,Frontage.room(this));
        length = Math.clamp(length,12,320);
        bend = Math.clamp(bend,0,5);
        marking = Math.clamp(marking,0,3);
        speed=Math.clamp(speed,0,3);
        pitch=Math.clamp(pitch,0,4);
        windows=Math.clamp(windows,0,3);
        frame=Math.clamp(frame,0,3);
        cornice=Math.clamp(cornice,0,3);
        rail=Math.clamp(rail,0,3);
        porch=Math.clamp(porch,0,3);
        corners=Math.clamp(corners,0,3);
        sidewalk=Math.clamp(sidewalk,0,4);
        lamp=Math.clamp(lamp,0,6);clearance=Math.clamp(clearance,1,5);
        spacing=Math.clamp(spacing,6,32);
        tree=Math.clamp(tree,0,12);
        planting=Math.clamp(planting,4,26);
        grass=Math.clamp(grass,0,2);
        divider=Math.clamp(divider,0,3);
        radius=Math.clamp(radius,5,50);
        network=mode==1?Math.clamp(network,0,4):0;
        variant=Math.clamp(variant,0,Transport.NAMES[network].length-1);
        tracks=Math.clamp(tracks,1,4);
        waterWidth=Math.clamp(waterWidth,3,35)|1;
        waterDepth=Math.clamp(waterDepth,1,10);
        deckHeight=Math.clamp(deckHeight,2,12);
        span=Math.clamp(span,8,48);
        if(special()){
            if(bend!=4||network==2||network==3)bend=0;
            if(network==2)length=Math.max(crossing()?crossingLength():26,length);
            if(bridge()){length=Math.max(20,length);walk=Math.max(1,walk);}
            if(river())walk=Math.max(1,walk);
        }
        if (materials==null) materials=new String[16];
        if (materials.length!=16) materials=java.util.Arrays.copyOf(materials,16);
        for (int i=0;i<16;i++) if (materials[i]==null || !materials[i].matches("[a-z0-9_]{0,80}")) materials[i]="";
        if(route==null||!path())route=new int[0];
        if(route.length>24||route.length%2!=0)throw new IllegalArgumentException("Слишком много точек");
        for(int v:route)if(v< -320||v>320)throw new IllegalArgumentException("Точка слишком далеко");
    }
    public int maxSpacing(){
        int k=arrangement==4?Math.min(sections,3):sections;
        return Math.clamp((width-6-k*(arrangement==4?11:7))/(k-1),0,10);
    }
    public int maxWidth(){return group()?101:mode==4?(ribbon()?35:arena()?111:81):mode==3?(service>=42&&service<=44?109:61):mode==2?41:mode==0&&rowCount>1?31:51;}
    public int maxDepth(){return group()?89:mode==4?(ribbon()?240:arena()?127:81):mode==3?(service>=42&&service<=44?121:service==58?75:51):mode==2?35:mode==0&&rowCount>1?27:45;}
    public int maxFloors(){return group()?18:mode==3?(service<42?24:Metropolis.limit(service)):mode==2?12:mode==0&&rowCount>1?Math.min(32,100/rowCount):48;}
}
