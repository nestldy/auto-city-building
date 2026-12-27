package ru.gorod.mixin;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.concurrent.Executor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.gorod.DeepFlat;

@Mixin(ServerLevel.class)
abstract class DeepWorldMixin {
    @ModifyVariable(method="<init>",at=@At("HEAD"),argsOnly=true)
    private static LevelStem gorod$deepen(LevelStem value,MinecraftServer server,Executor worker,
        LevelStorageSource.LevelStorageAccess session,ServerLevelData props,ResourceKey<Level> key){
        return DeepFlat.extend(server,key,value);
    }
}
