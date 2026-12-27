package ru.gorod.mixin;

import java.util.concurrent.Executor;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.level.storage.LevelStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ru.gorod.DeepFlat;

@Mixin(ServerWorld.class)
abstract class DeepWorldMixin {
    @ModifyVariable(method="<init>",at=@At("HEAD"),argsOnly=true)
    private static DimensionOptions gorod$deepen(DimensionOptions value,MinecraftServer server,Executor worker,
        LevelStorage.Session session,ServerWorldProperties props,RegistryKey<World> key){
        return DeepFlat.extend(server,key,value);
    }
}
