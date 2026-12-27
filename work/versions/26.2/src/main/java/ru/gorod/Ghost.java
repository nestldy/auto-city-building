package ru.gorod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

/** Camera-relative placement hologram. A move or quarter turn reuses the entire local mesh. */
final class Ghost {
    private static Plan source;
    private static Mesh cached;
    private static volatile Placement current;

    private record Placement(Mesh mesh, BlockPos origin, int turn) {}

    static void init() {
        // This event runs inside the active main render pass, with a prepared matrix stack.
        LevelRenderEvents.COLLECT_SUBMITS.register(Ghost::render);
    }

    static void show(Plan plan, BlockPos origin, int rot,boolean outline) {
        if (plan == null || plan.size() == 0 || origin == null) {
            hide();
            return;
        }
        if (source != plan) {
            cached = new Mesh(plan,outline);
            source = plan;
        }
        current = new Placement(cached, origin.immutable(), rot & 3);
    }

    private static volatile List<Face> sidewalk=List.of();
    private static volatile List<Face> closure=List.of();
    static void paving(java.util.Set<Seams.Cell> cells){sidewalk=ribbons(cells,1.035f,0xaf31efcf);}
    static void closure(java.util.Set<Seams.Cell> cells){closure=ribbons(cells,1.062f,0xc5ff9f3c);}
    private static List<Face> ribbons(java.util.Set<Seams.Cell> cells,float height,int color){
        if(cells.isEmpty())return List.of();
        var rows=new java.util.TreeMap<Integer,java.util.TreeSet<Integer>>();
        for(var c:cells)rows.computeIfAbsent(c.z(),k->new java.util.TreeSet<>()).add(c.x());
        List<Face> out=new ArrayList<>();
        rows.forEach((z,xs)->{
            int x0=xs.first(),last=x0;
            for(int x:xs){
                if(x>last+1){out.add(new Face(x0,height,z,last-x0+1,0,1,color));x0=x;}
                last=x;
            }
            out.add(new Face(x0,height,z,last-x0+1,0,1,color));
        });
        return out;
    }
    static record Box(float x,float y,float z,float w,float h,float d,int color){}
    private static volatile List<Line> marks=List.of();
    static void mark(List<Box> boxes){
        var lines=new ArrayList<Line>();
        for(var b:boxes)for(int i=0;i<2;i++)for(int j=0;j<2;j++){
            lines.add(new Line(b.x,b.y+i*b.h,b.z+j*b.d,b.w,0,0,b.color,3));
            lines.add(new Line(b.x+i*b.w,b.y,b.z+j*b.d,0,b.h,0,b.color,3));
            lines.add(new Line(b.x+i*b.w,b.y+j*b.h,b.z,0,0,b.d,b.color,3));
        }
        marks=lines;
    }
    private static volatile List<Line> forestEdge=List.of(),circle=List.of();
    private static final Mesh empty=new Mesh();

