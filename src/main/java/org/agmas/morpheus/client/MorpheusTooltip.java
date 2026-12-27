package org.agmas.morpheus.client;

import io.wifi.starrailexpress.contract.combat.ItemCooldownModifierApi;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.morpheus.init.ModItems;

/**
 * 圆舞曲道具的浮窗冷却。
 *
 * 原版那行绿字（TMMItemTooltips.addCooldownText）只对 SRE 写死的那几个物品调用，
 * 莫菲丝自己的物品不在名单里，所以圆舞曲身上永远看不到。
 * 冷却载体就是 ModItems.WALTZ 本身，直接读公共接口的剩余 tick。
 */
@Environment(EnvType.CLIENT)
public final class MorpheusTooltip {

    private MorpheusTooltip() {
    }

    public static void init() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (stack.getItem() != ModItems.WALTZ) {
                return;
            }
            var player = Minecraft.getInstance().player;
            if (player == null) {
                return;
            }
            int remain = ItemCooldownModifierApi.remainingTicks(player, ModItems.WALTZ);
            if (remain <= 0) {
                return;
            }
            int seconds = (int) Math.ceil(remain / 20.0);
            lines.add(Component.translatable("tip.cooldown", Component.literal(seconds + "s"))
                    .withStyle(ChatFormatting.RED));
        });
    }
}
