package ru.gorod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.function.Function;

/**
 * Orthographic software renderer for the editor. Geometry is compiled once per plan.
 * The worker uses plain Java and has no access to the game world or graphics context.
 */
final class PreviewModel {
    private static final int RIGHT = 1, LEFT = 2, BACK = 4, FRONT = 8, TOP = 16;
    private static final int PAD = 3;
    private record Cube(float x, float y, float z, float w, float h, float d, int faces, int shade, Tile tile,int role) {}
    private final ArrayList<Cube> cubes = new ArrayList<>();
    private final HashMap<String, Tile> tiles = new HashMap<>();
    private Plan source;
    private Sequence tape,renderedTape;
    private int frame=-1,renderedFrame=-1,cut=Integer.MAX_VALUE,renderedCut;
    private byte[] ids=new byte[0],hits;
    private int[] cells=new int[0],cellHits;
    private int faceCell;
    int[] takeCells(){int[] r=cellHits;cellHits=null;return r;}
    private Rig rig;
    private final HashMap<Integer,Tile> timber=new HashMap<>();
    private boolean visible(int x,int y,int z,String block){
        return y<=cut&&(frame<0||tape==null||tape.cue(x,y,z,block)<=frame);
    }
    void frame(Sequence tape,int stage,int cut){
        this.tape=tape;this.frame=stage;this.cut=cut;
    }
    byte[] takeHits(){byte[] result=hits;hits=null;return result;}
    private int sizeX, sizeY, sizeZ, width, height, shadowStride;
    private float[] shadow;
    private int[] pixels = new int[0], smaller = new int[0];
    private float[] depth = new float[0];
    private float sy, cy, sp, cp, scale, middleX, middleY, markerX;

    private static int mix(int a, int b, int t) {
        int rb = (a & 0xff00ff) * (256 - t) + (b & 0xff00ff) * t;
        int g = (a & 0xff00) * (256 - t) + (b & 0xff00) * t;
        return 0xff000000 | ((rb >>> 8) & 0xff00ff) | ((g >>> 8) & 0xff00);
    }

    private static int light(int rgb, int scale) {
        return 0xff000000 | Math.min(255, ((rgb >>> 16) & 255) * scale >> 8) << 16
                | Math.min(255, ((rgb >>> 8) & 255) * scale >> 8) << 8
                | Math.min(255, (rgb & 255) * scale >> 8);
    }

    static int swatch(String state,Function<String,int[]> load){
        return new Tile(state,load).levels[0][0];
    }
    private static String resolve(String block, String state) {
        if (block.startsWith("waxed_")) block = block.substring(6);
        if (block.endsWith("_wood")) return block.replace("_wood", "_log");
        if (block.endsWith("_hyphae")) return block.replace("_hyphae", "_stem");
        if (block.endsWith("_door")) return block + (state.contains("half=upper") ? "_top" : "_bottom");
        if (block.endsWith("_pane")) return block.substring(0, block.length() - 5);
        if (block.endsWith("_carpet")) return block.replace("_carpet", "_wool");
        if (block.endsWith("_stairs") || block.endsWith("_slab") || block.endsWith("_wall")
                || block.endsWith("_fence")) {
            block = block.substring(0, block.lastIndexOf('_'));
            if (block.endsWith("brick") || block.endsWith("tile")) block += "s";
            if (block.matches("oak|birch|dark_oak|spruce|jungle|cherry|acacia|mangrove|warped|crimson|pale_oak"))
                block += "_planks";
        }
        return switch (block) {
            case "grass_block" -> "grass_block_top";
            case "smooth_quartz", "quartz", "quartz_block" -> "quartz_block_top";
            case "smooth_sandstone", "smooth_red_sandstone" -> block.substring(7) + "_top";
            case "dirt_path" -> "dirt_path_top";
            case "water" -> "water_still";
            case "snow_block" -> "snow";
            case "bamboo" -> "bamboo_stalk";
            case "purpur" -> "purpur_block";
            default -> block;
        };
    }

    private static final class Tile {
        final int[][] levels = new int[5][];
        final boolean glow, glass, join, full, bars;
        final int stair;
        final float left, right, bottom, top, front, back;