    static void forest(Plan trees,BlockPos origin,java.util.Map<Long,BlockPos> selection){
        if(trees!=null&&trees.size()>0)show(trees,origin,0,false);
        else current=new Placement(empty,origin,0);
        // Combine adjacent cells of equal height. Only the outside of the painted area gets a stroke.
        List<Face> fill=new ArrayList<>();
        List<Line> edge=new ArrayList<>();
        for(BlockPos a:selection.values()){
            int u=a.getX(),v=a.getZ(),x=u-origin.getX(),z=v-origin.getZ();
            float y=a.getY()-origin.getY()+1.045f;
            BlockPos left=selection.get(BlockPos.asLong(u-1,0,v));
            if(left==null||left.getY()!=a.getY()){
                int n=1;
                for(BlockPos b;(b=selection.get(BlockPos.asLong(u+n,0,v)))!=null&&b.getY()==a.getY();n++){}
                fill.add(new Face(x,y,z,n,0,1,trees==null?0x6935efc2:0x3035efc2));
            }
            int ink=0xff4cffe2;
            if(left==null)edge.add(new Line(x,y,z,0,0,1,ink,3));
            if(!selection.containsKey(BlockPos.asLong(u+1,0,v)))edge.add(new Line(x+1,y,z,0,0,1,ink,3));
            if(!selection.containsKey(BlockPos.asLong(u,0,v-1)))edge.add(new Line(x,y,z,1,0,0,ink,3));
            if(!selection.containsKey(BlockPos.asLong(u,0,v+1)))edge.add(new Line(x,y,z+1,1,0,0,ink,3));
        }
        sidewalk=fill;forestEdge=edge;circle=List.of();
    }
    static void brush(BlockPos centre,int radius,boolean erase,net.minecraft.world.level.Level world){
        Placement place=current;
        if(centre==null||place==null){circle=List.of();return;}
        var p=place.origin;
        int n=Math.max(64,radius*6);
        float px=0,py=0,pz=0;
        var lines=new ArrayList<Line>(n);
        for(int i=0;i<=n;i++){
            double a=2*Math.PI*i/n;
            float x=(float)(centre.getX()-p.getX()+.5+Math.cos(a)*(radius+.4));
            float z=(float)(centre.getZ()-p.getZ()+.5+Math.sin(a)*(radius+.4));
            BlockPos at=ForestLand.ground(world,p.getX()+(int)Math.floor(x),p.getZ()+(int)Math.floor(z));
            float y=(at==null?centre:at).getY()-p.getY()+1.095f;
            if(i>0)lines.add(new Line(px,py,pz,x-px,y-py,z-pz,erase?0xffff9461:0xfffaffbc,3.8f));
            px=x;py=y;pz=z;
        }
        circle=lines;
    }

    static void hide() {
        forestEdge=circle=List.of();
        marks=List.of();
        sidewalk=closure=List.of();
        current = null;
        cached = null;
        source = null;
    }

    private static void render(LevelRenderContext context) {
        Placement placement = current;
        if (placement == null) return;
        BlockPos at = placement.origin;
        Vec3 eye = context.levelState().cameraRenderState.pos;
        PoseStack matrices = context.poseStack();
        if (matrices == null || eye == null) return;
        matrices.pushPose();
        try {
            // Rotating around the centre of block (0,0) keeps negative axes on the exact voxel grid.
            matrices.translate(at.getX()+0.5-eye.x, at.getY()-eye.y, at.getZ()+0.5-eye.z);
            matrices.mulPose(Axis.YN.rotationDegrees(90f * placement.turn));
            matrices.translate(-0.5f, 0, -0.5f);
            // Transform the eye back to the plan's coordinates. Reject back-facing strips
            // before allocating vertices and sorting the translucent quads.
            double ex = eye.x-at.getX()-0.5, ez = eye.z-at.getZ()-0.5;
            double x = switch(placement.turn) { case 1->ez; case 2->-ex; case 3->-ez; default->ex; };
            double z = switch(placement.turn) { case 1->-ex; case 2->-ez; case 3->ex; default->ez; };
            double y = eye.y-at.getY();
            var walks=sidewalk;
            var ends=closure;
            var markers=marks;
            var forest=forestEdge;
            var brush=circle;
            context.submitNodeCollector().submitCustomGeometry(matrices,RenderTypes.debugFilledBox(),(pose,fill)->{
                for (Face f : placement.mesh.faces) if (f.visible(x+0.5,y,z+0.5)) f.draw(pose, fill);
                for (Face f : walks) f.draw(pose,fill);
                for (Face f : ends) f.draw(pose,fill);
            });
            context.submitNodeCollector().submitCustomGeometry(matrices,RenderTypes.linesTranslucent(),(pose,edge)->{
                for (Line l : placement.mesh.lines) l.draw(pose, edge);
                for (Line l : markers) l.draw(pose,edge);
                for (Line l : forest) l.draw(pose,edge);
                for (Line l : brush) l.draw(pose,edge);
            });
        } finally {
            matrices.popPose();
        }
    }

