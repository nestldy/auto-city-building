package ru.gorod;

import java.util.ArrayList;
import java.util.List;

/**
 * Buildings are generated as horizontal sections. Adjacent sections share a deck.
 * Dimensions refer to the structure, not projecting eaves, balconies and porches.
 */
public final class Buildings {
    // Wall, mouldings, glazing, roof, plinth and contrast. IDs are vanilla, namespace omitted.
    private static final String[] PALETTES = {
        "smooth_sandstone smooth_quartz light_gray_stained_glass polished_andesite polished_deepslate cut_sandstone",
        "light_gray_concrete white_concrete light_gray_stained_glass smooth_stone polished_deepslate orange_terracotta",
        "smooth_stone quartz_block gray_stained_glass polished_andesite polished_blackstone gray_concrete",
        "green_terracotta smooth_sandstone glass deepslate_tiles stone_bricks stripped_dark_oak_wood",
        "light_blue_concrete smooth_quartz white_stained_glass quartz_block polished_andesite cyan_concrete",
        "bone_block smooth_sandstone gray_stained_glass deepslate_bricks polished_andesite chiseled_sandstone",
        "white_concrete smooth_quartz gray_stained_glass waxed_cut_copper polished_deepslate stripped_spruce_wood",
        "bricks stripped_dark_oak_wood glass dark_oak_planks stone_bricks stripped_spruce_wood",
        "cyan_terracotta smooth_quartz light_blue_stained_glass smooth_stone polished_blackstone polished_diorite",
        "white_concrete smooth_quartz light_gray_stained_glass smooth_stone polished_deepslate stripped_oak_wood",
        "bricks polished_deepslate gray_stained_glass deepslate_tiles tuff_bricks mud_bricks",
        "white_concrete smooth_stone black_stained_glass smooth_stone gray_concrete red_concrete",
        "white_terracotta stripped_dark_oak_wood glass spruce_planks cobblestone stripped_spruce_wood",
        "stone_bricks andesite light_blue_stained_glass deepslate_tiles polished_deepslate polished_tuff",
        "smooth_sandstone quartz_pillar light_gray_stained_glass dark_prismarine polished_andesite chiseled_quartz_block",
        "andesite smooth_stone gray_stained_glass stone_bricks polished_basalt gray_concrete",
        "gray_concrete white_concrete cyan_stained_glass polished_blackstone polished_deepslate light_blue_concrete",
        "smooth_quartz stripped_oak_wood lime_stained_glass moss_block polished_andesite moss_block"
    };
    private static final String[] VARIANTS = {
        "smooth_sandstone white_terracotta cut_sandstone",
        "white_terracotta light_gray_concrete light_gray_terracotta",
        "smooth_stone polished_andesite light_gray_concrete",
        "green_terracotta yellow_terracotta brown_terracotta",
        "light_blue_concrete oxidized_copper pink_concrete",
        "bone_block smooth_sandstone birch_planks",
        "white_concrete smooth_quartz white_terracotta",
        "bricks stripped_oak_wood mud_bricks",
        "cyan_terracotta light_blue_concrete smooth_stone",
        "white_concrete light_gray_concrete smooth_quartz",
        "bricks polished_granite mud_bricks",
        "white_concrete smooth_quartz light_gray_concrete",
        "white_terracotta smooth_sandstone white_concrete",
        "stone_bricks tuff_bricks polished_andesite",
        "smooth_sandstone white_terracotta cut_sandstone",
        "andesite stone tuff",
        "gray_concrete black_concrete light_gray_concrete",
        "smooth_quartz smooth_sandstone stripped_birch_wood"
    };
    private static final int[] DX = {0, 1, 0, -1}, DZ = {-1, 0, 1, 0};
    private static final String[] DIR = {"north", "east", "south", "west"};
    private static final String[] HIP_STAIRS = {
        "stone_brick_stairs", "stone_stairs", "polished_andesite_stairs", "deepslate_tile_stairs",
        "quartz_stairs", "deepslate_brick_stairs", "cut_copper_stairs", "dark_oak_stairs",
        "stone_stairs", "stone_stairs", "deepslate_tile_stairs", "stone_stairs", "spruce_stairs",
        "deepslate_tile_stairs", "dark_prismarine_stairs", "stone_brick_stairs",
        "polished_blackstone_stairs", "mossy_stone_brick_stairs"
    };
    private static final String HEDGE = "oak_leaves[persistent=true]";
    private static final String LADDER = "ladder[facing=north]";
    private static int mix(int s) {
        s = (s ^ (s >>> 16)) * 0x7feb352d;
        s = (s ^ (s >>> 15)) * 0x846ca68b;
        return s ^ (s >>> 16);
    }

