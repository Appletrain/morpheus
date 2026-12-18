package org.agmas.morpheus.client;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;

/** Display the vanilla item cooldown independently of the shop's purchase timer. */
public final class StoreCooldownOverlay implements LimitedInventoryScreen.PanelAdapter {
    @Override
    public void renderShopOverlay(GuiGraphics gfx, ShopEntry entry, int slotX, int slotY, float delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack stack = entry.stack();
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        ItemCooldowns cds = player.getCooldowns();
        if (!cds.isOnCooldown(item)) {
            return;
        }
        var cooldown = cds.cooldowns.get(item);
        if (cooldown == null) return;
        int ticks = cooldown.endTime - cds.tickCount;
        if (ticks <= 0) {
            return;
        }
        float secs = ticks / 20.0F;
        String text = secs < 10.0F ? String.format("%.1f", secs) : String.format("%.0f", secs);
        Font font = mc.font;
        int w = font.width(text);
        int x = slotX + (16 - w) / 2;
        int y = slotY + 4;
        gfx.pose().pushPose();
        try {
            gfx.pose().translate(0.0F, 0.0F, 200.0F);
            gfx.drawString(font, text, x + 1, y + 1, 0x80000000, false);
            gfx.drawString(font, text, x, y, -10496, false);
        } finally {
            gfx.pose().popPose();
        }
    }
}
