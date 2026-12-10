package org.agmas.morpheus.shop;

import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.init.ModItems;

import java.util.ArrayList;
import java.util.List;

/** 莫菲丝商店。条目用实例覆写 getShopEntries 返回，不走 map。 */
public final class MorpheusShopHandler {

    private MorpheusShopHandler() {
    }

    public static List<ShopEntry> getEntries() {
        List<ShopEntry> out = new ArrayList<>(6);
        out.add(new ShopEntry(new ItemStack(ModItems.STAFF), 100, ShopEntry.Type.WEAPON));
        out.add(new ShopEntry(new ItemStack(ModItems.CARLTON), 90, ShopEntry.Type.TOOL));
        out.add(new ShopEntry(new ItemStack(ModItems.STARS), 5, ShopEntry.Type.TOOL));
        out.add(new ShopEntry(new ItemStack(ModItems.WALTZ), 300, ShopEntry.Type.WEAPON));
        out.add(new ShopEntry(new ItemStack(TMMItems.CROWBAR), 35, ShopEntry.Type.TOOL));
        return out;
    }
}