    private static final String[] EXTRA={
        "bricks smooth_sandstone light_gray_stained_glass deepslate_tiles stone_bricks orange_terracotta",
        "spruce_planks stripped_dark_oak_wood glass dark_oak_planks cobblestone stripped_spruce_wood",
        "smooth_quartz white_concrete light_blue_stained_glass smooth_stone smooth_sandstone cyan_concrete",
        "gray_concrete white_concrete light_gray_stained_glass deepslate_tiles polished_andesite stripped_spruce_wood",
        "white_terracotta dark_oak_planks white_stained_glass polished_blackstone_bricks stone_bricks stripped_dark_oak_wood",
        "yellow_terracotta smooth_quartz glass dark_prismarine polished_andesite cut_sandstone",
        "bricks granite gray_stained_glass polished_deepslate stone_bricks dark_oak_planks",
        "smooth_sandstone cut_sandstone cyan_stained_glass white_terracotta sandstone dark_prismarine",
        "light_gray_concrete white_concrete cyan_stained_glass smooth_stone polished_deepslate oxidized_copper",
        "white_concrete smooth_stone glass moss_block stone_bricks yellow_terracotta",
        "light_gray_terracotta smooth_quartz light_gray_stained_glass moss_block polished_andesite green_terracotta",
        "orange_terracotta smooth_sandstone gray_stained_glass smooth_stone polished_deepslate white_concrete",
        "polished_andesite smooth_quartz light_blue_stained_glass gray_concrete polished_deepslate cyan_terracotta",
        "white_concrete quartz_block cyan_stained_glass smooth_stone polished_andesite blue_terracotta",
        "smooth_sandstone white_concrete green_stained_glass smooth_stone mud_bricks moss_block",
        "white_concrete smooth_quartz light_blue_stained_glass polished_blackstone polished_deepslate red_concrete",
        "light_gray_concrete white_concrete gray_stained_glass gray_concrete polished_deepslate yellow_concrete",
        "black_concrete polished_deepslate blue_stained_glass polished_blackstone obsidian magenta_concrete"};
    private static final String[] THEMES={
        "", "white_concrete smooth_quartz light_gray_stained_glass polished_andesite cyan_terracotta",
        "gray_concrete polished_deepslate gray_stained_glass polished_blackstone cut_copper",
        "bricks smooth_sandstone glass deepslate_bricks orange_terracotta",
        "green_terracotta bone_block light_gray_stained_glass moss_block stripped_dark_oak_wood",
        "light_blue_concrete white_concrete cyan_stained_glass dark_prismarine blue_concrete",
        "smooth_sandstone cut_sandstone glass terracotta brown_terracotta",
        "white_concrete black_concrete gray_stained_glass gray_concrete yellow_concrete"};
    public static String[] palette(Settings s) {
        String[] result=homePalette(s);
        if(s.mode==3)result=Civic.palette(s.service);
        if(s.mode==4)result=Spaces.palette();
        if(s.theme>0&&s.mode!=4){
            String[] theme=THEMES[s.theme].split(" ");
            System.arraycopy(theme,0,result,0,4);result[5]=theme[4];
        }
        for (int i=0; i<result.length; i++) {
            if (!s.materials[i].isEmpty()) result[i] = s.materials[i];
        }
        result=java.util.Arrays.copyOf(result,16);
        String[] parts={result[1],result[4],result[5],result[1],result[1],result[1],
            switch(s.sidewalk){case 1->"gray_concrete";case 2->"stone_bricks";case 4->"bricks";default->"smooth_stone";},
            "gray_concrete","polished_andesite","white_concrete"};
        if(s.mode==4)parts[6]=Spaces.PAVERS[s.paving];
        for(int i=6;i<16;i++)result[i]=s.materials[i].isEmpty()?parts[i-6]:s.materials[i];
        return result;
    }
    private static String[] homePalette(Settings s) {
        if(s.style>=36)return Architecture.palette(s.style);
        if(s.style>=18){
            String[] a=EXTRA[s.style-18].split(" ");
            if((mix(s.seed)&3)==1)a[2]="light_gray_stained_glass";
            if(s.style==34||s.style==35)a[5]=new String[]{"cyan_concrete","orange_concrete","magenta_concrete","lime_concrete"}[mix(s.seed)&3];
            return a;
        }
        String[] result = PALETTES[s.style].split(" ");
        int key = mix(s.seed);
        result[0] = VARIANTS[s.style].split(" ")[Math.floorMod(key, 3)];
        if (s.style == 1) {
            result[1] = (key & 16) == 0 ? "white_concrete" : "light_gray_terracotta";
            result[5] = switch ((key >>> 7) % 4) {
                case 0 -> "blue_terracotta";
                case 1 -> "orange_terracotta";
                case 2 -> "cyan_terracotta";
                default -> "red_terracotta";
            };
        }
        if (s.style == 8 || s.style == 16 || s.style == 17) {
            result[2] = switch ((key >>> 8) % 5) {
                case 0 -> "light_blue_stained_glass";
                case 1 -> "gray_stained_glass";
                case 2 -> "blue_stained_glass";
                case 3 -> "cyan_stained_glass";
                default -> result[2];
            };
        }
        return result;
    }

    private final Plan p;
    private final Settings s;
    private final int w, d, n, style, shape, roof, mural, key;
    private final String[] colors;
    private final String wall, trim, glass, cap, base, accent, lamp;
    private final List<Core> cores = new ArrayList<>();
    private final List<Integer> doors = new ArrayList<>();
    private final Floor[] floors;
    private record Core(int x, int z, int stories) {}

    private Buildings(Plan p, Settings s) {
        this.p = p; this.s = s;
        w = s.width; d = s.depth; n = s.floors; style = s.style; key = mix(s.seed);
        shape = s.shape != 0 ? s.shape : switch(style) {
            case 0 -> 10;
            case 1 -> (key & 1) == 0 ? 10 : 1;
            case 2, 8, 16, 17 -> 2;
            case 6, 11 -> (key & 1) == 0 ? 4 : 7;
            case 7, 12 -> (key & 4) == 0 ? 1 : 7;
            case 13 -> 6;
            case 14,23,27 -> 8;
            case 20,35 -> 2;
            case 25,28 -> 11;
            case 26,33 -> 12;
            case 29,32 -> 13;
            case 30 -> 3;
            case 31 -> 14;
            case 34 -> 15;
            default -> 1;
        };
        roof = s.roof != 0 ? s.roof : switch(style) {
            case 0, 8, 13,35 -> 3;
            case 3, 5, 6, 7, 12, 14,19,21,22,23 -> 2;
            case 9, 17,20,27,28,29,32 -> 4;
            default -> 1;
        };
        int panelArt = switch ((key>>>9)&3) { case 1->3; case 2->4; default->2; };
        mural = s.mural != 0 ? s.mural : style == 1 ? panelArt : 1;
        colors=palette(s);p.palette(colors);
        wall=colors[0]; trim=colors[1]; glass=colors[2]; cap=colors[3]; base=colors[4]; accent=colors[5];
        lamp = s.lights ? "sea_lantern" : trim;
        floors = new Floor[n];
        for (int i=0;i<n;i++) floors[i] = new Floor();
    }

    public static void generate(Plan p, Settings s) {
        if(s.style>=36&&(s.group()||s.shape==0))Architecture.generate(p,s);
        else new Buildings(p,s).build();
    }

    private final class Floor {
        private final boolean[] cells = new boolean[w*d];
        boolean has(int x, int z) {
            return x>=0 && z>=0 && x<w && z<d && cells[z*w+x];
        }
        boolean inside(int x, int z) {
            return has(x,z) && has(x-1,z) && has(x+1,z) && has(x,z-1) && has(x,z+1);
        }
        void rect(int left,int front,int right,int back) {
            for(int z=front; z<=back; z++)
                for(int x=left; x<=right; x++)
                    cells[z*w+x] = true;
        }
        boolean exposed(int x, int z, int dir) {
            return has(x,z) && !has(x+DX[dir],z+DZ[dir]);
        }
    }

