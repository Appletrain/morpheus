package org.agmas.morpheus.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.agmas.morpheus.client.PossessState;
import org.agmas.morpheus.client.WaltzCameraState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 附身期间压住本体移动输入。shift 不动，退出还要靠它。
 *  注 KeyboardInput 而不是 Input：KeyboardInput.tick 整个重写了父类且不调 super，
 *  注在 Input.tick 上等于注在一条永远不执行的路径里。
 *  字段在父类 Input 上，不能用 @Shadow（它只在目标类自身找），直接强转本实例访问。 */
@Mixin(KeyboardInput.class)
public abstract class InputLockMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void morpheus$lockBody(boolean isMovingSlowly, float partialTick, CallbackInfo ci) {
        if (PossessState.isActive() || WaltzCameraState.isActive()) {
            Input self = (Input) (Object) this;
            self.forwardImpulse = 0.0F;
            self.leftImpulse = 0.0F;
            self.jumping = false;
            // tick 整段被 cancel，shiftKeyDown 原版就没人写了，退出附身会失效
            self.shiftKeyDown = Minecraft.getInstance().options.keyShift.isDown();
            ci.cancel();
        }
    }
}
