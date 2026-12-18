package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;

import java.util.UUID;

/**
 * 美梦无尽时：把目标的现有任务清空，只塞一只睡觉任务。
 * 不走技能栏，由背包屏的玩家列表触发。
 * 冷却走框架 SkillState（SREAbilityPlayerComponent 每 tick 自减并同步），不自建计时器。
 */
public final class MorpheusDreamHandler {

    public static final int COOLDOWN_TICKS = 1200;
    /** 只为在 skillStates 里占一个键，不是注册进技能列表的定义。 */
    public static final net.minecraft.resources.ResourceLocation DREAM_KEY = Morpheus.id("dream");

    private MorpheusDreamHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("MorpheusDreamHandler ready");
    }

    /** 冷却与安全时间都走框架那套判据，不自建。 */
    public static boolean blocked(Player owner) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(owner);
        return ability == null || !ability.canUseSkill(DREAM_KEY);
    }

    /** 服务端入口：校验目标后下发睡觉任务。返回是否成功。 */
    public static boolean useDream(ServerPlayer owner, UUID targetId) {
        if (owner == null || targetId == null) {
            return false;
        }
        if (!(owner.level() instanceof ServerLevel level)) {
            return false;
        }
        ServerPlayer target = level.getServer().getPlayerList().getPlayer(targetId);
        if (target == null || target == owner || target.level() != level || target.isSpectator()) {
            return false;
        }
        if (!PlayerParticipation.isActive(target)) {
            return false;
        }
        if (blocked(owner)) {
            return false;
        }
        return forceSleepTask(owner, target);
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
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(owner);
        if (ability != null) {
            ability.setSkillCooldown(DREAM_KEY, COOLDOWN_TICKS);
        }
        return true;
    }
}