    /** Axis-aligned rectangles, wound outwards so the rear facade doesn't obscure the front. */
    private record Face(float x, float y, float z, float dx, float dy, float dz, int color) {
        boolean visible(double eyeX, double eyeY, double eyeZ) {
            return dy==0 ? eyeY>y : dx*(eyeZ-z) > dz*(eyeX-x);
        }

        void draw(PoseStack.Pose pose, VertexConsumer out) {
            out.addVertex(pose,x,y,z).setColor(color);
            if (dy == 0) {
                out.addVertex(pose,x,y,z+dz).setColor(color);
                out.addVertex(pose,x+dx,y,z+dz).setColor(color);
                out.addVertex(pose,x+dx,y,z).setColor(color);
            } else {
                out.addVertex(pose,x+dx,y,z+dz).setColor(color);
                out.addVertex(pose,x+dx,y+dy,z+dz).setColor(color);
                out.addVertex(pose,x,y+dy,z).setColor(color);
            }
        }
    }

    private record Line(float x, float y, float z, float dx, float dy, float dz, int color, float width) {
        void draw(PoseStack.Pose pose, VertexConsumer out) {
            float nx = Math.signum(dx), ny = Math.signum(dy), nz = Math.signum(dz);
            out.addVertex(pose,x,y,z).setColor(color).setNormal(pose,nx,ny,nz).setLineWidth(width);
            out.addVertex(pose,x+dx,y+dy,z+dz).setColor(color).setNormal(pose,nx,ny,nz).setLineWidth(width);
        }
    }

    private static final class Mesh {
        private static final int AIR = 0, OUTSIDE = 1;
        private final List<Face> faces = new ArrayList<>();
        private final List<Line> lines = new ArrayList<>();
        private final int x0, z0, w, d;

        Mesh(){x0=z0=w=d=0;}
        Mesh(Plan plan,boolean outline) {
            x0 = plan.minX()-1;
            z0 = plan.minZ()-1;
            w = plan.maxX()-x0+2;
            d = plan.maxZ()-z0+2;
            int area = w*d;
            int height = outline?0:Math.max(0,plan.maxY());
            int[] colors = new int[area*(height+1)];
            int[] tops = new int[area];
            plan.forEach((x,y,z,block) -> {
                if (y < 0 || y>height) return;
                int i = x-x0 + (z-z0)*w;
                colors[i+y*area] = outline?0x1e00eefe:tint(block,y);
                tops[i] = Math.max(y,tops[i]);
            });
            // Separate ground from rooftop so lamp overhangs don't punch holes in the road.
            horizontal(colors,null);
            if (height>0) horizontal(colors,tops);
            int[] queue = new int[area];
            int[][] recent = new int[4][area];
            for (int y=0; y<=height; y++) {
                int layer = y*area;
                markOutside(colors, layer, queue);
                trace(colors, layer, y, true, -1, recent[0]);
                trace(colors, layer, y, true,  1, recent[1]);
                trace(colors, layer, y, false,-1, recent[2]);
                trace(colors, layer, y, false, 1, recent[3]);
            }
        }

        /** Merge adjacent horizontal strips with the same paint into single rectangles. */
        private void horizontal(int[] colors, int[] tops) {
            int[] recent = new int[w];
            for (int z=1; z<d-1; z++) {
                for (int x=1; x<w-1;) {
                    int i = x+z*w;
                    int y = tops==null ? 0 : tops[i], layer = y*w*d;
                    int color = colors[i+layer];
                    int n = 1;
                    while (x+n<w-1 && (tops==null || tops[i+n]==y) && colors[i+n+layer]==color) n++;
                    if (color!=AIR && (tops==null || y>0)) {
                        float h = y==0 ? 1.035f : y+1;
                        int index = recent[x]-1;
                        Face f = index<0 ? null : faces.get(index);
                        if (f!=null && f.z+f.dz==z0+z && f.y==h && f.dx==n && f.color==color) {
                            faces.set(index,new Face(f.x,h,f.z,n,0,f.dz+1,color));
                        } else {
                            faces.add(new Face(x0+x,h,z0+z,n,0,1,color));
                            recent[x]=faces.size();
                        }
                    }
                    x += n;
                }
            }
        }

