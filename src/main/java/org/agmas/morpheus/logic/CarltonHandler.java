package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.morpheus.init.ModEntities;
import org.agmas.morpheus.init.ModItems;

import java.util.List;
import java.util.UUID;

/** 卡尔顿的放置、回收、场上上限。 */
public final class CarltonHandler {

    public static final int MAX_ALIVE = 5;
    public static final double PLACE_RANGE = 6.0D;
    public static final double RECLAIM_RANGE = 4.0D;
    public static final double SELECT_RANGE = 10.0D;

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
        AABB box = new AABB(-30000000, level.getMinBuildHeight(), -30000000,
                30000000, level.getMaxBuildHeight(), 30000000);
        return level.getEntitiesOfClass(CarltonEntity.class, box,
                e -> owner == null || owner.equals(e.getOwner()));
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
    public static boolean summonManyAround(ServerPlayer player) {
        if (!isMorpheus(player)) {
            return false;
        }
        CarltonEntity center = nearest(player, SELECT_RANGE);
        if (center == null) {
            return false;
        }
        int alive = aliveOf(player.level(), player.getUUID()).size();
        if (alive >= MAX_ALIVE) {
            return false;
        }
        while (alive < MAX_ALIVE) {
            double ang = player.getRandom().nextDouble() * Math.PI * 2.0D;
            double r = 1.5D + player.getRandom().nextDouble() * 3.5D;
            Vec3 pos = center.position().add(Math.cos(ang) * r, 0.0D, Math.sin(ang) * r);
            if (summonAt(player.level(), player, pos) == null) {
                break;
            }
            alive++;
        }
        return true;
    }

    public static void reclaim(ServerPlayer player, CarltonEntity entity) {
        entity.discard();
        ItemStack back = new ItemStack(ModItems.CARLTON);
        if (!player.getInventory().add(back)) {
            player.drop(back, false);
        }
        Morpheus.LOGGER.info("[Carlton] reclaimed by {}", player.getName().getString());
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
