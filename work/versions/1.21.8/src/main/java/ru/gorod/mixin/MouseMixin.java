package ru.gorod.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gorod.GorodClient;

@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Inject(method="onMouseScroll",at=@At("HEAD"),cancellable=true)
    private void gorod$scroll(long window,double dx,double dy,CallbackInfo ci){
        if(GorodClient.scroll(dy))ci.cancel();
    }
    @Inject(method="onMouseButton",at=@At("HEAD"),cancellable=true)
    private void gorod$click(long window,int button,int action,int mods,CallbackInfo ci){
        if(GorodClient.click(button,action))ci.cancel();
    }
}