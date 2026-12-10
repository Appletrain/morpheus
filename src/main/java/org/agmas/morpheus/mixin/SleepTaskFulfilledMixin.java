package org.agmas.morpheus.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.logic.SleepTaskWatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 睡觉任务的完成判定只有 isFulfilled 这一处，挂它才能不漏。 */
@Mixin(targets = "io.wifi.starrailexpress.cca.SREPlayerTaskComponent$SleepTask")
public abstract class SleepTaskFulfilledMixin {

    @ModifyReturnValue(method = "isFulfilled", at = @At("RETURN"))
    private boolean morpheus$onSleepFulfilled(boolean original, Player player) {
        if (original) {
            SleepTaskWatcher.onSleepTaskCompleted(player);
        }
        return original;
    }
}
