from deps import *
def patch(m,s):
 s=s.replace('net.minecraft.client.render.RenderLayers;', 'net.minecraft.client.render.RenderLayer;').replace('RenderLayers.debugFilledBox()', 'RenderLayer.getDebugFilledBox()').replace('RenderLayers.linesTranslucent()', 'RenderLayer.getLines()').replace('.lineWidth(width)', '')
 if m=='1.21.9':
  s=re.sub(r'import net.fabricmc.fabric.api.client.rendering.v1.world.\w+;\s*','',s)
  s=s.replace('WorldRenderContext','Scene119').replace('WorldRenderEvents.AFTER_ENTITIES.register','Scene119.RENDER.add').replace('.worldState().cameraRenderState.pos','.eye()')
 if m!='1.21.8':return s
 s=re.sub(r'import net.minecraft.(?:client.gui.Click|server.PlayerConfigEntry|client.input.(?:CharInput|MouseInput|KeyInput));\s*','',s)
 for a,b in [
 ('new PlayerConfigEntry(player.getGameProfile())','player.getGameProfile()'),('getEntityWorld()','getWorld()'),
 ('PalettesFactory factory','net.minecraft.registry.DynamicRegistryManager factory'),('c.containerFactory()','c.biomeRegistry()'),
 ('rendering.v1.world.WorldRender','rendering.v1.WorldRender'),('.worldState().cameraRenderState.pos','.camera().getPos()'),('.matrices()','.matrixStack()'),
 ('KeyBinding.Category.create(Identifier.of("gorod","architect"))','"key.category.gorod.architect"'),('other.getId()','other.getTranslationKey()'),
 ('long window,int action,KeyInput key','long window,int key,int scanCode,int action,int mods'),
 ('long window,MouseInput input,int action','long window,int button,int action,int mods'),('input.button()','button'),
 ('Click click,boolean twice','double clickX,double clickY,int btn'),('Click click','double clickX,double clickY,int btn'),
 ('click.button()','btn'),('click.x()','clickX'),('click.y()','clickY'),
 ('click.modifiers()','(hasControlDown()?2:0)|(hasShiftDown()?1:0)|(hasAltDown()?4:0)'),
 ('KeyInput key','int key,int scanCode,int mods'),('key.key()','key'),('key.modifiers()','mods'),
 ('matchesKey(key)','matchesKey(key,scanCode)'),('fromKeyCode(key)','fromKeyCode(key,scanCode)'),
 ('super.keyPressed(key)','super.keyPressed(key,scanCode,mods)'),('super.keyReleased(key)','super.keyReleased(key,scanCode,mods)'),
 ('CharInput ch','char ch,int mods'),('ch.asString()','String.valueOf(ch)'),('ch.codepoint()','ch')]:
  s=s.replace(a,b)
 return s
for m in vs[:3]:
 src=Path(m,'src/main/java')
 ref=Path('../city/src/main/java')
 for name in ref.rglob('*.java'):
  (src/name.relative_to(ref)).write_text(patch(m,name.read_text(encoding="utf-8")),encoding="utf-8")
 if m=='1.21.9':
  (src/'ru/gorod/Scene119.java').write_text("""package ru.gorod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

// Fabric API for 1.21.9 has no world render event. Use the same main pass, before translucent terrain.
public record Scene119(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d eye) {
    static final List<Consumer<Scene119>> RENDER = new ArrayList<>();
    public void draw() { for (var callback : RENDER) callback.accept(this); }
}
""")
  (src/'ru/gorod/mixin/SceneMixin.java').write_text("""package ru.gorod.mixin;

import net.minecraft.client.render.debug.DebugRenderer;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gorod.Scene119;

@Mixin(DebugRenderer.class)
abstract class SceneMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void gorod$preview(MatrixStack matrices, Frustum frustum, VertexConsumerProvider.Immediate consumers,
        double x, double y, double z, boolean late, CallbackInfo ci) {
        if (!late) new Scene119(matrices, consumers, new Vec3d(x,y,z)).draw();
    }
}
""")
  target=Path(m,'src/main/resources/gorod.client.mixins.json')
  j=json.loads(target.read_bytes())
  if 'SceneMixin' not in j['client']:j['client'].append('SceneMixin')
  target.write_text(json.dumps(j,indent=2))
