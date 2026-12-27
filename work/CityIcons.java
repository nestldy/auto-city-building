package ru.gorod;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;
import java.util.Arrays;
import java.util.HashSet;
public class CityIcons {
    static final HashSet<String> missing=new HashSet<>();
    static int[] sample(String name) {
        int c=switch(name) {
            case "bricks" -> 0xb7614e;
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
            case "oxidized_copper" -> 0x43a48f;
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
            default -> { missing.add(name);yield 0xa2b4ba; }
        };
        int[] pixels=new int[256];Arrays.fill(pixels,0xff000000|c);return pixels;
    }

    static final int[] floors={6,6,6,5,4,5,2,2,11,7,5,4,2,6,4,5,10,7};
    static final int[] seeds={1,153,16,453,12,212,7,34,11,11,16,525,6,247,11,274,152,34};
    static final int[] widths={29,29,25,25,21,23,19,15,21,21,25,23,17,23,29,21,25,21};
    static final int[] depths={17,17,17,17,15,15,15,13,19,17,17,17,13,17,17,17,17,17};
    static final int size=96, ss=4;
    public static void main(String[] args) throws Exception {
        var target=new File("work/city/src/main/resources/assets/gorod/textures/gui");
        target.mkdirs();
        BufferedImage gallery=new BufferedImage(size*10,size*13,BufferedImage.TYPE_INT_ARGB);
        var g=gallery.createGraphics();g.setColor(new java.awt.Color(0x192331));g.fillRect(0,0,gallery.getWidth(),gallery.getHeight());
        var field=PreviewModel.class.getDeclaredField("depth");
        field.setAccessible(true);
        for(int i=0;i<122;i++){
            PreviewModel pv=new PreviewModel();
            Settings s=new Settings();
            Plan p=new Plan();
            boolean road=i>=18&&i<=22||i==121;
            if(i>=23&&i<121){
                s.mode=i<41?0:i<65?3:i<89?4:i<101?3:4;
                Catalog.pick(s,i<41?i-5:i<65?i-41:i<89?i-65:i<101?i-89+24:i-101+24);
                if(i==63||i==58)s.seed=2345;
                p=Projects.generate(s);
            } else 
            if(!road) {
                s.style=i;s.seed=seeds[i];s.floors=floors[i];s.width=widths[i];s.depth=depths[i];
                if(i==3)s.materials[0]="green_terracotta";
                if(i==4)s.materials[0]="light_blue_concrete";
                if(i==7)s.materials[0]="bricks";
                if(i==8)s.materials[2]="blue_stained_glass";
                if(i==17)s.materials[2]="lime_stained_glass";
                Buildings.generate(p,s);
            } else {
                s.mode=1;s.bend=i==121?5:i-18;s.walk=2;s.length=i==18?29:i==21?35:28;
                s.fixtures=i==18;s.trees=i==18;s.lights=i==18;s.marking=1;s.crosswalk=i==21||i==121;
                if(i==22)s.route=new int[]{0,14,19,25,19,39};
                Streets.generate(p,s);
            }
            int n=size*ss;
            double yaw=road?i==18?29:i==19?12:i==20?-12:i==22?-3:32:i>=41?23:28;
            double pitch=road?i==18?40:59:i==7?18:i>=89&&i<=100?26:i>=105&&i<=112?24:i>=65?48:i>=41?28:22;
            int[] rgb=pv.render(p,n,n,yaw,pitch,1.08,false,CityIcons::sample);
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
            g.drawImage(out,i%10*size,i/10*size,null);
        }
        g.dispose();
        ImageIO.write(gallery,"png",new File("work/pvtest/cityicons.png"));
        System.out.println("Missing "+missing);
    }
}

