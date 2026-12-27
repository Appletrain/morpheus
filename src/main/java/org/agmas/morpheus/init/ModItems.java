package org.agmas.morpheus.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.item.CarltonItem;
import org.agmas.morpheus.content.item.MorpheusStaffItem;

public class ModItems {
    public static final MorpheusStaffItem STAFF = new MorpheusStaffItem(new Item.Properties().stacksTo(1));
    /** 副手件：主手拿织梦机时自动塞进副手，只画左手模型，不能右键。 */
    public static final MorpheusStaffItem STAFF_OFF = new MorpheusStaffItem(new Item.Properties().stacksTo(1), Morpheus.id("morpheus_staff_left"), true);
    public static final CarltonItem CARLTON = new CarltonItem(new Item.Properties());
    public static final Item STARS = new Item(new Item.Properties().stacksTo(1));
    public static final Item WALTZ = new Item(new Item.Properties().stacksTo(1));

    public static void init() {
        Registry.register(BuiltInRegistries.ITEM, Morpheus.id("morpheus_staff"), STAFF);
        Registry.register(BuiltInRegistries.ITEM, Morpheus.id("morpheus_staff_off"), STAFF_OFF);
        Registry.register(BuiltInRegistries.ITEM, Morpheus.id("carlton"), CARLTON);
        Registry.register(BuiltInRegistries.ITEM, Morpheus.id("stars"), STARS);
        Registry.register(BuiltInRegistries.ITEM, Morpheus.id("waltz"), WALTZ);
    }
}
