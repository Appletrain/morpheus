package org.agmas.morpheus.content.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.morpheus.logic.CarltonHandler;

/** 群星高高挂：在当前卡尔顿周围召唤，直到场上满员。 */
public class StarsItem extends Item {
    public StarsItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        return CarltonHandler.summonManyAround(serverPlayer) ? InteractionResultHolder.success(stack)
                : InteractionResultHolder.fail(stack);
    }
}
