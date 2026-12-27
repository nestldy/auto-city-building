import re
def update(s,m,name):
 for a,b in [
 ('GuiGraphics','GuiGraphicsExtractor'),('public void renderBackground(GuiGraphicsExtractor','public void extractBackground(GuiGraphicsExtractor'),('public void render(GuiGraphicsExtractor','public void extractRenderState(GuiGraphicsExtractor'),
 ('.drawCenteredString(','.centeredText('),('.drawString(','.text('),('.renderItem(','.item('),
 ('BuiltInRegistries.BLOCK.getId(','BuiltInRegistries.BLOCK.getKey('),('BuiltInRegistries.BLOCK.get(','BuiltInRegistries.BLOCK.getValue('),
 ('.playS2C()', '.clientboundPlay()'),('.playC2S()', '.serverboundPlay()'),('.getUuid()', '.getUUID()'),('.getBlockPos()', '.blockPosition()'),
 ('world.getPlayers()', 'world.players()'),('.setBlockAndUpdate(','.setBlock('),
 ('c.player.sendMessage(Component.literal("§bГород  §f"+text),false)','c.player.sendSystemMessage(Component.literal("§bГород  §f"+text))'),
 ('.isChunkLoaded(','.hasChunk('),('.getTopY(','.getHeight('),('.getWorldChunk(','.getChunkNow('),
 ('LevelRenderEvents.AFTER_ENTITIES','LevelRenderEvents.AFTER_SOLID_FEATURES'),('.worldState()', '.levelState()'),('.matrices()','.poseStack()'),('.consumers()', '.bufferSource()')]:
  s=s.replace(a,b)
 if name=='ForestScreen':s=s.replace('this::close','this::onClose').replace('->close();','->onClose();')
 if m>='26.2':
  s=re.sub(r'\.screen\b(?!\()', '.gui.screen()',s).replace('.setScreen(','.gui.setScreen(')
  for c in ['GRAY','WHITE','YELLOW']:
   s=s.replace('Blocks.'+c+'_CONCRETE','BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("'+c.lower()+'_concrete"))')
  if name=='Regions':s=s.replace('package ru.gorod;', 'package ru.gorod;\nimport net.minecraft.resources.Identifier;')
 if m>='26.3':
  s=s.replace('org.lwjgl.glfw.GLFW','com.mojang.blaze3d.platform.InputConstants').replace('GLFW.GLFW_','InputConstants.').replace('KEY_KP_ENTER','KEY_NUMPADENTER').replace('KEY_LEFT_ALT','KEY_LALT').replace('.mulPose(Axis.', '.rotate(Axis.')
 if m>='26.4':
  s=s.replace('(ctx,t)->hud(ctx)','GorodClient::hud')
  s=s.replace('net.minecraft.client.renderer.RenderPipelines','net.minecraft.client.renderer.pipeline.RenderPipelines')
  if name=='DeepFlat':
   s=s.replace('ChunkStatus.NOISE','ChunkStatus.TERRAIN').replace('belowZeroRetrogen()','retroGen()').replace('fillBiomesFromNoise((x,b,z,climate)->biome,null','fillBiome((x,b,z)->biome')
   s=re.sub('var mask=c.carvingMask\\(\\);.*?return new SerializableChunkData','return new SerializableChunkData',s,flags=re.S)
   s=s.replace('c.upgradeData(),mask,Map.of()','c.upgradeData(),Map.of()').replace('post,false,sections,c.entities()', 'post,false,sections,c.noiseBiomeChunk(),c.entities()')
 s=s.replace('bh.blockPosition()', 'bh.getBlockPos()')
 if m>='26.2':
  s=s.replace('LevelRenderEvents.AFTER_SOLID_FEATURES','LevelRenderEvents.COLLECT_SUBMITS')
  if name=='Ghost':
   s=s.replace('            PoseStack.Pose pose = matrices.last();\n','')
   start=s.index('            VertexConsumer fill = context.bufferSource()')
   end=s.index('        } finally {',start)
   s=s[:start]+"""            var walks=sidewalk;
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
"""+s[end:]
  if name=='PlantRenderer':
   start=s.index('            pose=m.last();')
   end=s.index('\n    }',start)
   s=s[:start]+"""            float timeNow=time();
            ctx.submitNodeCollector().submitCustomGeometry(m,RenderTypes.debugFilledBox(),(transform,out)->{
                pose=transform;
                vertices=out;
                try { Equipment.render(info.plant(),timeNow,this); }
                finally { pose=null; vertices=null; }
            });
        }finally{m.popPose();}"""+s[end:]
 if m>='26.3':
  s=s.replace('InputConstants.KEY_ENTER', 'InputConstants.KEY_RETURN')
 if m=='26.3' and name=='DeepFlat':
  s=s.replace('ChunkStatus.NOISE','ChunkStatus.TERRAIN').replace('fillBiomesFromNoise((x,b,z,climate)->biome,null','fillBiomesFromNoise((x,b,z)->biome')
  s=re.sub('var mask=c.carvingMask\\(\\);.*?return new SerializableChunkData','return new SerializableChunkData',s,flags=re.S)
  s=s.replace('c.upgradeData(),mask,Map.of()','c.upgradeData(),Map.of()')
 if m>='26.4':
  s=s.replace('LevelRenderContext','LevelSubmitContext')
  s=re.sub(r'extractBackground\(GuiGraphicsExtractor ctx,.*?float delta\)', 'extractBackground(GuiGraphicsExtractor ctx)',s)
  s=re.sub(r'extractRenderState\(GuiGraphicsExtractor (\w+),int mouseX,int mouseY,float delta\)\{',r'extractRenderState(GuiGraphicsExtractor \1){\n        int mouseX=\1.mouseX(),mouseY=\1.mouseY();',s)
  s=s.replace('net.minecraft.client.renderer.pipeline.RenderPipelines','net.minecraft.client.gui.GuiPipeline').replace('RenderPipelines.GUI_TEXTURED','GuiPipeline.TEXTURED').replace('GuiPipeline.GUI_TEXTURED','GuiPipeline.TEXTURED')
  if name=='Preview':
   s=s.replace('import net.minecraft.client.renderer.texture.DynamicTexture;','import net.minecraft.client.renderer.texture.TextureResources;\nimport net.minecraft.client.renderer.texture.ExternalTextureProvider;\nimport com.mojang.blaze3d.systems.RenderSystem;')
   s=s.replace('private DynamicTexture texture;', 'private TextureResources texture;\n    private NativeImage image;')
   start=s.index('        var manager = Minecraft.getInstance().getTextureManager();')
   end=s.index('    @Override public void close()',start)
   s=s[:start]+"""        var manager = Minecraft.getInstance().getTextureManager();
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

"""+s[end:]
   s=s.replace('if (texture != null) Minecraft.getInstance().getTextureManager().release(id);\n        texture = null;','releaseTexture();')
 return s
