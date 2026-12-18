package org.agmas.morpheus;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.wifi.starrailexpress.event.AllowPlayerPunching;
import io.wifi.starrailexpress.event.IsPlayerPunchable;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.morpheus.init.ModEntities;
import org.agmas.morpheus.init.ModItems;
import org.agmas.morpheus.init.ModSounds;
import org.agmas.morpheus.game.roles.killer.MorpheusSkills;
import org.agmas.morpheus.init.ModRoles;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.logic.CarltonHandler;
import org.agmas.morpheus.logic.CarltonMarkSync;
import org.agmas.morpheus.logic.MorpheusClockHandler;
import org.agmas.morpheus.logic.MorpheusDreamHandler;
import org.agmas.morpheus.logic.PlayerDeathWatcher;
import org.agmas.morpheus.logic.SleepTaskWatcher;
import org.agmas.morpheus.logic.StaffHandler;
import org.agmas.morpheus.logic.WaltzHandler;
import org.agmas.morpheus.net.CarltonMarkPayload;
import org.agmas.morpheus.net.PossessExitPayload;
import org.agmas.morpheus.net.PossessPayload;
import org.agmas.morpheus.net.DreamSelectPayload;
import org.agmas.morpheus.net.SelectKeyPayload;
import org.agmas.morpheus.net.WaltzCamPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Morpheus implements ModInitializer {
    public static final String MOD_ID = "morpheus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        io.wifi.starrailexpress.contract.economy.QuestEvents.TASK_FULFILLED.register((player, task) -> {
            if ("SLEEP".equals(task)) org.agmas.morpheus.logic.SleepTaskWatcher.onSleepTaskCompleted(player);
        });
        LOGGER.info("Loading Morpheus...");

        PayloadTypeRegistry.playS2C().register(PossessPayload.TYPE, PossessPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PossessExitPayload.TYPE, PossessExitPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(DreamSelectPayload.TYPE, DreamSelectPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(org.agmas.morpheus.net.CarltonHitPayload.TYPE, org.agmas.morpheus.net.CarltonHitPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SelectKeyPayload.TYPE, SelectKeyPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(org.agmas.morpheus.net.SelectPickPayload.TYPE, org.agmas.morpheus.net.SelectPickPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(org.agmas.morpheus.net.WaltzDashKeyPayload.TYPE, org.agmas.morpheus.net.WaltzDashKeyPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WaltzCamPayload.TYPE, WaltzCamPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CarltonMarkPayload.TYPE, CarltonMarkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(org.agmas.morpheus.net.WaltzHudPayload.TYPE, org.agmas.morpheus.net.WaltzHudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(org.agmas.morpheus.net.WaltzPickPayload.TYPE, org.agmas.morpheus.net.WaltzPickPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(org.agmas.morpheus.net.WaltzMusicPayload.TYPE, org.agmas.morpheus.net.WaltzMusicPayload.CODEC);

        ModSounds.init();
        ModItems.init();
        ModEntities.init();
        ModRoles.init();
        MorpheusSkills.init();
        CarltonHandler.init();
        StaffHandler.init();
        WaltzHandler.init();
        MorpheusClockHandler.init();
        MorpheusDreamHandler.init();
        SleepTaskWatcher.init();
        PlayerDeathWatcher.init();

        // 冲刺命中客户端判：这里只校验（是主人的、还在冲、目标合法且在判定盒里）再结算
        ServerPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.CarltonHitPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    ServerPlayer player = context.player();
                    if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level)) {
                        return;
                    }
                    net.minecraft.world.entity.Entity e = level.getEntity(payload.carltonId());
                    if (!(e instanceof CarltonEntity carlton)) {
                        return;
                    }
                    if (!player.getUUID().equals(carlton.getOwner())) {
                        return;
                    }
                    net.minecraft.world.entity.Entity v = level.getEntity(payload.victimId());
                    if (!(v instanceof net.minecraft.world.entity.player.Player victim)) {
                        return;
                    }
                    carlton.handleClientHit(victim);
                }));

        ServerPlayNetworking.registerGlobalReceiver(DreamSelectPayload.TYPE, (payload, context) ->
                context.server().execute(() -> MorpheusDreamHandler.useDream(context.player(), payload.target())));

        ServerPlayNetworking.registerGlobalReceiver(PossessExitPayload.TYPE, (payload, context) ->
                context.server().execute(() -> StaffHandler.release(context.player())));

        ServerPlayNetworking.registerGlobalReceiver(SelectKeyPayload.TYPE, (payload, context) ->
                context.server().execute(() -> {
                    StaffHandler.selectByLook(context.player(),
                            new net.minecraft.world.phys.Vec3(payload.ex(), payload.ey(), payload.ez()),
                            new net.minecraft.world.phys.Vec3(payload.dx(), payload.dy(), payload.dz()));
                }));

        ServerPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.SelectPickPayload.TYPE, (payload, context) ->
                context.server().execute(() -> StaffHandler.pickSlot(context.player(), payload.kind(), payload.id())));

        ServerPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.WaltzDashKeyPayload.TYPE, (payload, context) ->
                context.server().execute(() -> WaltzHandler.dashBound(context.player(), payload.yaw(), payload.pitch())));

        // 卡尔顿默认吃不到左键：SRE 只放行玩家本体与 LeftClickHurtable 物品，
        // 第三方实体必须显式注册这道门，否则左键直接穿过去。
        // 只注册 IsPlayerPunchable（gotPunchable 为真就直接放行），
        // 不动 AllowPlayerPunching，免得顺手把别的实体也放开。
        IsPlayerPunchable.EVENT.register(target -> target instanceof CarltonEntity);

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

        LOGGER.info("Morpheus loaded successfully!");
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

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}