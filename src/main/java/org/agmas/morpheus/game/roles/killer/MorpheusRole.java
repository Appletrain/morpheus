package org.agmas.morpheus.game.roles.killer;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.init.ModItems;
import org.agmas.morpheus.shop.MorpheusShopHandler;

import java.awt.Color;
import java.util.List;

/** 莫菲丝 - 杀手阵营。法杖操控卡尔顿，卡尔顿击杀不计游戏时间。 */
public class MorpheusRole extends NormalRole {

    public static final ResourceLocation MORPHEUS_ID = Morpheus.id("morpheus");
    public static final int MORPHEUS_COLOR = new Color(120, 70, 150).getRGB();
    public static final SRERole MORPHEUS;

    public MorpheusRole(ResourceLocation identifier, int color, boolean isInnocent, boolean canUseKiller,
                        SRERole.MoodType moodType, int maxSprintTime, boolean canSeeTime) {
        super(identifier, color, isInnocent, canUseKiller, moodType, maxSprintTime, canSeeTime);
    }

    static {
        MORPHEUS = TMMRoles.registerRole(new MorpheusRole(
                MORPHEUS_ID,
                MORPHEUS_COLOR,
                false,
                true,
                SRERole.MoodType.FAKE,
                Integer.MAX_VALUE,
                true
        ))
                .setOccupiedRoleCount(1)
                .setCanBeRandomedByOtherRoles(false)
                .setCanSetSpawnInfoInConfig(false)
                .setDefaultMax(1)
                .setDefaultEnableChance(10000)
                .setCanSeeCoin(true);
    }

    /** 开局自带法杖：未进 RoleInitialItems 静态表，走默认物品路径发放。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(new ItemStack(ModItems.STAFF));
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        return MorpheusShopHandler.getEntries();
    }

    public static void init() {
        Morpheus.LOGGER.info("Registered role: MORPHEUS={}", MORPHEUS_ID);
    }
}
