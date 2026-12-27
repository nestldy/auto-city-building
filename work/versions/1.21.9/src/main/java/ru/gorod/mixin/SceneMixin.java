package ru.gorod.mixin;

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
