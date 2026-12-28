package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.cca.MorpheusComponents;
import org.agmas.morpheus.cca.MorpheusSelectComponent;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.morpheus.init.ModEntities;
import org.agmas.morpheus.init.ModItems;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 卡尔顿的放置、回收、场上上限。 */
public final class CarltonHandler {

    public static final int MAX_ALIVE = 5;
    public static final double PLACE_RANGE = 6.0D;
    public static final double RECLAIM_RANGE = 4.0D;
    public static final double SELECT_RANGE = 10.0D;
    public static final double STARS_RADIUS = 5.0D;

    private CarltonHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("CarltonHandler ready");
    }

    public static boolean isMorpheus(Player player) {
        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(player.level());
        if (world == null) {
            return false;
        }
        return world.isRole(player, MorpheusRole.MORPHEUS);
    }

    /** 该主人名下在场上的卡尔顿。owner 为 null 时返回全部。 */
    public static List<CarltonEntity> aliveOf(Level level, UUID owner) {
        // Y 用全范围：冲刺是直接改坐标，能落到 minBuildHeight 以下（虚空），
        // 用 buildHeight 当边界会让这些实体查不到，局末清场就漏掉了。
        AABB box = new AABB(-30000000, -30000000, -30000000,
                30000000, 30000000, 30000000);
        // Query the loaded entity index. A spatial query here walks 3,750,002 X columns.
        List<CarltonEntity> result = new ArrayList<>(MAX_ALIVE);
        if (level instanceof ServerLevel server) {
            server.getEntities(ModEntities.CARLTON,
                    e -> !e.isRemoved() && (owner == null || owner.equals(e.getOwner()))
                            && box.intersects(e.getBoundingBox()), result);
            // Preserve section order for selection ties and the waltz fallback.
            result.sort(Comparator.comparingLong(e -> net.minecraft.core.SectionPos.of(e).asLong()));
        }
        return result;
    }

    public static boolean canSummon(Player player) {
        if (!isMorpheus(player)) {
            return false;
        }
        return aliveOf(player.level(), player.getUUID()).size() < MAX_ALIVE;
    }

    public static CarltonEntity summonAt(Level level, Player owner, Vec3 pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        // 场上上限统一收在这里：任何路径要生都要过这道门
        if (owner == null || aliveOf(level, owner.getUUID()).size() >= MAX_ALIVE) {
            return null;
        }
        CarltonEntity entity = new CarltonEntity(ModEntities.CARLTON, serverLevel);
        entity.setOwner(owner.getUUID());
        entity.moveTo(pos.x, pos.y, pos.z, owner.getYRot(), 0.0F);
        serverLevel.addFreshEntity(entity);
        return entity;
    }

    public static CarltonEntity byId(Level level, UUID id) {
        if (id == null) {
            return null;
        }
        for (CarltonEntity e : aliveOf(level, null)) {
            if (id.equals(e.getUUID())) {
                return e;
            }
        }
        return null;
    }

    /** 群星高高挂：以最近的卡尔顿为中心，随机位置补到上限。 */
    /** 群星高高挂：找中心（被选择 > 被附身 > 最近），把场上其他卡尔顿聚到
     *  半径 5 格内的随机位置；不足上限才消耗物品栏里的卡尔顿补足。 */
    public static boolean summonManyAround(ServerPlayer player) {
        if (!isMorpheus(player)) {
            return false;
        }
        CarltonEntity center = resolveFocus(player);
        if (center == null) {
            return false;
        }
        List<CarltonEntity> all = aliveOf(player.level(), player.getUUID());
        for (CarltonEntity e : all) {
            if (e == center) {
                continue;
            }
            Vec3 pos = around(player, center);
            e.moveTo(pos.x, pos.y, pos.z, e.getYRot(), e.getXRot());
        }
        int alive = all.size();
        while (alive < MAX_ALIVE) {
            if (!consumeCarltonItem(player)) {
                break;
            }
            Vec3 pos = around(player, center);
            if (summonAt(player.level(), player, pos) == null) {
                break;
            }
            alive++;
        }
        return true;
    }

    /** 群星的中心：被选择的卡尔顿 > 附身中的 > 最近的。 */
    public static CarltonEntity resolveFocus(ServerPlayer player) {
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(player);
        if (sel != null && sel.getCarlton().isPresent()) {
            CarltonEntity picked = byId(player.level(), sel.getCarlton().get());
            if (picked != null) {
                return picked;
            }
        }
        CarltonEntity hold = StaffHandler.possessedOf(player);
        if (hold != null) {
            return hold;
        }
        return nearest(player, SELECT_RANGE);
    }

    private static Vec3 around(ServerPlayer player, CarltonEntity center) {
        double ang = player.getRandom().nextDouble() * Math.PI * 2.0D;
        double r = 1.0D + player.getRandom().nextDouble() * (STARS_RADIUS - 1.0D);
        return center.position().add(Math.cos(ang) * r, 0.0D, Math.sin(ang) * r);
    }

    private static boolean consumeCarltonItem(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ModItems.CARLTON)) {
                s.shrink(1);
                return true;
            }
        }
        return false;
    }

    public static void reclaim(ServerPlayer player, CarltonEntity entity) {
        entity.discard();
        ItemStack back = new ItemStack(ModItems.CARLTON);
        if (!player.getInventory().add(back)) {
            player.drop(back, false);
        }
    }

    /** 局初/局末清场：场上全部卡尔顿直接移除，不走掉落与死亡流程。 */
    public static void clearAll(Level level) {
        if (level == null) {
            return;
        }
        for (CarltonEntity e : aliveOf(level, null)) {
            e.discard();
        }
    }

    /** 离玩家最近的卡尔顿，超出 range 返 null。 */
    public static CarltonEntity nearest(Player player, double range) {
        CarltonEntity best = null;
        double bestDist = range * range;
        for (CarltonEntity e : aliveOf(player.level(), player.getUUID())) {
            double d = player.distanceToSqr(e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }
}
