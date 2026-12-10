package org.agmas.morpheus.content.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.agmas.morpheus.logic.CarltonHandler;
import org.agmas.morpheus.Morpheus;

/** 卡尔顿召唤物：右键在准心 6 格内放一只。 */
public class CarltonItem extends Item {
    public CarltonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!CarltonHandler.canSummon(player)) {
            Morpheus.LOGGER.info("[Carlton] denied isMorpheus={} alive={}",
                    CarltonHandler.isMorpheus(player),
                    CarltonHandler.aliveOf(level, player.getUUID()).size());
            return InteractionResultHolder.fail(stack);
        }
        BlockHitResult hit = (BlockHitResult) player.pick(CarltonHandler.PLACE_RANGE, 0.0F, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            Morpheus.LOGGER.info("[Carlton] no block hit type={}", hit.getType());
            return InteractionResultHolder.fail(stack);
        }
        CarltonHandler.summonAt(level, player, hit.getLocation());
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        Morpheus.LOGGER.info("[Carlton] summoned at {}", hit.getLocation());
        return InteractionResultHolder.success(stack);
    }
}