        Tile(String state, Function<String, int[]> load) {
            String name = state.split("\\[", 2)[0];
            glass = name.contains("glass");
            glow = name.contains("lantern") || name.contains("froglight") || name.contains("glowstone")
                    || name.contains("shroomlight") || name.equals("end_rod") || name.contains("torch");
            join = name.endsWith("_fence") || name.endsWith("_wall") || name.endsWith("_pane")
                    || name.equals("iron_bars");
            bars = name.equals("iron_bars");
            boolean thin = bars || name.endsWith("_pane");
            stair = !name.endsWith("_stairs") ? 0 : state.contains("facing=west") ? RIGHT
                    : state.contains("facing=east") ? LEFT : state.contains("facing=south") ? BACK : FRONT;
            float l = 0, r = 1, b = 0, t = 1, f = 0, a = 1;
            if (join || name.contains("chain") || name.equals("end_rod") || name.contains("torch")
                    || name.equals("lightning_rod")) {
                l = f = thin || !join ? .407f : name.endsWith("_wall") ? .22f : .335f;
                r = a = 1 - l;
            } else if (name.endsWith("_slab") && !state.contains("type=double")) {
                if (state.contains("type=top")) b = .5f;
                else t = .5f;
            } else if (name.endsWith("_carpet") || name.equals("snow") || name.equals("rail") || name.equals("lily_pad")) {
                t = .1f;
            } else if (name.endsWith("_door") || name.equals("ladder")) {
                if (state.contains("facing=west")) r = .2f;
                else if (state.contains("facing=east")) l = .8f;
                else if (state.contains("facing=south")) a = .2f;
                else f = .8f;
            } else if (name.endsWith("_trapdoor")) {
                if (state.contains("half=top")) b = .8f;
                else t = .2f;
            } else if (name.equals("lantern") || name.equals("soul_lantern")) {
                l = f = .25f; r = a = .75f;
                if (state.contains("hanging=true")) b = .36f;
                else t = .64f;
            }
            left = l; right = r; bottom = b; top = t; front = f; back = a;
            full = stair == 0 && r - l == 1 && t - b == 1 && a - f == 1;
            String tile = resolve(name, state);
            int[] rgb = load.apply(tile);
            if (rgb == null) rgb = load.apply(tile + "_side");
            if (rgb == null) rgb = load.apply(tile + "_top");
            boolean leaves = name.endsWith("_leaves");
            int base = glow ? 0xfff4be : glass ? 0x365770 : leaves ? 0x284834 : 0x9ca5b0;
            levels[4] = new int[256];
            for (int i = 0; i < 256; ++i) {
                int c = rgb == null ? 0 : rgb[i];
                int opacity = c >>> 24;
                if(name.equals("rail")){
                    int u=state.contains("east_west")?i/16:i%16;
                    c=u==2||u==3||u==12||u==13?0xdddddc:0x66544c;
                }else if (glass) {
                    if (name.contains("stained")) opacity = Math.max(105, opacity);
                    if (name.contains("black_") || name.startsWith("gray_")) opacity = Math.max(170, opacity);
                    c = mix(base, c, opacity);
                    int row = i / 16, col = i % 16;
                    if (row == 0 || col == 0) c = mix(c, 0x273b4d, 90);
                    if (row + col == 10 || row + col == 11) c = mix(c, 0xe7fbff, 50);
                } else if (leaves || name.equals("grass_block") || name.equals("water")) {
                    int tint = name.equals("water") ? 0x3c96cd : leaves ? switch(name){
                        case "cherry_leaves"->0xf29ab8;case "spruce_leaves"->0x417652;case "dark_oak_leaves"->0x456637;
                        case "flowering_azalea_leaves"->0x83a563;case "birch_leaves"->0x90b961;case "acacia_leaves"->0xabb646;
                        default->0x6daa60;
                    } : 0x8db75d;
                    c = mix(base, light(tint, Math.min(308, (c & 255) * 17 / 10)), opacity);
                } else c = mix(base, c, opacity);
                levels[4][i] = c;
            }
            // Mipmaps prevent alternating stripes and aliasing on distant towers.
            for (int level = 3; level >= 0; --level) {
                int n = 1 << level;
                int[] prev = levels[level + 1], out = levels[level] = new int[n * n];
                for (int j = 0; j < n; ++j) for (int i = 0; i < n; ++i) {
                    int k = j * n * 4 + 2 * i;
                    out[j * n + i] = mix(mix(prev[k], prev[k + 1], 128),
                            mix(prev[k + 2 * n], prev[k + 2 * n + 1], 128), 128);
                }
            }
        }
    }