    private void build() {
        outline();
        for (int f=0; f<n; f++) {
            Floor here = floors[f];
            int y = f*4;
            for (int z=0; z<d; z++) for (int x=0; x<w; x++) {
                if (!here.has(x,z)) continue;
                boolean rim = !here.inside(x,z);
                boolean light = x%5 == 2 && z%5 == 2 && f>0 && s.lights;
                String ceiling = light ? roomLight(x,z,f) : "smooth_stone";
                p.set(x,y,z, rim ? belt(f) : ceiling);
                if (f+1==n || !floors[f+1].has(x,z)) {
                    // A terrace doubles as the ceiling of the room below.
                    String deck = rim ? trim : roof == 4 && s.materials[3].isEmpty() ? "moss_block" : cap;
                    if (s.lights && x%5 == 2 && z%5 == 2 && !rim) deck=roomLight(x,z,f+1);
                    p.set(x,y+4,z,deck);
                    if (rim && (f+1<n || roof!=2)) p.set(x,y+5,z,trim);
                    else if (!rim && (roof==4 || style==9 || style==17)
                            && (x*7 + z*11 + key & 15)==0) p.set(x,y+5,z,HEDGE);
                }
            }
            // Scan each straight facade independently. The grid restarts at a corner.
            for (int dir=0;dir<4;dir++) {
                int ax = Math.abs(DZ[dir]), az = Math.abs(DX[dir]);
                for (int z=0;z<d;z++) for (int x=0;x<w;x++) {
                    if (!here.exposed(x,z,dir) || here.exposed(x-ax,z-az,dir)) continue;
                    int len=1;
                    while (here.exposed(x+len*ax,z+len*az,dir)) len++;
                    facade(f,x,z,dir,ax,az,len);
                }
            }
        }
        if(shape==11){
            int band=Math.clamp(Math.min(w,d)/4,4,8);
            for(int z=0;z<=band;z++)for(int y=1;y<=2;y++)p.set(w/2,y,z,"air");
        }
        if (roof==2) hipRoof();
        for (Core core:cores) {
            rooftop(core);
            if (core.stories>1) ladder(core);
        }
        if(style>=18||s.ground>0||s.attic>0||s.terrace>0||s.interior)extras();
        if(s.detail>0)finishing();
        for (int x:doors) entrance(x);
        p.note("Входы",doors.size());
        // A plinth under projecting columns also keeps the original grass in the undo record.
        for(int x=-3;x<=w+2;x++)for(int z=-3;z<=d+2;z++){
            if(!p.get(x,1,z).equals("air")&&p.get(x,0,z).equals("air"))p.set(x,0,z,base);
        }
    }

