package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.CarltonMarkPayload;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 每只卡尔顿各标 6 格内最近的一名非杀手玩家，合并去重后推给主人。 */
public final class CarltonMarkSync {

    private static final double MARK_RANGE = 6.0D;
    private static final int INTERVAL = 10;
    private static int ticker = 0;

    private CarltonMarkSync() {
    }

    public static void clearAll(MinecraftServer server) {
        ticker = 0;
        if (server == null) {
            return;
        }
        CarltonMarkPayload empty = new CarltonMarkPayload(List.of());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, empty);
        }
    }

    public static void tick(MinecraftServer server) {
        ticker = (ticker + 1) % INTERVAL;
        if (ticker != 0) {
            return;
        }
        for (ServerPlayer owner : server.getPlayerList().getPlayers()) {
            push(owner);
        }
    }

    private static void push(ServerPlayer owner) {
        if (!CarltonHandler.isMorpheus(owner)) {
            return;
        }
        List<CarltonEntity> mine = CarltonHandler.aliveOf(owner.level(), owner.getUUID());
        if (mine.isEmpty()) {
            ServerPlayNetworking.send(owner, new CarltonMarkPayload(List.of()));
            return;
        }
        Set<UUID> out = new LinkedHashSet<>();
        for (CarltonEntity c : mine) {
            Player best = null;
            double bestDist = MARK_RANGE * MARK_RANGE;
            for (Player p : owner.level().players()) {
                if (p.getUUID().equals(owner.getUUID())) {
                    continue;
                }
                if (!p.isAlive() || p.isSpectator()) {
                    continue;
                }
                if (isKillerSide(owner, p)) {
                    continue;
                }
                double d = c.distanceToSqr(p);
                if (d <= bestDist) {
                    bestDist = d;
                    best = p;
                }
            }
            if (best != null) {
                out.add(best.getUUID());
            }
        }
        ServerPlayNetworking.send(owner, new CarltonMarkPayload(new ArrayList<>(out)));
    }

    private static boolean isKillerSide(ServerPlayer owner, Player p) {
        SREGameWorldComponent world = SREGameWorldComponent.KEY.get(owner.level());
        if (world == null) {
            return false;
        }
        SRERole role = world.getRole(p);
        return role != null && role.canUseKiller();
    }
}
