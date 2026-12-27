package ru.gorod;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import java.util.Arrays;
import java.util.HashSet;
public class DesignIcons19 {
    static final HashSet<String> missing=new HashSet<>();
    static int[] sample(String name) {
        if(name.endsWith("_fence"))name=name.replace("_fence","_log");
        int c=switch(name) {
            case "purple_wool"->0x803caa;case "gray_wool"->0x484952;case "orange_wool"->0xf07523;
            case "light_gray_wool"->0xa3a59e;case "mangrove_planks"->0x79332c;case "potted_bamboo"->0x7d9046;
            case "lantern"->0xffb954;case "water_cauldron"->0x435670;case "gravel"->0x8c8584;case "stone_pressure_plate"->0x87878a;
            case "magenta_terracotta"->0xa25772;case "pink_stained_glass"->0xd47882;case "glowstone"->0xd09b52;case "carved_pumpkin"->0xe98731;case "red_tulip"->0xef5b4b;
            case "white_tulip"->0xfef5ef;
            case "allium"->0xca6eef;
            case "mangrove_leaves", "dark_oak_leaves","spruce_leaves","acacia_leaves","jungle_leaves"->0x959595; case "acacia_log","jungle_log","mangrove_log"->0x845d43; case "mossy_cobblestone"->0x718365; case "bricks" -> 0xb7614e;
            case "sandstone_top","cut_sandstone","sandstone","chiseled_sandstone" -> 0xe7ce93;
            case "white_terracotta" -> 0xe2bfb1;
            case "white_concrete","white_wool" -> 0xe9f3f5;
            case "quartz_block_top","quartz_pillar","chiseled_quartz_block","bone_block" -> 0xf6f1e5;
            case "dark_prismarine" -> 0x417574;
            case "yellow_concrete","gold_block" -> 0xffc333;
            case "gray_concrete","gray_terracotta","black_concrete" -> 0x3e4c60;
            case "deepslate_bricks","deepslate_tiles","polished_deepslate","polished_blackstone","polished_blackstone_bricks" -> 0x313d4d;
            case "stone","stone_bricks","cobblestone","mossy_stone_bricks","polished_andesite","andesite","polished_basalt" -> 0x87929e;
            case "iron_bars","iron_trapdoor","iron_block","smooth_stone","polished_diorite" -> 0xb7c2ce;
            case "smooth_stone_slab_side","light_gray_concrete" -> 0xc3bfb9;
            case "light_gray_terracotta" -> 0x97857c;
            case "gray_stained_glass","black_stained_glass","tinted_glass" -> 0x2d4d64;
            case "glass","light_gray_stained_glass" -> 0x4a748d;
            case "blue_stained_glass" -> 0x3973bf;
            case "light_blue_stained_glass","white_stained_glass" -> 0x5ca7dc;
            case "cyan_stained_glass" -> 0x2eacc0;
            case "light_blue_concrete" -> 0x84bcea;
            case "cyan_concrete","warped_planks" -> 0x1d8a92;
            case "cyan_terracotta" -> 0x6a8b8b;
            case "red_concrete","red_terracotta" -> 0xbc483a;
            case "blue_terracotta" -> 0x49527d;
            case "orange_terracotta","cut_copper","copper_block" -> 0xd56d39;
            case "yellow_terracotta","birch_planks" -> 0xd5a64c;
            case "green_terracotta","lime_stained_glass" -> 0x8a9e55;
            case "pink_concrete" -> 0xed8599;
            case "brown_terracotta","spruce_planks","stripped_spruce_log" -> 0x856042;
            case "dark_oak_planks" -> 0x9a5743;
            case "dark_oak_log","stripped_dark_oak_log","dark_oak_door_top","dark_oak_door_bottom" -> 0x614639;
            case "oak_planks","oak_log","stripped_oak_log","ladder","spruce_door_top","spruce_door_bottom" -> 0xb7885a;
            case "birch_log","stripped_birch_log" -> 0xe2cb98;
            case "sea_lantern","end_rod","ochre_froglight" -> 0xfff5cc;
            case "oak_leaves","azalea_leaves","birch_leaves","grass_block_top" -> 0x959595;
            case "polished_granite","mud_bricks" -> 0xb77561;
            case "moss_block" -> 0x8aba65;
            case "tuff_bricks","polished_tuff" -> 0x676863;
            case "cyan_wool" -> 0x208e92;
            case "green_concrete","green_wool" -> 0x497331;
            case "lime_concrete","lime_terracotta" -> 0x69ac3b;
            case "magenta_concrete" -> 0xce31a9;
            case "blue_concrete","blue_wool" -> 0x355690;
            case "red_wool" -> 0xd13837;
            case "yellow_wool" -> 0xf6be2f;
            case "orange_concrete" -> 0xe76f18;
            case "spruce_log","stripped_spruce_wood" -> 0x594329;
            case "granite" -> 0x936656;
            case "cherry_leaves" -> 0xf5aacd;
            case "oxidized_copper","oxidized_cut_copper" -> 0x43a48f;
            case "flowering_azalea_leaves" -> 0xc3acdf;
            case "bookshelf" -> 0xbd7454;
            case "light_blue_terracotta" -> 0x7d7fa6;
            case "pink_terracotta" -> 0xbb7667;
            case "waxed_cut_copper" -> 0xc36e47;
            case "packed_ice" -> 0xa2c9f6;
            case "crimson_planks" -> 0x723448;
            case "blue_stained_glass_pane" -> 0x275782;
            case "black_wool" -> 0x151921;
            case "red_terracotta_bricks" -> 0xa24628;
            case "slime_block" -> 0x70cc51;
            case "hay_block","hay_block_side" -> 0xdbb529;
            case "melon","melon_side" -> 0x60ae30;
            case "pumpkin","pumpkin_side" -> 0xd78033;
            case "obsidian" -> 0x221b36;
            case "shroomlight" -> 0xff9d46;
            case "emerald_block" -> 0x26c756;
            case "rail","stone_button" -> 0x98969b;
            case "pink_wool" -> 0xe589b5;
            case "light_blue_wool" -> 0x349dcc;
            case "amethyst_block" -> 0x906bd5;
            case "red_mushroom_block" -> 0xbd3728;
            case "oak_pressure_plate" -> 0xc4955b;
            case "spruce_trapdoor","cherry_log","note_block","brown_wool" -> 0x794635;
            case "terracotta" -> 0x9a5c43;
            case "oak_trapdoor" -> 0x9d7642;
            case "potted_poppy" -> 0xb54b42;
            case "potted_fern" -> 0x5c773b;
            case "lightning_rod" -> 0xc36d46;
            default -> { missing.add(name);yield 0xa2b4ba; }
        };
        int[] pixels=new int[256];Arrays.fill(pixels,0xff000000|c);return pixels;
    }

