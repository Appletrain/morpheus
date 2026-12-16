package org.agmas.morpheus.mixin.client;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.client.CooldownRemaining;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 商店格上自画剩余冷却秒数（通用商店本身不画）。 */
@Mixin(LimitedInventoryScreen.StoreItemWidget.class)
public abstract class StoreCooldownMixin {

    @Shadow
    @Final
    public ShopEntry entry;

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void morpheus$renderCooldown(GuiGraphics gfx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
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
        int ticks = ((CooldownRemaining) cds).morpheus$remainingTicks(item);
        if (ticks <= 0) {
            return;
        }
        float secs = ticks / 20.0F;
        String text = secs < 10.0F ? String.format("%.1f", secs) : String.format("%.0f", secs);
        Font font = mc.font;
        int w = font.width(text);
        AbstractWidget self = (AbstractWidget) (Object) this;
        int x = self.getX() + (16 - w) / 2;
        int y = self.getY() + 4;
        gfx.pose().pushPose();
        gfx.pose().translate(0.0F, 0.0F, 200.0F);
        gfx.drawString(font, text, x + 1, y + 1, 0x80000000, false);
        gfx.drawString(font, text, x, y, -10496, false);
        gfx.pose().popPose();
    }
}