    private void compile(Plan plan, Function<String, int[]> load) {
        cubes.clear();
        int minX = plan.minX(), minY = plan.minY(), minZ = plan.minZ();
        sizeX = plan.maxX() - minX + 1;
        sizeY = plan.maxY() - minY + 1;
        sizeZ = plan.maxZ() - minZ + 1;
        int first = 0, last = sizeX - 1;
        while (first < sizeX && plan.get(first + minX, minY, minZ).equals("air")) first++;
        while (last >= 0 && plan.get(last + minX, minY, minZ).equals("air")) last--;
        // From the north, looking south, east (+X in Minecraft) is screen-left.
        int maxX = plan.maxX();
        markerX = (sizeX - first - last - 1) * .5f;
        int row = sizeX + 2, layer = row * (sizeZ + 2);
        // A one-cell border lets us query neighbours without special cases at edges.
        byte[] space = new byte[layer * (sizeY + 2)];
        shadowStride = sizeX + PAD * 2 + sizeY / 2 + 2;
        shadow = new float[shadowStride * (sizeZ + PAD * 2 + sizeY / 2 + 2)];
        plan.forEach((x, y, z, block) -> {
            if (block.equals("air")||!visible(x,y,z,block)) return;
            Tile tile = tiles.computeIfAbsent(block, key -> new Tile(key, load));
            int i = maxX - x, j = y - minY, k = z - minZ;
            space[i + 1 + (k + 1) * row + (j + 1) * layer] = (byte) (tile.full ? 2 : 1);
            int s = i + PAD + (int) (.38f * j) + shadowStride * (k + PAD + (int) (.26f * j));
            shadow[s] = Math.max(shadow[s], .9f - .5f * j / sizeY);
        });
        if (Thread.currentThread().isInterrupted()) return;
        plan.forEach((x, y, z, block) -> {
            if (block.equals("air")||!visible(x,y,z,block)) return;
            Tile tile = tiles.get(block);
            int i = maxX - x, j = y - minY, k = z - minZ;
            int p = i + 1 + (k + 1) * row + (j + 1) * layer;
            int faces = 0, shade = 0;
            if (tile.right < 1 || space[p + 1] < 2) faces |= RIGHT;
            if (tile.left > 0 || space[p - 1] < 2) faces |= LEFT;
            if (tile.back < 1 || space[p + row] < 2) faces |= BACK;
            if (tile.front > 0 || space[p - row] < 2) faces |= FRONT;
            if (tile.top < 1 || space[p + layer] < 2) faces |= TOP;
            if (faces == 0) return;
            if (space[p + layer + 1] > 0) shade |= RIGHT;
            if (space[p + layer - 1] > 0) shade |= LEFT;
            if (space[p + layer + row] > 0) shade |= BACK;
            if (space[p + layer - row] > 0) shade |= FRONT;
            if ((faces & TOP) != 0) {
                // Trace toward the sun in the same direction as the cast ground shadow.
                for (int dy = 1; dy + j < sizeY; ++dy) {
                    int dx = (int) (.38f * dy + .5f), dz = (int) (.26f * dy + .5f);
                    if (dx > i || dz > k) break;
                    if (space[p + layer * dy - dx - dz * row] == 2) {
                        shade |= TOP;
                        break;
                    }
                }
            }
            float x0 = tile.join && space[p - 1] > 0 ? 0 : tile.left;
            float x1 = tile.join && space[p + 1] > 0 ? 1 : tile.right;
            float z0 = tile.join && space[p - row] > 0 ? 0 : tile.front;
            float z1 = tile.join && space[p + row] > 0 ? 1 : tile.back;
            float left = i + x0 - sizeX * .5f, front = k + z0 - sizeZ * .5f;
            int role=plan.role(x,y,z);
            if(role<0&&block.contains("stairs")&&(y>=sizeY-12&&y>=4))role=3;
            if(role<0&&block.contains("slab")&&y>0)role=1;
            if(role<0&&block.contains("glass"))role=2;
            
            if (tile.stair != 0) {
                cubes.add(new Cube(left, j, front, 1, .5f, 1, faces | TOP, shade, tile, role));
                boolean acrossX = tile.stair == RIGHT || tile.stair == LEFT;
                cubes.add(new Cube(left + (tile.stair == RIGHT ? .5f : 0), j + .5f,
                        front + (tile.stair == BACK ? .5f : 0), acrossX ? .5f : 1, .5f,
                        acrossX ? 1 : .5f, LEFT | RIGHT | FRONT | BACK | TOP, shade, tile, role));
            } else {
                cubes.add(new Cube(left, j + tile.bottom, front, x1 - x0, tile.top - tile.bottom,
                        z1 - z0, faces, shade, tile, role));
            }
        });
        // Blur the projected ground shadow independently of camera rotation.
        float[] tmp = new float[shadow.length];
        for (int n = 0; n < 2; ++n) {
            for (int i = 1; i < shadow.length - 1; i++)
                tmp[i] = (shadow[i - 1] + shadow[i] * 2 + shadow[i + 1]) * .25f;
            for (int i = shadowStride; i < shadow.length - shadowStride; i++)
                shadow[i] = (tmp[i - shadowStride] + tmp[i] * 2 + tmp[i + shadowStride]) * .25f;
        }
        if(source!=plan)rig=null;
        if(tape!=null&&frame>=0&&tape.level(frame)>0){
            if(rig==null)rig=new Rig(plan.runs);
            rig.draw(tape.level(frame),(x,y,z,w,h,d,rgb)->{
                Tile tile=timber.computeIfAbsent(rgb,id->new Tile("oak_planks",key->{
                    int[] c=new int[256];Arrays.fill(c,0xff000000|id);return c;
                }));
                cubes.add(new Cube(maxX+1-x-w-sizeX*.5f,y,z-minZ-sizeZ*.5f,w,h,d,31,0,tile,-1));
            });
        }
        renderedFrame=frame;renderedTape=tape;renderedCut=cut;
        source = plan;
    }

