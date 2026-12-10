package org.agmas.morpheus.mixin.client;

import net.minecraft.client.MouseHandler;
import org.agmas.morpheus.client.WaltzCameraState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 圆舞曲视角激活时，滚轮改为沿视线推拉锚点，不再切快捷栏。 */
@Mixin(MouseHandler.class)
public class MouseScrollMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void morpheus$waltzScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (WaltzCameraState.isActive()) {
            WaltzCameraState.onScroll(yOffset);
            ci.cancel();
        }
    }
}
