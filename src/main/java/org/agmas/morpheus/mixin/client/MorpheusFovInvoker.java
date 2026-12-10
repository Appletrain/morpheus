package org.agmas.morpheus.mixin.client;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * GameRenderer#getFov 是 private，读字段拿不到本帧实际视场角，
 * 直调方法让它自己算一遍。
 */
@Mixin(GameRenderer.class)
public interface MorpheusFovInvoker {
    @Invoker("getFov")
    double morpheus$fov(Camera camera, float tickDelta, boolean changingFov);
}
