package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.event.OnPlayerDeath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 莫菲丝十格内有人死亡时，莫菲丝在尸体位置得一只卡尔顿。 */
public final class PlayerDeathWatcher {

    /** 判定范围：死者周围这么远。 */
    public static final double REWARD_RANGE = 10.0D;
    /** 去重窗口，死亡流程可能触发多次。 */
    private static final long DEDUP_TICKS = 20L;

    private static final Map<UUID, Long> LAST_DEATH = new HashMap<>();

    private PlayerDeathWatcher() {
    }

    public static void init() {
        OnPlayerDeath.EVENT.register(PlayerDeathWatcher::onDeath);
        Morpheus.LOGGER.info("PlayerDeathWatcher ready");
    }

    private static void onDeath(Player dead, ResourceLocation reason) {
        if (!(dead instanceof ServerPlayer sp) || sp.server == null) {
            return;
        }
        long now = sp.level().getGameTime();
        Long last = LAST_DEATH.get(sp.getUUID());
        if (last != null && now - last < DEDUP_TICKS) {
            return;
        }
        LAST_DEATH.put(sp.getUUID(), now);

        int given = 0;
        double maxSqr = REWARD_RANGE * REWARD_RANGE;
        for (ServerPlayer other : sp.server.getPlayerList().getPlayers()) {
            if (!CarltonHandler.isMorpheus(other)) {
                continue;
            }
            // 以莫菲丝为圆心判十格：需求是「莫菲丝周围有玩家死亡」。
            if (other.level() != sp.level() || other.distanceToSqr(sp) > maxSqr) {
                continue;
            }
            Morpheus.LOGGER.info("[Death] {} reason={} dist={} waltz={} canSummon={} alive={}",
                    sp.getName().getString(), reason, other.distanceToSqr(sp),
                    WaltzHandler.isWaltzing(other), CarltonHandler.canSummon(other),
                    CarltonHandler.aliveOf(other.level(), other.getUUID()).size());
            // 圆舞曲期间一律不在这里补：卡尔顿击杀的那只已在 onHitPlayer 里原地接替
            if (WaltzHandler.isWaltzing(other)) {
                continue;
            }
            if (!CarltonHandler.canSummon(other)) {
                continue;
            }
            if (CarltonHandler.summonAt(other.level(), other, sp.position()) != null) {
                given++;
            }
        }
    }

    public static void clearAll() {
        LAST_DEATH.clear();
    }
}
