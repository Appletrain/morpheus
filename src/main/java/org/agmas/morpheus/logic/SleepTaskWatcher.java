package org.agmas.morpheus.logic;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.init.ModItems;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 其他玩家完成睡觉任务时，全部莫菲丝各得一个卡尔顿物品（无范围限制，进背包）。 */
public final class SleepTaskWatcher {

    /** 去重窗口，同一玩家短时间只算完成一次。 */
    private static final long DEDUP_TICKS = 40L;

    private static final Map<UUID, Long> LAST_REWARD = new HashMap<>();

    private SleepTaskWatcher() {
    }

    public static void init() {
        Morpheus.LOGGER.info("SleepTaskWatcher ready");
    }

    /** 由 SleepTask.isFulfilled 返回 true 时调用。 */
    public static void onSleepTaskCompleted(Player sleeper) {
        if (!(sleeper instanceof ServerPlayer sp) || sp.server == null) {
            return;
        }
        long now = sp.level().getGameTime();
        Long last = LAST_REWARD.get(sp.getUUID());
        if (last != null && now - last < DEDUP_TICKS) {
            return;
        }
        LAST_REWARD.put(sp.getUUID(), now);

        int given = 0;
        // 睡觉完成没有范围限制：全部莫菲丝各得一个，不限距离、不限维度。
        for (ServerPlayer other : sp.server.getPlayerList().getPlayers()) {
            if (!CarltonHandler.isMorpheus(other)) {
                continue;
            }
            ItemStack stack = new ItemStack(ModItems.CARLTON);
            if (!other.getInventory().add(stack)) {
                other.drop(stack, false);
            }
            given++;
        }
        Morpheus.LOGGER.info("[Sleep] {} done sleep task, carlton given={}",
                sp.getName().getString(), given);
    }

    public static void clearAll() {
        LAST_REWARD.clear();
    }
}
