package org.agmas.morpheus.content.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.morpheus.logic.WaltzHandler;

/** 碰碰圆舞曲：选中卡尔顿进入自动朝人的圆舞曲状态，持续 40 秒。 */
public class WaltzItem extends Item {
    public WaltzItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        return WaltzHandler.begin(serverPlayer) ? InteractionResultHolder.success(stack)
                : InteractionResultHolder.fail(stack);
    }
}