    private void finishing(){
        int h=n*4;
        if((roof==1||roof==4)&&s.attic==0&&w>=21){
            Floor last=floors[n-1];
            int interval=s.detail==2?8:13;
            for(int x=4;x<w-3;x+=interval)for(int z=4;z<d-3;z+=interval){
                if(!last.inside(x,z)||!last.inside(x+1,z)||!p.get(x,h+1,z).equals("air")||!p.get(x+1,h+1,z).equals("air"))continue;
                if(p.get(x,h,z).equals("air"))continue;
                p.set(x,h+1,z,"polished_andesite");p.set(x+1,h+1,z,"iron_block");
                p.set(x,h+2,z,"iron_trapdoor");p.set(x+1,h+2,z,"iron_trapdoor");
                p.note("Вентиляционные блоки");
            }
        }
        if(s.detail>0&&n>=2&&s.balconies){
            for(int f=1;f<n;f+=s.detail==2?1:2){
                int y=f*4;Floor deck=floors[f];
                for(int x=2;x<w-2;x+=6){
                    int z=0;while(z<d&&!deck.has(x,z))z++;
                    if(z==d||!deck.has(x+1,z)||!deck.exposed(x+1,z,0))continue;
                    if(!p.get(x,y+1,z-1).equals("air")||!p.get(x+1,y+1,z-1).equals("air"))continue;
                    if(!p.get(x,y+2,z-1).equals("air")||!p.get(x+1,y+2,z-1).equals("air"))continue;
                    p.set(x,y+1,z-1,"spruce_trapdoor[half=top]");
                    p.set(x+1,y+1,z-1,"spruce_trapdoor[half=top]");
                    p.set(x,y+2,z-1,(x+f)%3==0?Garden.FLOWER:Garden.BUSH);
                    p.set(x+1,y+2,z-1,Garden.BUSH);p.note("Балконные цветочницы");
                }
            }
        }
        if(s.interior&&s.detail>0){
            for(int f=0;f<n;f++)for(int x=3;x<w-3;x+=s.detail==2?8:13)for(int z=6;z<d-3;z+=11){
                if(Math.abs(x-w/2)<=2||!floors[f].inside(x,z)||!floors[f].inside(x+1,z))continue;
                int y=f*4;
                if(!p.get(x,y+1,z).equals("air")||!p.get(x+1,y+1,z).equals("air")||
                    !p.get(x,y+2,z).equals("air")||!p.get(x+1,y+2,z).equals("air"))continue;
                p.set(x,y+1,z,"bookshelf");p.set(x,y+2,z,"bookshelf");
                p.set(x+1,y+1,z,"spruce_planks");p.set(x+1,y+2,z,s.lights?"ochre_froglight":Garden.BUSH);
                p.note("Книжные уголки");
            }
        }
    }
    private void extras(){
        int top=4*n;
        if(style==18&&roof==1){
            int count=Math.max(2,w/7);
            for(int i=0;i<count;i++){
                int left=i*w/count,right=(i+1)*w/count-1,m=(left+right)/2;
                int z=0;while(z<d&&!floors[n-1].has(m,z))z++;
                if(z==d)continue;
                for(int j=0;j<=3;j++){
                    int r=Math.max(0,(right-left)/2-j);
                    p.fill(m-r,top+1+j,z,m+r,top+1+j,z+1,i%2==0?wall:accent);
                    p.set(m-r,top+1+j,z-1,trim);p.set(m+r,top+1+j,z-1,trim);
                }
                p.set(m,top+2,z,glass);p.set(m,top+5,z,trim);
                if(floors[n-1].inside(m,z+4))p.fill(m,top+1,z+4,m,top+4,z+4,"bricks");
            }
        }
        for(int entry:doors){
            int z=0;while(z<d&&!floors[0].has(entry,z))z++;
            if(z==d)continue;
            if(style==23&&n>=2){
                for(int i=-3;i<=3;i++){
                    if(Math.abs(i)>=2)p.fill(entry+i,1,z-2,entry+i,6,z-2,"quartz_pillar");
                    p.fill(entry+i,7,z-2,entry+i,7,z,trim);
                    p.fill(entry+i,8,z-2,entry+i,10-Math.min(2,Math.abs(i)),z-2,wall);
                }
            }
            if(s.ground==1||s.ground==2)for(int i=-6;i<=6;i++){
                if(!floors[0].exposed(entry+i,z,0))continue;
                p.fill(entry+i,3,z-2,entry+i,3,z-1,(i&1)==0?accent:trim);
            }
        }
        for(Core c:cores){
            int x=c.x,z=c.z,y=c.stories*4;
            if(style==33&&roof==1){
                p.fill(x-2,y+3,z-2,x+2,y+3,z+2,accent);
                for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)if(Math.abs(a)==2||Math.abs(b)==2)
                    p.fill(x+a,y+4,z+b,x+a,y+6,z+b,Math.abs(a*b)==4?trim:glass);
                p.fill(x,y+4,z,x,y+6,z,lamp);p.fill(x-3,y+7,z-3,x+3,y+7,z+3,accent);
                p.fill(x,y+8,z,x,y+11,z,"iron_bars");
            }
        }
        Floor last=floors[n-1];
        if(roof!=2&&roof!=3){
            for(int x=2;x<w-2;x++)for(int z=2;z<d-2;z++){
                if(!last.inside(x,z)||!p.get(x,top+1,z).equals("air"))continue;
                if(s.attic==1&&z%4<2&&x%8<6)p.set(x,top+1,z,"blue_stained_glass");
                if(s.attic==2&&z%5==1&&x%6==1){
                    p.set(x,top+1,z,"iron_block");p.set(x,top+2,z,"iron_trapdoor");
                }
                if((s.attic==3||style==20&&s.attic==0)&&x>=3&&x<=9&&z>=3&&z<=7){
                    if((x==3||x==9)&&(z==3||z==7))p.fill(x,top+1,z,x,top+3,z,"oak_fence");
                    if(x%2==1||z==3||z==7)p.set(x,top+4,z,"oak_slab");
                }
            }
        }
        if(s.interior||s.terrace!=0)for(int f=0;f<n;f++){
            var deck=floors[f];int y=4*f;
            for(int z=1;z<d-1;z++)for(int x=1;x<w-1;x++){
                if(!deck.inside(x,z))continue;
                if(s.interior&&x%7==3&&z%8==4&&Math.abs(x-w/2)>1){
                    if(!p.get(x,y+1,z).equals("air")||!p.get(x,y+2,z).equals("air"))continue;
                    boolean wallNear=!deck.inside(x-1,z)||!deck.inside(x,z-1);
                    p.set(x,y+1,z,wallNear?"bookshelf":"spruce_stairs[facing=north]");
                    if(!wallNear&&deck.inside(x+1,z)&&p.get(x+1,y+1,z).equals("air"))
                        p.set(x+1,y+1,z,"spruce_stairs[facing=north]");
                    if(!wallNear&&deck.inside(x,z+2)&&p.get(x,y+1,z+2).equals("air"))p.set(x,y+1,z+2,"oak_slab");
                }
                if(s.terrace>0&&f>0&&deck.exposed(x,z-1,0)&&p.get(x,y+1,z-3).equals("air")&&!p.get(x,y,z-3).equals("air")){
                    if(s.terrace==1)p.set(x,y+1,z-3,HEDGE);
                    if(s.terrace==2)p.set(x,y+1,z-3,"glass_pane[east=true,west=true]");
                    if(s.terrace==3&&x%4==0)p.set(x,y+1,z-3,lamp);
                }
            }
        }
    }

    private String roomLight(int x,int z,int floor) {
        int tint=mix(key+71*x+883*z+floor*1579);
        return (tint & 3)==0 ? "ochre_froglight" : lamp;
    }

    private void outline() {
        int mx=w/2, mz=d/2;
        int a=Math.max(5, w/3), b=Math.max(5,d/3);
        int h=Math.max(1,n-Math.max(1,(n+((key>>>17)&3))/4));
        int podium=n==1 ? 0 : Math.min(3, Math.max(1,n/7));
        switch(shape) {
            case 2 -> {
                for (int f=0;f<podium;f++) floors[f].rect(0,0,w-1,d-1);
                int sx=podium==0 ? 0 : Math.min(4,w/7), sz=podium==0 ? 0 : Math.min(4,d/7);
                tower(sx,sz,w-1-sx,d-1-sz,n,podium);
                doors.add(mx);
            }
            case 3, 5 -> {
                for (int f=0;f<podium;f++) floors[f].rect(0,0,w-1,d-1);
                if (shape==5 && w<23) {
                    int span=(w-(s.gx()==0?2:s.towerGap()))/2, thick=(d-2)/2;
                    tower(0,0,span-1,thick-1,n,podium);
                    tower(s.gx()==0?w-span:span+s.towerGap(),0,w-1,thick-1,Math.max(h,podium+1),podium);
                    tower(mx-span/2,d-thick,mx-span/2+span-1,d-1,n,podium);
                    doors.add(span/2); doors.add(w-1-span/2);
                    if (podium==0) doors.add(mx);
                } else {
                    int count=shape==3 ? 2 : 3;
                    int gap=s.towerGap(), span=(w-gap*(count-1))/count;
                    int inset=Math.min((d-5)/2,Math.max(1,(d-span)/3));
                    for (int i=0;i<count;i++) {
                        int x=s.gx()==0?i*(w-span)/(count-1):i*(span+gap);
                        int top=i==(count==3 ? 1 : 0) || (key & 32)==0 ? n : Math.max(h,podium+1);
                        tower(x,inset,i==count-1?w-1:x+span-1,d-1-inset,top,podium);
                        doors.add(x+span/2);
                    }
                }
            }
            case 4, 6, 7, 8, 9 -> {
                int left=mx-a/2, right=mx+a/2, front=mz-b/2, back=mz+b/2;
                for (Floor m:floors) {
                    if (shape==4 || shape==7) m.rect(0,0,w-1,b-1);
                    if (shape==4 || shape==8 || shape==9) m.rect(0,0,a-1,d-1);
                    if (shape==6 || shape==7) m.rect(left,0,right,d-1);
                    if (shape==6 || shape==9) m.rect(0,front,w-1,back);
                    if (shape==8 || shape==9) m.rect(w-a,0,w-1,d-1);
                    if (shape==8) m.rect(0,d-b,w-1,d-1);
                }
                cores.add(new Core(shape==4 || shape>=8 ? a/2 : mx, mz, n));
                if (shape>=8) { doors.add(a/2); doors.add(w-1-a/2); }
                else doors.add(mx);
            }
            case 10 -> {
                int wing=Math.max(4,w/3-((key>>>9)&1));
                for (int f=0;f<n;f++) {
                    floors[f].rect(wing,0,w-1-wing,d-1);
                    if (f<h) floors[f].rect(0,2,wing,d-2);
                    if (f<(style==0 ? h : Math.max(1,h-1))) floors[f].rect(w-1-wing,2,w-1,d-2);
                }
                cores.add(new Core(mx,mz,n));
                doors.add(mx);
                if (wing>=6) { doors.add(wing/2); doors.add(w-1-wing/2); }
            }
            case 11 -> {
                int band=Math.clamp(Math.min(w,d)/4,4,8);
                for(Floor m:floors){
                    m.rect(0,0,w-1,band-1);m.rect(0,d-band,w-1,d-1);
                    m.rect(0,band,band-1,d-band);m.rect(w-band,band,w-1,d-band);
                }
                cores.add(new Core(band/2,mz,n));doors.add(mx);
                for(int x=band;x<w-band;x++)for(int z=band;z<d-band;z++){
                    int edge=Math.min(Math.min(x-band,w-band-1-x),Math.min(z-band,d-band-1-z));
                    p.set(x,0,z,edge==0||x==mx||z==mz?"smooth_stone":"moss_block");
                    if(edge>=1&&x!=mx&&z!=mz&&(x+z)%3==0)p.set(x,1,z,HEDGE);
                }
                if(d-2*band>=5&&w-2*band>=5)Garden.tree(p,mx,mz,style==25?4:2,5);
            }
            case 12 -> {
                for(int f=0;f<n;f++)for(int z=0;z<d;z++){
                    double rad=Math.sqrt(Math.max(0,1-Math.pow((z-mz)/(mz+.36),2)));
                    int span=Math.max(2,(int)Math.floor((mx+.45)*rad));
                    floors[f].rect(mx-span,z,mx+span,z);
                }
                cores.add(new Core(mx,mz,n));doors.add(mx);
            }
            case 13 -> {
                for(int f=0;f<n;f++){
                    int ix=(w-7)/2*f/Math.max(1,n-1),iz=(d-7)/2*f/Math.max(1,n-1);
                    if(style==29){ix=ix/2*2;iz=0;}
                    floors[f].rect(ix,iz,w-1-ix,d-1-iz);
                }
                cores.add(new Core(mx,mz,n));doors.add(mx);
            }
            case 14 -> {
                for(int f=0;f<n;f++)for(int x=0;x<w;x++){
                    int z=(int)Math.round(2+2*Math.cos(Math.PI*2*x/w+.34*f));
                    floors[f].rect(x,z,x,d-5+z);
                }
                cores.add(new Core(mx,mz,n));doors.add(mx);
            }
            case 15 -> {
                for(int f=0;f<n;f++)for(int x=0;x<w;x++){
                    int a0=((f/2+x/5)&1)==0?0:2;
                    floors[f].rect(x,a0,x,d-3+a0);
                }
                cores.add(new Core(mx,mz,n));doors.add(mx);
            }
            default -> { tower(0,0,w-1,d-1,n,0); doors.add(mx); }
        }
    }

    /** Tapered, terraced and twisting silhouettes share the same vertical circulation. */
    private void tower(int x0,int z0,int x1,int z1,int height,int start) {
        int cx=(x0+x1)/2, cz=(z0+z1)/2, sx=x1-x0+1, sz=z1-z0+1;
        for (int f=start;f<height;f++) {
            Floor deck=floors[f];
            if (style==16 && Math.min(sx,sz)>=9) {
                double angle=(f-start)*Math.PI/Math.max(16,height*1.6);
                double cos=Math.cos(angle), sin=Math.sin(angle);
                double r=.81+.09*Math.cos(2.0*angle);
                for(int z=z0;z<=z1;z++) for(int x=x0;x<=x1;x++) {
                    double u=(2.0*x-x0-x1)/sx, v=(2.0*z-z0-z1)/sz;
                    if (Math.max(Math.abs(u*cos-v*sin),Math.abs(u*sin+v*cos))<r)
                        deck.rect(x,z,x,z);
                }
            } else if (style==8 && height>=6) {
                int step=(f-start)/Math.max(3,height/6);
                int ix=Math.min((sx-5)/2,step), iz=Math.min((sz-5)/2,step);
                deck.rect(x0+ix,z0+iz,x1-ix,z1-iz);
            } else if (style==9 && height>1) {
                int retreat=Math.min(sz-5, Math.min(2*(f/2), f*(sz-5)/(height-1)));
                deck.rect(x0,z0+retreat,x1,z1);
                cz=z1-2;
            } else if (style==17) {
                int cut=Math.min(Math.min(sx,sz)/3,1+f/4);
                for (int z=z0;z<=z1;z++) {
                    int delta=Math.max(0,cut-Math.min(z-z0,z1-z));
                    deck.rect(x0+delta,z,x1-delta,z);
                }
            } else deck.rect(x0,z0,x1,z1);
        }
        cores.add(new Core(cx,cz,height));
    }

    private String belt(int f) {
        if (f==0) return base;
        return switch(style) {
            case 0,3,5,13,14 -> f==1 || f==n-1 ? trim : wall;
            case 1 -> (key&1)==0 ? base : trim;
            case 8,16 -> f%6==0 ? accent : trim;
            case 10,12 -> trim;
            case 15 -> accent;
            default -> trim;
        };
    }

    private void facade(int f,int x0,int z0,int side,int ax,int az,int len) {
        int dx=DX[side], dz=DZ[side], y=f*4;
        int pitch=switch(style) {
            case 2,8,16 -> 5;
            case 1,4,10,12,15 -> 4;
            default -> (key&128)==0 ? 3 : 4;
        };
        // The west end is screen-right when seen from the north-facing entrance.
        if(s.pitch>0)pitch=2+s.pitch;
        boolean picture = side==3 && mural!=1 && len>=7;
        for (int i=0;i<len;i++) {
            int x=x0+i*ax,z=z0+i*az;
            int edge=Math.min(i,len-1-i), phase=edge%pitch;
            boolean corner=edge==0;
            boolean pier=phase==0;
            boolean bay=!pier && (phase<=2 || pitch==3);
            boolean full=style==2 || style==6 || style==8 || style==9 || style==11 || style==16 || style==17;
            boolean showGlass = bay || full && !corner && (!pier || style==8 || style==16);
            String frame=wall;
            String sill=wall;
            boolean rib=false, cornice=false;
            switch(style) {
                case 0 -> { // Rising central shaft, relief columns over a rusticated base
                    frame=corner || f==0 ? trim : wall;
                    rib=corner || f==0 && pier;
                    if (f==0) sill=base;
                    if (f+1==n || f==1) cornice=true;
                }
                case 1 -> { // Repeated paired windows set off by vertical seams
                    frame=corner ? trim : wall;
                    if (f==0) { frame=base; sill=base; }
                    if (edge==1 && f>0 && (key&16)!=0) sill=accent;
                }
                case 2 -> {
                    frame=trim;
                    rib=pier;
                    cornice=f<=1 || f+1==n;
                    if (f==0) frame=base;
                }
                case 3 -> {
                    frame=corner || f==0 ? trim : wall;
                    rib=corner || f==0 && pier;
                    if (f==0) sill=base;
                    cornice=f==1;
                }
                case 4 -> {
                    if (Math.abs(2*i+1-len)<=2) {
                        showGlass=false; frame=accent; rib=true;
                        p.set(x,y,z,accent);
                    } else cornice=true;
                }
                case 5 -> {
                    frame=corner || f==0 ? trim : wall;
                    rib=corner;
                    cornice=f==1 || f==n-1;
                    if (f==n-1) sill=trim;
                    if (f==0) sill=base;
                }
                case 6 -> {
                    frame=corner ? trim : accent;
                    cornice=true;
                    if (edge<2) { frame=wall; showGlass=false; }
                }
                case 7 -> {
                    frame=corner ? trim : wall;
                    if (f==0) sill=base;
                    if (phase==0 && !corner) frame=accent;
                }
                case 8 -> {
                    frame=corner ? trim : wall; cornice=true;
                    if (len<=2) showGlass=true;
                }
                case 9 -> {
                    frame=corner ? wall : accent; cornice=true;
                    rib=corner && f==0;
                }
                case 10 -> {
                    frame=corner ? accent : wall; rib=pier;
                    if (f==0) sill=base;
                    if (bay) sill=trim;
                }
                case 11 -> {
                    frame=wall;
                    if (edge<2 || edge%9==0) { showGlass=false; frame=i<len/2 ? wall : accent; }
                    if (f==0) frame=base;
                }
                case 12 -> {
                    frame=pier ? trim : wall;
                    if (edge%pitch==1) sill=accent;
                    if (f==0) sill=base;
                    rib=corner;
                }
                case 13 -> {
                    frame=wall; rib=pier;
                    showGlass=phase==1; sill=showGlass ? glass : wall;
                    if (corner) frame=accent;
                }
                case 14 -> {
                    frame=corner || f==0 ? trim : wall;
                    rib=pier; cornice=f==1;
                    if (f==0) sill=base;
                }
                case 15 -> {
                    frame=pier ? trim : wall;
                    rib=pier; cornice=f%3==0;
                    if (f==0) sill=base;
                }
                case 16 -> {
                    frame=accent; cornice=true;
                    if (len<=2) showGlass=true;
                }
                case 17 -> {
                    frame=trim; cornice=true;
                    if (len<=2) showGlass=true;
                }
            }

            switch(style){
                case 18 -> {frame=i/7%2==0?wall:accent;sill=frame;rib=i%7==0;cornice=f==1||f==n-1;}
                case 19 -> {frame=f==0?base:wall;rib=pier;sill=trim;cornice=f>0;}
                case 20 -> {frame=trim;full=true;showGlass=!corner&&phase!=0;cornice=true;}
                case 21 -> {rib=pier;frame=corner?trim:wall;sill=accent;full=true;}
                case 22 -> {frame=pier?trim:wall;rib=pier;cornice=true;showGlass=!pier&&!corner;sill=accent;}
                case 23 -> {frame=corner?trim:wall;rib=side==0&&(corner||pier);cornice=f==1||f==n-1;sill=trim;}
                case 24 -> {frame=corner?accent:wall;rib=phase==0;cornice=true;sill=trim;}
                case 25 -> {frame=pier?accent:wall;rib=pier;sill=trim;showGlass=bay;cornice=f==1;}
                case 26,31,33 -> {showGlass=len<=2||!pier;full=true;frame=trim;cornice=true;
                    if(style==33&&f%4==2){frame=accent;showGlass=false;p.set(x,y,z,accent);}}
                case 27 -> {frame=pier?wall:trim;showGlass=!pier;rib=pier;cornice=true;}
                case 28 -> {frame=i%11<3?accent:wall;rib=corner;sill=trim;cornice=f%3==0;}
                case 29,32 -> {full=true;showGlass=!corner&&!pier;frame=pier?trim:wall;rib=corner;cornice=true;}
                case 30 -> {full=true;showGlass=!corner&&phase!=0;frame=phase==0?accent:trim;rib=pier;}
                case 34 -> {frame=(i/5+f/2)%3==0?accent:wall;full=true;showGlass=i%5>0&&i%5<4;cornice=f%2==0;}
                case 35 -> {frame=pier?trim:wall;full=true;rib=pier;showGlass=!pier;cornice=f%3==0;}
            }
            if(s.windows!=0){
                showGlass=!corner && switch(s.windows){case 1->phase==1;case 2->!pier;default->true;};
                full=s.windows==3;
            }
            if(s.frame!=0)rib=s.frame==2?pier:s.frame==3&&corner;
            if(s.cornice!=0)cornice=s.cornice==2||s.cornice==3&&f%3==0;
            if(corner){
                if(s.corners==1)rib=false;
                if(s.corners==2||s.corners==3)rib=true;
                if(s.corners>0||!s.materials[6].isEmpty())frame=s.corners==3&&s.materials[6].isEmpty()?accent:colors[6];
            }
            for(int j=1;j<=3;j++) {
                String block=showGlass ? (j==1 && !full ? sill : glass) : frame;
                if (style==12 && !pier && j==3 && !bay) block=accent;
                if (style==15 && j==3) block=wall;
                if (style==10 && !corner && !pier && j==3) block=glass;
                if (picture && !corner) block=paint(i,len,y+j);
                p.set(x,y+j,z,block);
                if(corner&&!showGlass)p.role(x,y+j,z,6);
            }
            int u=x+dx,v=z+dz;
            if(f==0&&s.ground==1&&!corner&&!pier&&!picture){p.fill(x,1,z,x,3,z,glass);}
            if(f==0&&s.ground==2&&pier&&!picture)p.fill(u,1,v,u,3,v,trim);
            if(f==0&&s.ground==3&&!pier&&!picture){p.set(u,0,v,"moss_block");p.set(u,1,v,HEDGE);}
            if (picture) {
                if (!corner && f>0) p.set(x,y,z,paint(i,len,y));
                continue;
            }
            if(s.detail>0&&!floors[f].has(u,v)){
                int family=Catalog.HOMES[style].group();
                boolean period=family==2,small=family==1;
                if(period||small){
                    if(showGlass&&!rib&&!corner&&f>0){
                        p.set(u,y+1,v,small?"spruce_slab[type=top]":"smooth_quartz_slab[type=top]");
                        if(s.cornice!=1)p.set(u,y+3,v,small?"dark_oak_slab[type=top]":"smooth_quartz_slab[type=top]");
                        if((i+f+key&7)==0&&s.detail==2)p.set(u,y+2,v,Garden.FLOWER);
                    }
                    if(corner&&!rib&&s.frame!=1){
                        p.set(u,y+1,v,base);p.set(u,y+3,v,trim);
                    }else if(pier&&f==0&&s.ground==0&&!corner){
                        p.fill(u,1,v,u,3,v,small?"stripped_spruce_log":trim);
                        p.set(u,1,v,base);
                    }
                    if(f==n-1&&s.cornice!=1&&i%2==0)p.set(u,y+4,v,colors[10]);
                }else{
                    if(f>0&&!corner&&!rib&&showGlass&&s.frame!=1){
                        if(!full)p.set(u,y+1,v,"smooth_stone_slab[type=top]");
                        if(phase==1&&s.detail==2&&f%4==1)p.set(u,y+3,v,accent);
                    }
                    if(pier&&!corner&&s.frame!=1&&i%3==0&&!rib){
                        p.fill(u,y+1,v,u,y+3,v,f%4==3?trim:accent);
                        p.set(u,y+4,v,trim);
                    }
                    if(f==n-1&&s.cornice!=1&&!rib)p.set(u,y+4,v,i%6==0?accent:colors[10]);
                }
            }
            if (f>0 && cornice) p.set(u,y,v,colors[10]);
            if (rib) {
                String material=style==10 ? wall : style==4 ? accent : style==13 ? accent : trim;
                if(corner&&(s.corners>0||!s.materials[6].isEmpty()))material=s.corners==3&&s.materials[6].isEmpty()?accent:colors[6];
                for(int j=1;j<=3;j++)
                    p.set(u,y+j,v,s.lights && j==3 && f%4==0 && (style==2 || style==13) ? lamp : material);
                if (f>0) p.set(u,y,v,material);
                if(corner)for(int j=f>0?0:1;j<=3;j++)if(p.get(u,y+j,v)==material)p.role(u,y+j,v,6);
            } else if (showGlass && !full && style!=1 && style!=15) {
                if (style==0 || style==3 || style==5 || style==14 || style==7)
                    p.set(u,y+1,v,style==7 ? "spruce_slab[type=top]" : "smooth_quartz_slab[type=top]");
            }
            if((style==19||style==22)&&f>0){
                p.set(u,y,v,trim);p.set(u+dx,y,v+dz,"dark_oak_slab[type=top]");
            }
            if(style==24&&bay&&f>0&&!corner){
                p.set(u,y,v,trim);p.set(u,y+1,v,trim);p.fill(u,y+2,v,u,y+3,v,glass);
            }
            if(style==27&&f>0&&side==0){
                p.set(u,y,v,trim);p.set(u+dx,y,v+dz,accent);p.set(u+dx,y+1,v+dz,"glass_pane[east=true,west=true]");
            }
            if(style==25&&bay)p.set(u,y+3,v,"smooth_sandstone_slab[type=top]");
            if(style==35&&f>0&&(f%4==1||phase==0)&&side%2==0)p.set(u,y,v,s.lights&&i%7==0?lamp:accent);
            if (style==17 && f>0 && phase<2 && len>=3 && f%3==edge%3)
                p.set(u,y+1,v,HEDGE);
            if (style==16 && s.lights && (i+f)%8==0 && f>0) p.set(u,y,v,lamp);
            if (style==8 && s.lights && corner && side%2==0) {
                p.fill(u,y+1,v,u,y+3,v,"end_rod");
            }
            if (style==13 && f==n-1 && corner) {
                p.set(u,y+4,v,trim); p.set(u,y+5,v,accent);
                p.set(u,y+6,v,"stone_brick_wall");
            }
        }
        // Juliet rails and full balconies use explicit connections, even for update-free placement.
        boolean balconyFloor=s.balconies && !picture && f>0 && len>=7 && switch(style) {
            case 2,8,10,13,15,16 -> f%4==2;
            case 3,5,12,14 -> f==1 || f==n-1;
            case 0 -> f%3==1;
            default -> true;
        };
        if(s.balconyStep>0)balconyFloor=s.balconies&&!picture&&f>0&&len>=7&&f%s.balconyStep==0;
        if (balconyFloor) {
            int step=(key&64)==0 ? 7 : 9;
            int bays=1+(len-7)/step;
            for (int b=0;b<bays;b++) {
                int middle=(len-1-(bays-1)*step)/2+b*step;
                if (style==4 && Math.abs(2*middle+1-len)<6) continue;
                if (style==1 && bays==1 && len>=13) middle=3;
                balcony(f,x0+middle*ax,z0+middle*az,side,ax,az);
            }
        }
    }

    private void balcony(int f,int x,int z,int side,int ax,int az) {
        Floor here=floors[f];
        int y=f*4, dx=DX[side], dz=DZ[side];
        if (!here.inside(x-dx,z-dz)) return;
        for (int i=-1;i<=1;i++) for (int t=1;t<=4;t++)
            if (here.has(x+ax*i+t*dx,z+az*i+t*dz)) return;
        String rail=(style==6 || style==8 || style==9 || style==16 || style==17)
                ? "light_gray_stained_glass_pane" : "iron_bars";
        if(s.rail>0)rail=switch(s.rail){case 1->"iron_bars";case 2->"glass_pane";default->"dark_oak_fence";};
        String across=ax==1 ? "[east=true,west=true]" : "[north=true,south=true]";
        String outward=ax==1 ? "[north=true,south=true]" : "[east=true,west=true]";
        for (int i=-1;i<=1;i++) {
            int u=x+ax*i,v=z+az*i;
            p.set(u+dx,y,v+dz,colors[11]);
            p.set(u+2*dx,y,v+2*dz,colors[11]);
            int along = ax==1 ? (i<0 ? 1 : 3) : (i<0 ? 2 : 0);
            String corner="["+DIR[(side+2)%4]+"=true,"+DIR[along]+"=true]";
            p.set(u+2*dx,y+1,v+2*dz,rail+(i==0 ? across : corner));
            p.set(u+dx,y+1,v+dz,i==0 ? "air" : rail+outward);
            p.set(u+dx,y+2,v+dz,"air");
        }
        door(x,y+1,z,side);
        p.set(x+dx,y+3,z+dz,"air");
    }

    private String paint(int i,int len,int y) {
        return paint(i,len,y,n,mural,colors,wall,key);
    }
    static String paint(int i,int len,int y,int n,int mural,String[] colors,String wall,int key) {
        int middle=len/2, half=Math.min(middle-1, n*2-1);
        int x=Math.abs(i-middle), lift=y-n*2;
        String base=colors[7],accent=colors[8],trim=colors[9];
        if(mural==5)return wall;
        if(mural==6)return y%4==0?trim:y%4==1?base:wall;
        if(mural==7)return (Math.floorMod(i+y/2,4)==0)?accent:(i+y/2)%2==0?trim:wall;
        if (x>half || Math.abs(lift)>half+1 || half<1) return wall;
        if (mural==2) {
            int step=Math.max(1,(half+1)/4);
            int k=Math.floorDiv(lift+x+2*step,step);
            return switch(k) { case 0->base; case 2->accent; case 4->trim; default->wall; };
        }
        if (mural==3) {
            int r=Math.max(1,half/3);
            if (x*x+(lift-r)*(lift-r)<=r*r) return accent;
            if (lift<=-x-1) return base;
            if (lift==-x) return trim;
            if (lift<=x-half-1) return accent;
            return wall;
        }
        int scale=Math.max(1,(half*2+1)/7);
        int px=Math.floorDiv(i-middle+scale*3/2,scale);
        int py=Math.floorDiv(-lift+scale*5/2,scale);
        if (px<0 || px>2 || py<0 || py>4) return wall;
        // Seven segments, top to bottom, with a different address for each seed.
        int mask=switch ((key>>>8)%10) {
            case 0 -> 119; case 1 -> 36; case 2 -> 93; case 3 -> 109; case 4 -> 46;
            case 5 -> 107; case 6 -> 123; case 7 -> 37; case 8 -> 127; default -> 111;
        };
        boolean lit=py%2==0 && (mask & 1<<(3*py/2))!=0;
        if (px!=1 && py<3) lit|=(mask & 1<<(px==0 ? 1 : 2))!=0;
        if (px!=1 && py>1) lit|=(mask & 1<<(px==0 ? 4 : 5))!=0;
        return lit ? accent : wall;
    }

    private void hipRoof() {
        Floor top=floors[n-1];
        int y=n*4;
        boolean mansard=style==5 && s.roof==0;
        for(int z=0;z<d;z++) for(int x=0;x<w;x++) {
            if (!top.has(x,z)) continue;
            int rise=8, side=0;
            for(int dir=0;dir<4;dir++) {
                int k=0;
                while (k<rise && top.has(x+(k+1)*DX[dir],z+(k+1)*DZ[dir])) k++;
                if (k<rise) { rise=k; side=dir; }
                if (k==0) p.set(x+DX[dir],y,z+DZ[dir],trim);
            }
            // Solid material at the ridge keeps thin, irregular roofs closed.
            boolean ridge=rise==8 || !top.has(x-(rise+1)*DX[side],z-(rise+1)*DZ[side]);
            if (mansard) {
                int height=Math.min(5,rise*2+2);
                // A steep eave with small dormers, below a shallow zinc top.
                p.fill(x,y+1,z,x,y+height,z,cap);
                if (rise==0 && (side&1)==0 && x%5==w/2%5 &&
                        top.exposed(x-1,z,side) && top.exposed(x+1,z,side)) {
                    p.set(x,y+1,z,glass); p.set(x,y+2,z,glass);
                    p.set(x,y+3,z,trim);
                    p.set(x,y+1,z+DZ[side],"smooth_quartz_slab");
                    p.set(x,y+3,z+DZ[side],"smooth_quartz_slab");
                }
                continue;
            }
            if (rise>0) p.set(x,y+rise,z,cap);
            String tile=ridge || !s.materials[3].isEmpty() ? cap :
                    HIP_STAIRS[style<18?style:style==19?7:style==23?14:15]+"[facing="+DIR[(side+2)%4]+"]";
            if (style==6 && s.materials[3].isEmpty() && (x%5==w/2%5 || x==0 || x==w-1)) tile=trim;
            p.set(x,y+rise+1,z,tile);
        }
    }

    private void rooftop(Core c) {
        int x=c.x,z=c.z,y=c.stories*4;
        Floor top=floors[c.stories-1];
        if (roof==2 && c.stories==n) {
            // Shift the chimney off the ridge, then locate the local roofline.
            int a=x+Math.min(2,w/7);
            while (a>x && !top.inside(a,z)) a--;
            int highest=y;
            for(int k=1;k<=10;k++) if (!p.get(a,y+k,z).equals("air")) highest=y+k;
            p.fill(a,y+1,z,a,highest+3,z,"bricks");
            p.set(a,highest+4,z,"brick_slab");
        } else if (roof==3) {
            int radius=2;
            if (top.has(x-3,z-3) && top.has(x+3,z+3)) radius=3;
            for(int h=0;h<radius;h++) {
                int r=radius-h;
                p.fill(x-r,y+1+h*2,z-r,x+r,y+1+h*2,z+r,h%2==0 ? wall : cap);
                p.fill(x-r,y+2+h*2,z-r,x+r,y+2+h*2,z+r,trim);
                if (s.lights) {
                    p.set(x,y+1+h*2,z-r,lamp); p.set(x,y+1+h*2,z+r,lamp);
                    p.set(x-r,y+1+h*2,z,lamp); p.set(x+r,y+1+h*2,z,lamp);
                }
            }
            int peak=y+radius*2+Math.min(10,4+c.stories/3);
            String mast = style==0 ? "gold_block" : style==13 ? "deepslate_tile_wall" : "iron_block";
            p.fill(x,y+radius*2+1,z,x,peak,z,mast);
            if (style==0) {
                for (int dir=0;dir<4;dir++) p.set(x+DX[dir],peak-1,z+DZ[dir],mast);
            } else p.set(x,peak+1,z,s.lights ? "end_rod" : "iron_bars");
        } else {
            // Compact service housing, roof vents and a skylight.
            p.fill(x-1,y+1,z-1,x+1,y+2,z+1,wall);
            p.fill(x-1,y+3,z-1,x+1,y+3,z+1,trim);
            p.set(x,y+3,z,lamp);
            if (roofAccess(c)) {
                door(x,y+1,z-1,0);
                p.set(x,y+1,z-2,"air");
                p.set(x,y+2,z-2,"air");
            } else {
                p.set(x,y+2,z-1,glass);
                p.set(x,y+1,z-1,accent);
            }
            if (top.inside(x+3,z)) {
                p.set(x+3,y+1,z,base);
                p.set(x+3,y+2,z,"iron_trapdoor");
            }
            if (roof==4 && top.inside(x-3,z)) {
                p.fill(x-3,y+1,z,x-3,y+3,z,"oak_log");
                p.fill(x-4,y+3,z-1,x-2,y+4,z+1,HEDGE);
                p.set(x-3,y+5,z,HEDGE);
            }
        }
    }

    private boolean roofAccess(Core c) {
        return c.stories>1 && roof!=3 && (roof!=2 || c.stories<n)
                && floors[c.stories-1].inside(c.x,c.z-2);
    }

    private void ladder(Core c) {
        int end=c.stories*4+(roofAccess(c) ? 2 : -1);
        // The shaft needs solid support even if the user picks a glass foundation.
        p.fill(c.x,1,c.z+1,c.x,end,c.z+1,"polished_andesite");
        p.fill(c.x,1,c.z,c.x,end,c.z,LADDER);
        for (int f=0;f<c.stories;f++) {
            int y=f*4;
            if (s.lights) p.set(c.x,y+3,c.z+1,lamp);
            // Keep the landing separate from the shaft so players can step off on every floor.
            if (floors[f].inside(c.x,c.z-1)) {
                p.set(c.x,y,c.z-1,accent);
                p.set(c.x,y+1,c.z-1,"air");
                p.set(c.x,y+2,c.z-1,"air");
            }
        }
    }

    private void door(int x,int y,int z,int dir) {
        String material=style==3 || style==7 || style==12 || style==13 ? "spruce_door" : "dark_oak_door";
        p.set(x,y,z,material+"[half=lower,facing="+DIR[dir]+"]");
        p.set(x,y+1,z,material+"[half=upper,facing="+DIR[dir]+"]");
    }

    private void entrance(int x) {
        Floor ground=floors[0];
        int z=0;
        while(z<d && !ground.has(x,z)) z++;
        if (z==d || !ground.inside(x,z+1)) return;
        door(x,1,z,0);
        p.set(x,3,z,lamp);
        if(s.porch==1){
            for(int t=1;t<=2;t++){p.set(x,1,z-t,"air");p.set(x,2,z-t,"air");}
            return;
        }
        for (int a=-2;a<=2;a++) {
            int u=x+a;
            if (!ground.exposed(u,z,0)) continue;
            if (Math.abs(a)==1) {
                p.set(u,1,z,glass); p.set(u,2,z,glass); p.set(u,3,z,trim);
            }
            for (int t=1;t<=2;t++) {
                if (ground.has(u,z-t)) continue;
                p.set(u,0,z-t,Math.abs(a)==2 ? trim : "smooth_stone");
                p.set(u,3,z-t,s.porch==2?glass:s.porch==3?base:t==2?trim:accent);
                if (Math.abs(a)==2) {
                    p.set(u,1,z-t,s.porch==3?base:t==1 ? trim : HEDGE);
                    p.set(u,2,z-t,s.porch==3?trim:t==1 ? trim : "air");
                } else {
                    p.set(u,1,z-t,"air"); p.set(u,2,z-t,"air");
                }
            }
        }
    }
}