        // A flood from the one-block padding discards hidden interior walls at every height.
        private void markOutside(int[] cells, int offset, int[] queue) {
            int count=1;
            queue[0]=0;
            cells[offset]=OUTSIDE;
            for (int k=0;k<count;k++) {
                int i=queue[k], j=i+offset;
                if (i>=w && cells[j-w]==AIR) { cells[j-w]=OUTSIDE; queue[count++]=i-w; }
                if (i+w<queue.length && cells[j+w]==AIR) { cells[j+w]=OUTSIDE; queue[count++]=i+w; }
                if (i%w!=0 && cells[j-1]==AIR) { cells[j-1]=OUTSIDE; queue[count++]=i-1; }
                if (i%w!=w-1 && cells[j+1]==AIR) { cells[j+1]=OUTSIDE; queue[count++]=i+1; }
            }
        }

        // Coalesce consecutive faces into strips. Solid edges remain readable from far away.
        private void trace(int[] cells, int layer, int y, boolean alongX, int sign, int[] recent) {
            int step = alongX ? 1 : w, row = alongX ? w : 1;
            int cols = alongX ? w : d, rows = alongX ? d : w;
            int adjacent = sign * row;
            for (int v=1;v<rows-1;v++) {
                int base = layer + v*row;
                for (int u=1;u<cols-1;u++) {
                    int i = base+u*step;
                    int color = cells[i];
                    if (color==OUTSIDE || color==AIR || cells[i+adjacent]!=OUTSIDE) continue;
                    int n=1;
                    while (u+n<cols-1 && (y==0 ? cells[i+n*step]!=AIR && cells[i+n*step]!=OUTSIDE
                                             : cells[i+n*step]==color)
                            && cells[i+n*step+adjacent]==OUTSIDE) n++;
                    int side = v + (sign>0 ? 1 : 0);
                    int x = x0 + (alongX ? u : side), z = z0 + (alongX ? side : u);
                    int dx = alongX ? n : 0, dz = alongX ? 0 : n;
                    if (y==0) {
                        lines.add(new Line(x,1.065f,z,dx,0,dz,0xFF52F5FF,3.2f));
                        if (n>=8) {
                            lines.add(new Line(x,1.065f,z,0,0.65f,0,0xFFB7FFFF,2.4f));
                            lines.add(new Line(x+dx,1.065f,z+dz,0,0.65f,0,0xFFB7FFFF,2.4f));
                        }
                    } else {
                        if (alongX ? sign<0 : sign>0) { x+=dx; z+=dz; dx=-dx; dz=-dz; }
                        int shade=alongX?(sign>0?86:100):(sign>0?77:69);
                        color=(color&0xff000000)|(((color>>16)&255)*shade/100<<16)|(((color>>8)&255)*shade/100<<8)|((color&255)*shade/100);
                        int index = recent[i-layer]-1;
                        Face f = index<0 ? null : faces.get(index);
                        if (f!=null && f.y+f.dy==y && f.dx==dx && f.dz==dz && f.color==color) {
                            faces.set(index,new Face(x,f.y,z,dx,f.dy+1,dz,color));
                        } else {
                            faces.add(new Face(x,y,z,dx,1,dz,color));
                            recent[i-layer]=faces.size();
                        }

                    }
                    u += n-1;
                }
            }
        }

        private static final java.util.Map<String,Integer> swatches=new java.util.HashMap<>();
        private static int tint(String id, int y) {
            if(id.equals("water"))return 0xb737b6f0;
            if(id.startsWith("rail["))return 0xeecf9032;
            if(y==0)return 0x984d6e84;
            return swatches.computeIfAbsent(id,state->{
                var resources=net.minecraft.client.Minecraft.getInstance().getResourceManager();
                int rgb=PreviewModel.swatch(state,name->Preview.sample(resources,name));
                int opacity=state.contains("glass")?0xac:state.contains("bars")||state.contains("fence")?0x89:0xe5;
                return (opacity<<24)|(rgb&0xffffff);
            });
        }
    }
}