    static final int[] floors={6,6,6,5,4,5,2,2,11,7,5,4,2,6,4,5,10,7};
    static final int[] seeds={1,153,16,453,12,212,7,34,11,11,16,525,6,247,11,274,152,34};
    static final int[] widths={29,29,25,25,21,23,19,15,21,21,25,23,17,23,29,21,25,21};
    static final int[] depths={17,17,17,17,15,15,15,13,19,17,17,17,13,17,17,17,17,17};
    static final int size=Integer.getInteger("iconSize",512), ss=2;
    public static void main(String[] args) throws Exception {
        var target=new File("city/src/main/resources/assets/gorod/textures/"+(size==512?"gui_hd":"gui"));
        target.mkdirs();
        BufferedImage gallery=new BufferedImage(size*8,size*6,BufferedImage.TYPE_INT_ARGB);
        var g=gallery.createGraphics();g.setColor(new java.awt.Color(0x192331));g.fillRect(0,0,gallery.getWidth(),gallery.getHeight());
        var field=PreviewModel.class.getDeclaredField("depth");
        field.setAccessible(true);
        boolean[] done=new boolean[Designs.ICONS];int max=0;
        for(int mode:new int[]{0,3,4,1,2,6})for(int id=0;id<(mode==6?9:mode==2?1:Catalog.items(mode).length);id++)for(int v=0;v<(mode==6?1:mode==2?8:4);v++){
            int i=mode==6?552+id:Designs.art(mode,id,v);
            if(done[i])throw new AssertionError("icon collision "+i);
            done[i]=true;
            PreviewModel pv=new PreviewModel();
            Settings s=Catalog.fresh(mode==6?0:mode,3257);
            Plan p=new Plan();
            if(mode==6){
                p.fill(0,0,0,24,0,20,"smooth_stone");
                s.court=id;Courts.add(p,s,0,0,25,21);
            }else{
                Designs.select(s,id,v);
                p=Projects.generate(s);
            }
            if(p.size()>max){max=p.size();System.out.println("Largest "+mode+"/"+id+" v"+v+" = "+max);}
            if(p.size()>=260000)throw new AssertionError("oversize "+mode+"/"+id+" "+v);
            int n=size*ss;
            double yaw=mode==1?21:mode==2?16:mode==0?25:24;
            double pitch=mode==6?55:mode==2?44:mode==1?53:mode==4?id>=28&&id<=35?20:43:mode==0?s.group()?32:17:23;
            int[] rgb=pv.render(p,n,n,yaw,pitch,1.08,false,DesignIcons19::sample);
            float[] zbuf=(float[])field.get(pv);
            var out=new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
            for(int y=0;y<size;y++)for(int x=0;x<size;x++){
                int r=0,gg=0,b=0,a=0;
                for(int yy=0;yy<ss;yy++)for(int xx=0;xx<ss;xx++){
                    int k=(ss*y+yy)*n+ss*x+xx;
                    if(zbuf[k]==-Float.MAX_VALUE)continue;
                    r+=rgb[k]>>16&255;gg+=rgb[k]>>8&255;b+=rgb[k]&255;a++;
                }
                if(a>0)out.setRGB(x,y,((a*255/(ss*ss))<<24)|((r/a)<<16)|((gg/a)<<8)|b/a);
            }
            ImageIO.write(out,"png",new File(target,"style_"+i+".png"));
            if(size==512)java.nio.file.Files.writeString(new File(target,"style_"+i+".png.mcmeta").toPath(),"{\"texture\":{\"blur\":true,\"clamp\":true}}");
            if(i>=514&&i<=560)g.drawImage(out,(i-514)%8*size,(i-514)/8*size,null);
        }
        for(int i=0;i<done.length;i++)if(!done[i]&&(i<122||i>=514))throw new AssertionError("missing "+i);
        g.dispose();
        ImageIO.write(gallery,"png",new File("designs19-"+size+".png"));
        System.out.println("Missing "+missing);
    }
}




