package org.agmas.morpheus.client;

import net.minecraft.world.item.Item;

/** 读玩家物品冷却剩余 tick 的口子，由 ItemCooldownsMixin 实现。 */
public interface CooldownRemaining {
    int morpheus$remainingTicks(Item item);
}
