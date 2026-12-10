package org.agmas.morpheus.content.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.morpheus.logic.StaffHandler;

/** 莫菲丝法杖：右键冲刺；未附身时右键选最近卡尔顿；蹲下退出。 */
public class MorpheusStaffItem extends Item {
    public MorpheusStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        return StaffHandler.useStaff(serverPlayer) ? InteractionResultHolder.success(stack)
                : InteractionResultHolder.fail(stack);
    }
}
