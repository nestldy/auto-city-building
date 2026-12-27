package ru.gorod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** One editor viewport. All texture registration and uploads stay on the render thread. */
final class Preview implements AutoCloseable {
    private static final AtomicInteger NEXT = new AtomicInteger();
    private final Identifier id = Identifier.fromNamespaceAndPath("gorod", "preview/" + NEXT.incrementAndGet());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("Gorod preview").factory());
    private final PreviewModel model = new PreviewModel();
    private TextureResources texture;
    private NativeImage image;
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

    void draw(GuiGraphicsExtractor ctx, Plan plan, int x, int y, int width, int height,
              double yaw, double pitch, double zoom,Sequence tape,int stage,int cut) {
        if (closed || width <= 0 || height <= 0) return;
        x0=x;y0=y;sw=width;sh=height;
        var client = Minecraft.getInstance();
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
            double ratio = Math.min(client.getWindow().getGuiScale(),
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
            ctx.blit(GuiPipeline.TEXTURED, id, x, y, 0, 0, width, height, width, height);
        } else {
            ctx.fillGradient(x, y, x + width, y + height, 0xff172332, 0xff0d151e);
        }
    }

    private void submit(View view, boolean smooth) {
        // Resolve lazy bounds before sharing the immutable plan with the worker.
        view.plan.minX();
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        frame = CompletableFuture.supplyAsync(() -> {
            model.frame(view.tape,view.stage,view.cut);
            return model.render(view.plan, view.w, view.h,
                view.yaw, view.pitch, view.zoom, smooth, name -> sample(resources, name));}, worker);
    }

    /** Sample the active resource pack, not bundled copies of block textures. */
    static int[] sample(ResourceManager resources, String name) {
        var resource = resources.getResource(Identifier.withDefaultNamespace("textures/block/" + name + ".png"));
        if (resource.isEmpty()) return null;
        try (var stream = resource.get().open(); var image = NativeImage.read(stream)) {
            int[] tile = new int[256];
            int w = image.getWidth(), h = Math.min(w, image.getHeight());
            for (int j = 0; j < 16; ++j) {
                for (int i = 0; i < 16; ++i) {
                    tile[j * 16 + i] = image.getPixel((2 * i + 1) * w / 32, (2 * j + 1) * h / 32);
                }
            }
            return tile;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private void upload(int[] pixels, int w, int h) {
        var manager = Minecraft.getInstance().getTextureManager();
        if (image == null || image.getWidth() != w || image.getHeight() != h) {
            releaseTexture();
            image = new NativeImage(w, h, false);
        }
        for (int y = 0, p = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) image.setPixel(x, y, pixels[p++]);
        }
        if (texture == null) {
            texture = TextureResources.from2dImage(() -> "Gorod preview", image);
            manager.registerProvider(id, new ExternalTextureProvider(texture));
        } else {
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture.texture());
        }
    }

    private void releaseTexture() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            texture.close();
            texture = null;
        }
        if (image != null) {
            image.close();
            image = null;
        }
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        worker.shutdownNow();
        releaseTexture();
        frame = null;
        last = null;
    }
}