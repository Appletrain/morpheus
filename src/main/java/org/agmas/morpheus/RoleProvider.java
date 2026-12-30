package org.agmas.morpheus;

import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.morpheus.game.roles.killer.MorpheusSkills;
import org.agmas.morpheus.logic.CarltonHandler;
import org.agmas.morpheus.logic.CarltonMarkSync;
import org.agmas.morpheus.logic.MorpheusClockHandler;
import org.agmas.morpheus.logic.MorpheusDreamHandler;
import org.agmas.morpheus.logic.PlayerDeathWatcher;
import org.agmas.morpheus.logic.SleepTaskWatcher;
import org.agmas.morpheus.logic.StaffHandler;
import org.agmas.morpheus.logic.WaltzHandler;

public final class RoleProvider implements RoleBehaviorBootstrap {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleBindings registrar) {
        registrar.bind(MorpheusRole.MORPHEUS);
    }

    @Override
    public void onCommitted() {
        MorpheusSkills.init();
        CarltonHandler.init();
        StaffHandler.init();
        WaltzHandler.init();
        MorpheusClockHandler.init();
        MorpheusDreamHandler.init();
        SleepTaskWatcher.init();
        PlayerDeathWatcher.init();

        io.wifi.starrailexpress.contract.economy.QuestEvents.TASK_FULFILLED.register((player, task) -> {
            if ("SLEEP".equals(task)) SleepTaskWatcher.onSleepTaskCompleted(player);
        });

        // 局初与局末清场：这四张表都是内存状态，不清会跨局。
        OnGameStarted.EVENT.register(level -> clearSession(level.getServer()));
        // 织梦机是 morpheus 命名空间，SRE 开局冷却表扫不到它，安全时间自己补一份。
        // 时长直接取玩家身上 SAFE_TIME 的剩余时间，不去读 SREConfig。
        OnGameStarted.EVENT.register(level -> {
            for (ServerPlayer player : level.players()) {
                if (!CarltonHandler.isMorpheus(player)) {
                    continue;
                }
                net.minecraft.world.effect.MobEffectInstance safe =
                        player.getEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME);
                if (safe != null && safe.getDuration() > 0) {
                    player.getCooldowns().addCooldown(org.agmas.morpheus.init.ModItems.STAFF, safe.getDuration());
                }
            }
        });
        // 枪与狙击的非玩家目标走公开战斗契约：让射线可选中卡尔顿，命中后（已由 ServerWeaponPipeline 校验射程与视线）一击即散。
        io.wifi.starrailexpress.contract.combat.WeaponUsePredicates.EXTRA_TARGET.register(
                target -> target instanceof org.agmas.morpheus.content.entity.CarltonEntity && !target.isRemoved());
        io.wifi.starrailexpress.contract.combat.WeaponCombatEvents.AFTER_GUN_FIRED.register(
                io.wifi.starrailexpress.contract.combat.WeaponCombatEvents.PHASE_ROLE_MECHANIC,
                (ctx, verdict, targetEliminated) -> {
                    if (verdict.resolvedTarget() instanceof org.agmas.morpheus.content.entity.CarltonEntity carlton
                            && !carlton.isRemoved()) {
                        carlton.hurt(ctx.shooter().damageSources().playerAttack(ctx.shooter()), 1.0F);
                    }
                });
        OnGameEnd.EVENT.register((level, world) -> clearSession(level.getServer()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            CarltonMarkSync.tick(server);
            WaltzHandler.tickHud(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                StaffHandler.tick(player);
                WaltzHandler.tick(player);
                MorpheusClockHandler.tick(player);
            }
        });
    }

    /** 局末与局初都要走一遍，先放掉正在生效的视角再清表。 */
    private static void clearSession(net.minecraft.server.MinecraftServer server) {
        StaffHandler.releaseAll(server);
        WaltzHandler.clearAll(server);
        MorpheusClockHandler.clearAll();
        SleepTaskWatcher.clearAll();
        PlayerDeathWatcher.clearAll();
        CarltonMarkSync.clearAll(server);
        if (server != null) {
            for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
                CarltonHandler.clearAll(level);
            }
        }
    }
}
