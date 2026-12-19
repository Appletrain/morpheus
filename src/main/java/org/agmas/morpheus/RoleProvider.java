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
