package ru.gorod;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/** One editor viewport. All texture registration and uploads stay on the render thread. */
final class Preview implements AutoCloseable {
    private static final AtomicInteger NEXT = new AtomicInteger();
    private final Identifier id = Identifier.of("gorod", "preview/" + NEXT.incrementAndGet());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("Gorod preview").factory());
    private final PreviewModel model = new PreviewModel();
    private NativeImageBackedTexture texture;
    private CompletableFuture<int[]> frame;
    private View last;
    private long changed;
    private boolean refined;
    private boolean closed;
    private byte[] hits;
    private int[] cells;
    int column(int x,int y,Plan p){
        if(cells==null||displayed==null||displayed.plan!=p||x<x0||y<y0||x>=x0+sw||y>=y0+sh)return -1;
        return cells[(y-y0)*displayed.h/sh*displayed.w+(x-x0)*displayed.w/sw]-1;
    }
    private View displayed;
    private int x0,y0,sw,sh;
    int pick(int x,int y,Plan plan){
        if(displayed==null||displayed.plan!=plan||hits==null||x<x0||x>=x0+sw||y<y0||y>=y0+sh)return -1;
        return hits[(y-y0)*displayed.h/sh*displayed.w+(x-x0)*displayed.w/sw]-1;
    }

    private record View(Plan plan, int w, int h, double yaw, double pitch, double zoom,Sequence tape,int stage,int cut) {}

    void draw(DrawContext ctx, Plan plan, int x, int y, int width, int height,
              double yaw, double pitch, double zoom,Sequence tape,int stage,int cut) {
        if (closed || width <= 0 || height <= 0) return;
        x0=x;y0=y;sw=width;sh=height;
        var client = MinecraftClient.getInstance();
        if (frame != null && frame.isDone()) {
            try {
                int[] pixels = frame.join();
                if (pixels != null){upload(pixels, last.w, last.h);displayed=last;hits=model.takeHits();cells=model.takeCells();}
            } catch (RuntimeException e) {
                System.getLogger("gorod").log(System.Logger.Level.WARNING, "Preview failed", e);
            }
            frame = null;
        }
        if (frame == null && plan != null && plan.size() > 0) {
            // Draw only the most recent request, even if a drag sent many mouse events.
            double ratio = Math.min(client.getWindow().getScaleFactor(),
                    Math.sqrt((stage==-1?1050000.0:stage==-2?530000.0:420000.0) / ((double) width * height)));
            View next = new View(plan, Math.max(1, (int) (width * ratio)),
                    Math.max(1, (int) (height * ratio)), yaw, pitch, zoom,tape,stage,cut);
            long now = System.nanoTime();
            if (!next.equals(last)) {
                last = next;
                changed = now;
                refined = false;
                submit(next, false);
            } else if (stage==-1 && !refined && now - changed > 130_000_000L) {
                // Supersample once the camera settles. No per-frame work for static views.
                refined = true;
                submit(next, true);
            }
        }
        if(stage==-3&&(displayed==null||displayed.plan!=plan))return;
        if (texture != null && plan != null && plan.size() > 0) {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, width, height, width, height);
        } else {
            ctx.fillGradient(x, y, x + width, y + height, 0xff172332, 0xff0d151e);
        }
    }

    private void submit(View view, boolean smooth) {
        // Resolve lazy bounds before sharing the immutable plan with the worker.
        view.plan.minX();
        ResourceManager resources = MinecraftClient.getInstance().getResourceManager();
        frame = CompletableFuture.supplyAsync(() -> {
            model.frame(view.tape,view.stage,view.cut);
            return model.render(view.plan, view.w, view.h,
                view.yaw, view.pitch, view.zoom, smooth, name -> sample(resources, name));}, worker);
    }

    /** Sample the active resource pack, not bundled copies of block textures. */
    static int[] sample(ResourceManager resources, String name) {
        var resource = resources.getResource(Identifier.ofVanilla("textures/block/" + name + ".png"));
        if (resource.isEmpty()) return null;
        try (var stream = resource.get().getInputStream(); var image = NativeImage.read(stream)) {
            int[] tile = new int[256];
            int w = image.getWidth(), h = Math.min(w, image.getHeight());
            for (int j = 0; j < 16; ++j) {
                for (int i = 0; i < 16; ++i) {
                    tile[j * 16 + i] = image.getColorArgb((2 * i + 1) * w / 32, (2 * j + 1) * h / 32);
                }
            }
            return tile;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private void upload(int[] pixels, int w, int h) {
        var manager = MinecraftClient.getInstance().getTextureManager();
        if (texture == null || texture.getImage() == null ||
                texture.getImage().getWidth() != w || texture.getImage().getHeight() != h) {
            if (texture != null) manager.destroyTexture(id);
            texture = new NativeImageBackedTexture("Gorod preview", w, h, false);
            manager.registerTexture(id, texture);
        }
        NativeImage image = texture.getImage();
        for (int y = 0, p = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) image.setColorArgb(x, y, pixels[p++]);
        }
        texture.upload();
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        worker.shutdownNow();
        if (texture != null) MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
        texture = null;
        frame = null;
        last = null;
    }
}