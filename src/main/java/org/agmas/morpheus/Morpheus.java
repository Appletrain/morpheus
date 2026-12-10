package org.agmas.morpheus;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.morpheus.init.ModEntities;
import org.agmas.morpheus.init.ModItems;
import org.agmas.morpheus.game.roles.killer.MorpheusSkills;
import org.agmas.morpheus.init.ModRoles;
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
import org.agmas.morpheus.net.SelectKeyPayload;
import org.agmas.morpheus.net.WaltzCamPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Morpheus implements ModInitializer {
    public static final String MOD_ID = "morpheus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Loading Morpheus...");

        PayloadTypeRegistry.playS2C().register(PossessPayload.TYPE, PossessPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PossessExitPayload.TYPE, PossessExitPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SelectKeyPayload.TYPE, SelectKeyPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(WaltzCamPayload.TYPE, WaltzCamPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CarltonMarkPayload.TYPE, CarltonMarkPayload.CODEC);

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

        ServerPlayNetworking.registerGlobalReceiver(PossessExitPayload.TYPE, (payload, context) ->
                context.server().execute(() -> StaffHandler.release(context.player())));

        ServerPlayNetworking.registerGlobalReceiver(SelectKeyPayload.TYPE, (payload, context) ->
                context.server().execute(() -> StaffHandler.selectByLook(context.player())));

        // 局初与局末清场：这四张表都是内存状态，不清会跨局。
        OnGameStarted.EVENT.register(level -> clearSession(level.getServer()));
        OnGameEnd.EVENT.register((level, world) -> clearSession(level.getServer()));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            CarltonMarkSync.tick(server);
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
        MorpheusDreamHandler.clearAll();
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
