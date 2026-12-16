package org.agmas.morpheus.mixin.client;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.agmas.morpheus.client.CooldownRemaining;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;

@Mixin(ItemCooldowns.class)
public abstract class ItemCooldownsMixin implements CooldownRemaining {
    @Shadow
    private Map<?, ?> cooldowns;

    @Shadow
    private int tickCount;

    @Override
    public int morpheus$remainingTicks(Item item) {
        Object inst = cooldowns.get(item);
        if (inst == null) {
            return 0;
        }
        return ((CooldownInstanceAccessor) inst).morpheus$getEndTime() - tickCount;
    }
}
