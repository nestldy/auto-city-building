package ru.gorod.mixin;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gorod.GorodClient;

@Mixin(MouseHandler.class)
public abstract class MouseMixin {
    @Inject(method="onScroll",at=@At("HEAD"),cancellable=true)
    private void gorod$scroll(long window,double dx,double dy,CallbackInfo ci){
        if(GorodClient.scroll(dy))ci.cancel();
    }
    @Inject(method="onButton",at=@At("HEAD"),cancellable=true)
    private void gorod$click(long window,MouseButtonInfo input,int action,CallbackInfo ci){
        if(GorodClient.click(input.button(),action))ci.cancel();
    }
}