    int[] render(Plan plan, int w, int h, double yaw, double pitch, double zoom, boolean smooth,
                 Function<String, int[]> load) {
        if (source != plan||frame!=renderedFrame||tape!=renderedTape||cut!=renderedCut) compile(plan, load);
        if (Thread.currentThread().isInterrupted()) return null;
        int ss = smooth ? 2 : 1;
        width = w * ss;
        height = h * ss;
        int total = width * height;
        if (pixels.length < total) {
            pixels = new int[total];
            depth = new float[total];
        }
        Arrays.fill(depth, 0, total, -Float.MAX_VALUE);
        if(frame==-2){
            if(cells.length<total)cells=new int[total];
            else Arrays.fill(cells,0,total,0);
        }
        if(ids.length<total)ids=new byte[total];
        else Arrays.fill(ids,0,total,(byte)0);
        sy = (float) Math.sin(Math.toRadians(yaw)); cy = (float) Math.cos(Math.toRadians(yaw));
        double p = Math.toRadians(Math.clamp(pitch, 2, 89.9));
        sp = (float) Math.sin(p); cp = (float) Math.cos(p);
        float span = sizeX * Math.abs(cy) + sizeZ * Math.abs(sy);
        float rise = sizeY * cp + (sizeX * Math.abs(sy) + sizeZ * Math.abs(cy)) * sp;
        float headroom=0;
        if(tape!=null&&frame>=0){
            for(var t:tape.scene.tracks())if(t.type()==Plant.TOWER)headroom=Math.max(headroom,t.height()+8-sizeY);
            rise+=headroom*cp+10*sp;span+=headroom>0?24:6;
        }
        scale = (float) (Math.min(width * .86f / span, height * .805f / rise) * Math.clamp(zoom, .05, 32));
        middleX = width * .5f;
        middleY = height * .49f + (sizeY+headroom) * cp * scale * .5f;
        if(frame==-3)Arrays.fill(pixels,0,total,0);else floor(ss);
        int side = sy >= 0 ? RIGHT : LEFT;
        int wall = cy >= 0 ? FRONT : BACK;
        for (Cube c : cubes) {
            if(frame==-2){
                int col=plan.maxX()-(int)Math.floor(c.x+c.w*.5f+sizeX*.5f);
                int row=plan.minZ()+(int)Math.floor(c.z+c.d*.5f+sizeZ*.5f);
                faceCell=1+((col+512)<<10)+(row+512);
            }
            float x = middleX + scale * (cy * c.x + sy * c.z);
            float y = middleY + scale * (sp * (sy * c.x - cy * c.z) - cp * (c.y + c.h));
            float d = cp * (sy * c.x - cy * c.z) + sp * (c.y + c.h);
            if (x + 2 * scale < 0 || x - 2 * scale > width || y + 3 * scale < 0 || y - 2 * scale > height) continue;
            float ux = scale * cy * c.w, uy = scale * sp * sy * c.w, ud = cp * sy * c.w;
            float vx = scale * sy * c.d, vy = -scale * sp * cy * c.d, vd = -cp * cy * c.d;
            float dy = cp * scale * c.h, dd = -sp * c.h;
            if ((c.faces & TOP) != 0)
                face(c, TOP, x, y, d, ux, uy, ud, vx, vy, vd, 267);
            if ((c.faces & wall) != 0) {
                int off = wall == FRONT ? 0 : 1;
                face(c, wall, x + vx * off, y + vy * off, d + vd * off,
                        ux, uy, ud, 0, dy, dd, wall == FRONT ? 242 : 204);
            }
            if ((c.faces & side) != 0) {
                int off = side == LEFT ? 0 : 1;
                face(c, side, x + ux * off, y + uy * off, d + ud * off,
                        vx, vy, vd, 0, dy, dd, side == RIGHT ? 171 : 220);
            }
        }
        if(tape!=null&&frame>=0){
            float ox=plan.maxX()+1-sizeX*.5f,oz=plan.minZ()+sizeZ*.5f;
            Equipment.render(tape.scene,frame,(a,b,c,d,rgb)->{
                float px=ox-a.x(),pz=a.z()-oz;
                float xx=middleX+scale*(cy*px+sy*pz),yy=middleY+scale*(sp*(sy*px-cy*pz)-cp*a.y());
                float dep=cp*(sy*px-cy*pz)+sp*a.y();
                float ax=a.x()-b.x(),az=b.z()-a.z(),ay=b.y()-a.y();
                float bx=a.x()-d.x(),bz=d.z()-a.z(),by=d.y()-a.y();
                float X=scale*(cy*ax+sy*az),Y=scale*(sp*(sy*ax-cy*az)-cp*ay);
                float U=scale*(cy*bx+sy*bz),V=scale*(sp*(sy*bx-cy*bz)-cp*by);
                if(Math.abs(X*V-Y*U)<.01f)return;
                Tile tile=timber.computeIfAbsent(rgb,id->new Tile("oak_planks",key->{
                    int[] buf=new int[256];Arrays.fill(buf,0xff000000|id);return buf;
                }));
                face(new Cube(0,0,0,1,1,1,31,0,tile,-1),TOP,xx,yy,dep,X,Y,cp*(sy*ax-cy*az)+sp*ay,U,V,cp*(sy*bx-cy*bz)+sp*by,256);
            });
        }
        if(frame==-2){
            cellHits=new int[w*h];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)cellHits[y*w+x]=cells[y*ss*width+x*ss];
        }
        if(frame==-3){
            for(int i=0;i<total;i++)if(pixels[i]!=0)pixels[i]=(pixels[i]&0xffffff)|0xb8000000;
            hits=null;return pixels;
        }
        hits=new byte[w*h];
        if (!smooth){System.arraycopy(ids,0,hits,0,w*h);return pixels;}
        if (smaller.length < w * h) smaller = new int[w * h];
        for (int y = 0; y < h; ++y) for (int x = 0; x < w; ++x) {
            int i = 2 * y * width + 2 * x;
            hits[y*w+x]=ids[i];
            smaller[y * w + x] = mix(mix(pixels[i], pixels[i + 1], 128),
                    mix(pixels[i + width], pixels[i + width + 1], 128), 128);
        }
        return smaller;
    }

    private void face(Cube cube, int normal, float x, float y, float d,
                      float ux, float uy, float ud, float vx, float vy, float vd, int lum) {
        float det = ux * vy - uy * vx;
        float area = Math.abs(det);
        if (area < .005f) return;
        int left = Math.max(0, (int) (x + Math.min(0, ux) + Math.min(0, vx)));
        int right = Math.min(width, 1 + (int) (x + Math.max(0, ux) + Math.max(0, vx)));
        int top = Math.max(0, (int) (y + Math.min(0, uy) + Math.min(0, vy)));
        int bottom = Math.min(height, 1 + (int) (y + Math.max(0, uy) + Math.max(0, vy)));
        if (right <= left || bottom <= top) return;
        int level = area >= 175 ? 4 : area >= 43 ? 3 : area >= 11 ? 2 : area >= 3 ? 1 : 0;
        int n = 1 << level;
        int[] tex = cube.tile.levels[level];
        if (cube.tile.glow) lum = 300;
        else if (cube.tile.glass) lum += (int) (42 * cube.y / sizeY) - 22;
        boolean occluded = (cube.shade & normal) != 0 && !cube.tile.glow;
        if (occluded && normal == TOP) {
            lum -= 72;
            occluded = false;
        }
        float du = vy / det, dv = -uy / det;
        for (int j = top; j < bottom; ++j) {
            float u = ((left + .5f - x) * vy - (j + .5f - y) * vx) / det;
            float v = ((j + .5f - y) * ux - (left + .5f - x) * uy) / det;
            int pos = j * width + left;
            for (int i = left; i < right; ++i, ++pos, u += du, v += dv) {
                if (u < -.0001f || u > 1.0001f || v < -.0001f || v > 1.0001f) continue;
                float test = d + ud * u + vd * v;
                if (test <= depth[pos]) continue;
                if (cube.tile.bars && area > 25 && normal != TOP && v > .14f && v < .9f
                        && Math.abs(u - .5f) > .08f && u > .09f && u < .91f) continue;
                int col = tex[Math.min(n - 1, (int) (v * n)) * n + Math.min(n - 1, (int) (u * n))];
                int l = occluded ? lum - (int) (60 - 35 * v) : lum;
                pixels[pos] = light(col, l);
                depth[pos] = test;ids[pos]=(byte)(cube.role+1);if(frame==-2)cells[pos]=faceCell;
            }
        }
    }

    private void floor(int ss) {
        float step = 4;
        while (step * scale < 23 * ss) step *= 2;
        while (step * scale > 76 * ss && step > 1) step *= .5f;
        float line = Math.max(.001f, .8f * ss / (scale * sp));
        float mark = Math.clamp(12 * ss / scale, 1, Math.max(2, sizeX * .14f));
        float reach = Math.max(sizeX, sizeZ) * .75f + .38f * Math.min(sizeY, 100);
        float fade = 1f / (reach * reach);
        for (int y = 0; y < height; ++y) {
            float zz = (y + .5f - middleY) / (scale * sp);
            float vertical = (float) y / height;
            int base = mix(0x202534, 0x0a0e17, (int) (vertical * 225));
            int pos = y * width;
            for (int x = 0; x < width; ++x, ++pos) {
                float xx = (x + .5f - middleX) / scale;
                float i = cy * xx + sy * zz, k = sy * xx - cy * zz;
                float distance = (x - middleX) / width;
                float weight = Math.max(0, 1 - (i * i + k * k) * fade);
                int color = mix(base, 0x050b12, (int) (distance * distance * 264));
                if (weight > 0) {
                    float a = Math.abs(i - Math.round(i / step) * step);
                    float b = Math.abs(k - Math.round(k / step) * step);
                    float grid = Math.max(0, 1 - Math.min(a, b) / line);
                    color = mix(color, 0x586e9a, (int) (weight * (8 + 55 * grid)));
                }
                float sx = i + sizeX * .5f + PAD - .5f, sz = k + sizeZ * .5f + PAD - .5f;
                int ix = (int) sx, iz = (int) sz;
                int idx = iz * shadowStride + ix;
                if (sx >= 0 && sz >= 0 && ix < shadowStride - 1 && idx + shadowStride + 1 < shadow.length) {
                    float dx = sx - ix, dz = sz - iz;
                    float lo = shadow[idx] * (1 - dx) + shadow[idx + 1] * dx;
                    float hi = shadow[idx + shadowStride] * (1 - dx) + shadow[idx + shadowStride + 1] * dx;
                    color = mix(color, 0x010407, (int) (232 * (lo * (1 - dz) + hi * dz)));
                }
                float front = -k - sizeZ * .5f;
                if (front > mark * .5f && front < mark * 1.6f && Math.abs(i - markerX) < (front - mark * .5f) * .64f)
                    color = 0xff6985ff;
                pixels[pos] = color;
            }
        }
    }
}