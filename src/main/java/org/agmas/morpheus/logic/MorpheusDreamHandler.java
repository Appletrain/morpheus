package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.game.GameConstants;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 美梦无尽时：把目标的现有任务清空，只塞一只睡觉任务。
 * 原生 serverTick 里 generateTask 首句判 tasks 非空即返 null，任务表非空就不会再刷出别的。
 */
public final class MorpheusDreamHandler {

    public static final int COOLDOWN_TICKS = 1200;

    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private MorpheusDreamHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("MorpheusDreamHandler ready");
    }

    public static boolean onCooldown(Player owner) {
        Long until = COOLDOWN.get(owner.getUUID());
        return until != null && owner.level().getGameTime() < until;
    }

    public static boolean forceSleepTask(Player owner, Player target) {
        SREPlayerTaskComponent comp = SREPlayerTaskComponent.KEY.get(target);
        if (comp == null) {
            return false;
        }
        comp.tasks.clear();
        comp.parallelTaskTypes.clear();
        comp.tasks.put(SREPlayerTaskComponent.Task.SLEEP,
                new SREPlayerTaskComponent.SleepTask(GameConstants.SLEEP_TASK_DURATION));
        comp.sync();
        COOLDOWN.put(owner.getUUID(), owner.level().getGameTime() + COOLDOWN_TICKS);
        return true;
    }

    public static void clearAll() {
        COOLDOWN.clear();
    }
}
