
package org.agmas.morpheus.client;

import com.habitrain.core.api.client.menu.InventoryShopLayoutAccess;
import com.habitrain.core.api.role.v3.client.RoleInventoryPanelSpec;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.contract.client.PlayerSeat;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import org.agmas.morpheus.logic.MorpheusDreamHandler;
import org.agmas.morpheus.net.DreamSelectPayload;
import org.agmas.noellesroles.init.ModEffects;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** 美梦无尽时的选人按钮。形态照搬 SwapperPlayerWidget：16x16、槽位底图 30x30、压暗加秒数。 */
public class DreamPlayerWidget extends Button implements RoleInventoryPanelSpec.LiveAvatar, PlayerSeat {

    private final PlayerInfo disguiseTarget;
    private Component displayText = Component.empty();
    private List<net.minecraft.util.FormattedCharSequence> cachedLines = new ArrayList<>();

    public DreamPlayerWidget(int x, int y, PlayerInfo disguiseTarget) {
        super(x, y, 16, 16, Component.nullToEmpty(disguiseTarget.getProfile().getName()), b -> {
            var player = Minecraft.getInstance().player;
            if (player == null) {
                return;
            }
            SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
            if (ability.getSkillState(MorpheusDreamHandler.DREAM_KEY).cooldown > 0
                    || player.hasEffect(ModEffects.SAFE_TIME)) {
                return;
            }
            if (player.level().getPlayerByUUID(disguiseTarget.getProfile().getId()) == null) {
                return;
            }
            ClientPlayNetworking.send(new DreamSelectPayload(disguiseTarget.getProfile().getId()));
        }, DEFAULT_NARRATION);
        this.disguiseTarget = disguiseTarget;
        var game = RoleClient.game();
        if (disguiseTarget.getGameMode() != GameType.ADVENTURE) {
            setDisplayText(Component.translatable("hud.general.dead").withStyle(ChatFormatting.DARK_RED));
        } else if (game != null && game.isVisibleTeammate(disguiseTarget.getProfile().getId())) {
            setDisplayText(Component.translatable("hud.general.killer_friend").withStyle(ChatFormatting.GREEN));
        }
        syncCustomSeatState();
    }

    @Override
    protected void renderWidget(GuiGraphics context, int mouseX, int mouseY, float delta) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        int cd = ability.getSkillState(MorpheusDreamHandler.DREAM_KEY).cooldown;
        boolean blocked = cd > 0 || player.hasEffect(ModEffects.SAFE_TIME);

        super.renderWidget(context, mouseX, mouseY, delta);
        if (!blocked) {
            context.blitSprite(ShopEntry.Type.POISON.getTexture(), getX() - 7, getY() - 7, 30, 30);
            PlayerFaceRenderer.draw(context, disguiseTarget.getSkin().texture(), getX(), getY(), 16);
            if (isHovered()) {
                drawShopSlotHighlight(context, getX(), getY());
                context.renderTooltip(Minecraft.getInstance().font,
                        Component.nullToEmpty(disguiseTarget.getProfile().getName()),
                        getX() - 4 - Minecraft.getInstance().font.width(disguiseTarget.getProfile().getName()) / 2,
                        getY() - 9);
            }
        }
        if (blocked) {
            context.setColor(0.25f, 0.25f, 0.25f, 0.5f);
            context.blitSprite(ShopEntry.Type.POISON.getTexture(), getX() - 7, getY() - 7, 30, 30);
            PlayerFaceRenderer.draw(context, disguiseTarget.getSkin().texture(), getX(), getY(), 16);
            if (isHovered()) {
                drawShopSlotHighlight(context, getX(), getY());
                context.renderTooltip(Minecraft.getInstance().font,
                        Component.nullToEmpty(disguiseTarget.getProfile().getName()),
                        getX() - 4 - Minecraft.getInstance().font.width(disguiseTarget.getProfile().getName()) / 2,
                        getY() - 9);
            }
            context.setColor(1f, 1f, 1f, 1f);
            context.drawString(Minecraft.getInstance().font, String.valueOf((cd + 19) / 20), getX(), getY(),
                    Color.RED.getRGB(), true);
        }
        renderDisplayText(context);
    }

    /** 选人界面被 habitrain 玩家条接管，widget 本身不可见，状态只能通过 CustomSeatState 交给玩家条。 */
    @Override
    public void syncCustomSeatState() {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        int cd = ability.getSkillState(MorpheusDreamHandler.DREAM_KEY).cooldown;
        boolean safe = player.hasEffect(ModEffects.SAFE_TIME);
        boolean blocked = cd > 0 || safe;
        var game = RoleClient.game();
        boolean ally = game != null && game.isVisibleTeammate(disguiseTarget.getProfile().getId());
        InventoryShopLayoutAccess.CustomSeatState state;
        if (blocked) {
            int sec = (cd + 19) / 20;
            state = new InventoryShopLayoutAccess.CustomSeatState(
                    InventoryShopLayoutAccess.SeatBadgeKind.COOLDOWN,
                    Component.literal(cd > 0 ? sec + "s" : ""),
                    Component.translatable("hud.general.cooldown", sec),
                    true);
        } else if (ally) {
            state = new InventoryShopLayoutAccess.CustomSeatState(
                    InventoryShopLayoutAccess.SeatBadgeKind.ALLY,
                    Component.translatable("hud.general.killer_friend"),
                    null,
                    false);
        } else {
            state = null;
        }
        InventoryShopLayoutAccess.setCustomSeatState(this, state);
    }

    private void drawShopSlotHighlight(GuiGraphics context, int x, int y) {
        int color = -1862287543;
        context.fillGradient(RenderType.guiOverlay(), x, y, x + 16, y + 14, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), x, y + 14, x + 15, y + 15, color, color, 0);
        context.fillGradient(RenderType.guiOverlay(), x, y + 15, x + 14, y + 16, color, color, 0);
    }

    public void setDisplayText(Component text) {
        this.displayText = text;
        this.cachedLines.clear();
    }

    private void renderDisplayText(GuiGraphics context) {
        if (displayText == null || displayText.getString().isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int lineHeight = font.lineHeight + 1;
        int startY = getY() + getHeight() + 4;
        if (cachedLines.isEmpty()) {
            cachedLines = font.split(displayText, 50);
        }
        for (int i = 0; i < cachedLines.size(); i++) {
            var line = cachedLines.get(i);
            int lineWidth = font.width(line);
            int x = getX() + (getWidth() - lineWidth) / 2;
            int y = startY + (i * lineHeight);
            context.fill(x - 2, y - 1, x + lineWidth + 2, y + font.lineHeight + 1, 0x80000000);
            context.drawString(font, line, x, y, 0xFFFFFF, true);
        }
    }

    @Override
    public void renderString(GuiGraphics context, Font textRenderer, int color) {
    }

    @Override public PlayerInfo seatInfo() { return disguiseTarget; }
    @Override public Component seatLabel() { return displayText; }
}
