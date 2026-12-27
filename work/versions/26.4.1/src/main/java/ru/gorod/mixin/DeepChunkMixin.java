package ru.gorod.mixin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.gorod.DeepFlat;

@Mixin(SerializableChunkData.class)
abstract class DeepChunkMixin {
    @Inject(method="parse",at=@At("RETURN"),cancellable=true)
    private static void gorod$read(LevelHeightAccessor view,PalettedContainerFactory factory,CompoundTag nbt,CallbackInfoReturnable<SerializableChunkData> result){
        if(view instanceof ServerLevel w&&w.dimensionTypeRegistration().is(DeepFlat.TYPE)&&nbt.getIntOr("yPos",-4)==-4)
            result.setReturnValue(DeepFlat.extendChunk(w,result.getReturnValue()));
    }
}
