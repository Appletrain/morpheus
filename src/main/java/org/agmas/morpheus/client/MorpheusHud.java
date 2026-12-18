package org.agmas.morpheus.client;

import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.api.role.RoleClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/** 莫菲丝的技能冷却条，形态照交换者的 SwapperHud。只画闹钟静悄悄一条。 */
public final class MorpheusHud {
    private MorpheusHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(MorpheusRole.MORPHEUS_ID, (context, deltaTracker) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || RoleClient.isPlayerSpectator()) {
                return;
            }
            SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(client.player);
            Font font = client.font;
            int sw = context.guiWidth();
            int sy = context.guiHeight();

            Component dream = cooldownLine(
                    ability.getSkillState(org.agmas.morpheus.logic.MorpheusDreamHandler.DREAM_KEY).cooldown,
                    "hud.morpheus.dream_cooldown",
                    "hud.morpheus.dream_ready");
            context.drawString(font, dream, sw - font.width(dream) - 8, sy - 36, 0xFFFFFF);

            Component clock = cooldownLine(
                    ability.getSkillState(Morpheus.id("silent_clock")).cooldown,
                    "hud.morpheus.silent_clock_cooldown",
                    "hud.morpheus.silent_clock_ready");
            context.drawString(font, clock, sw - font.width(clock) - 8, sy - 24, 0xFFFFFF);
        });
    }

    private static Component cooldownLine(int ticks, String cooldownKey, String readyKey) {
        if (ticks > 0) {
            int seconds = (ticks + 19) / 20;
            return Component.translatable(cooldownKey, seconds).withStyle(ChatFormatting.RED);
        }
        return Component.translatable(readyKey).withStyle(ChatFormatting.GREEN);
    }
}
