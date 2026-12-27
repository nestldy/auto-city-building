package ru.gorod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Transparent previews in two resolutions, rendered from the procedural styles. */
final class StyleIcons {
    private static final Identifier[] ICONS = new Identifier[Designs.newIcon(4,44,3)+1];
    private static final Identifier[] HD=new Identifier[ICONS.length];
    private static final java.util.LinkedHashSet<Identifier> recent=new java.util.LinkedHashSet<>();
    static {
        for(int i=0;i<HD.length;i++)HD[i]=Identifier.fromNamespaceAndPath("gorod","textures/gui_hd/style_"+i+".png");
        for (int i = 0; i < ICONS.length; i++)
            ICONS[i] = Identifier.fromNamespaceAndPath("gorod", "textures/gui/style_" + i + ".png");
    }

    static void draw(GuiGraphicsExtractor ctx, int style, int x, int y, int size) {
        if (style < 0 || style >= ICONS.length || size <= 0) return;
        var client=net.minecraft.client.Minecraft.getInstance();
        Identifier texture=ICONS[style];
        if(size>=62||size*client.getWindow().getGuiScale()>128){
            texture=HD[style];
            // At most 32 large cards can be on a page. Evict old pages as
            // the user browses instead of retaining the entire catalogue.
            recent.addLast(texture);
            if(recent.size()>80)client.getTextureManager().release(recent.removeFirst());
        }
        ctx.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size);
    }
}
