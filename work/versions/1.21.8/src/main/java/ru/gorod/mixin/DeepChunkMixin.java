package ru.gorod.mixin;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.gorod.DeepFlat;

@Mixin(SerializedChunk.class)
abstract class DeepChunkMixin {
    @Inject(method="fromNbt",at=@At("RETURN"),cancellable=true)
    private static void gorod$read(HeightLimitView view,net.minecraft.registry.DynamicRegistryManager factory,NbtCompound nbt,CallbackInfoReturnable<SerializedChunk> result){
        if(view instanceof ServerWorld w&&w.getDimensionEntry().matchesKey(DeepFlat.TYPE)&&nbt.getInt("yPos",-4)==-4)
            result.setReturnValue(DeepFlat.extendChunk(w,result.getReturnValue()));
    }
}
