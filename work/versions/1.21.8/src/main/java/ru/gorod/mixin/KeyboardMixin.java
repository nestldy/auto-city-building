package ru.gorod.mixin;

import net.minecraft.client.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gorod.GorodClient;

@Mixin(Keyboard.class)
public abstract class KeyboardMixin {
    @Inject(method="onKey",at=@At("HEAD"),cancellable=true)
    private void gorod$key(long window,int key,int scanCode,int action,int mods,CallbackInfo ci){
        if(GorodClient.key(key,action,mods))ci.cancel();
    }
}