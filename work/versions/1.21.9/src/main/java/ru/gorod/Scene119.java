package ru.gorod;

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
