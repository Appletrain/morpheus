package org.agmas.morpheus.shop;

import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.init.ModItems;

import java.util.ArrayList;
import java.util.List;

/** 莫菲丝商店。条目用实例覆写 getShopEntries 返回，不走 map。 */
public final class MorpheusShopHandler {

    private static final int WALTZ_COOLDOWN_TICKS = 3600;

    private MorpheusShopHandler() {
    }

    public static List<ShopEntry> getEntries() {
        List<ShopEntry> out = new ArrayList<>(6);
        out.add(new ShopEntry(new ItemStack(ModItems.STAFF), 100, ShopEntry.Type.WEAPON));
        out.add(new ShopEntry(new ItemStack(ModItems.CARLTON), 90, ShopEntry.Type.TOOL));
        ShopEntry stars = new ShopEntry(new ItemStack(ModItems.STARS), 5, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(net.minecraft.world.entity.player.Player player) {
                return player instanceof net.minecraft.server.level.ServerPlayer sp
                        && org.agmas.morpheus.logic.CarltonHandler.summonManyAround(sp);
            }
        };
        stars.setFailedMessage(net.minecraft.network.chat.Component.translatable("shop.morpheus.stars.fail"));
        out.add(stars);
        ShopEntry waltz = new ShopEntry(new ItemStack(ModItems.WALTZ), 300, ShopEntry.Type.WEAPON) {
            // 走 SRE 的商店冷却：框架自己查 isShopOnCooldown、买成功后自己写，不再碰物品冷却
            @Override
            public int getPurchaseCooldownTicks() {
                return WALTZ_COOLDOWN_TICKS;
            }

            @Override
            public boolean onBuy(net.minecraft.world.entity.player.Player player) {
                return player instanceof net.minecraft.server.level.ServerPlayer sp
                        && org.agmas.morpheus.logic.WaltzHandler.begin(sp);
            }
        };
        waltz.setFailedMessage(net.minecraft.network.chat.Component.translatable("shop.morpheus.waltz.fail"));
        out.add(waltz);
        out.add(new ShopEntry(new ItemStack(TMMItems.CROWBAR), 35, ShopEntry.Type.TOOL));
        return out;
    }
}
