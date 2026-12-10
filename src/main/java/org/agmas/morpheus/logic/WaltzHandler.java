package org.agmas.morpheus.logic;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.WaltzCamPayload;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 碰碰圆舞曲：进入舞曲后，被选中的卡尔顿在半径 6 内自动朝向最近玩家，持续 40 秒。
 * 结束条件：场上已经没有卡尔顿了，或者时间到。选中那只消失只是停转，不换目标、不退出。
 */
public final class WaltzHandler {

    public static final int DURATION_TICKS = 800;
    public static final double FACE_RANGE = 6.0D;

    private static final class Active {
        final long until;
        final UUID bound;

        Active(long until, UUID bound) {
            this.until = until;
            this.bound = bound;
        }
    }

    /** 玩家 UUID -> 舞曲状态。 */
    private static final Map<UUID, Active> ACTIVE = new HashMap<>();

    private WaltzHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("WaltzHandler ready");
    }

    public static boolean begin(ServerPlayer owner) {
        CarltonEntity target = CarltonHandler.nearest(owner, CarltonHandler.SELECT_RANGE);
        if (target == null) {
            return false;
        }
        ACTIVE.put(owner.getUUID(),
                new Active(owner.level().getGameTime() + DURATION_TICKS, target.getUUID()));
        ServerPlayNetworking.send(owner, new WaltzCamPayload(target.position(), true));
        return true;
    }

    public static void tick(ServerPlayer owner) {
        Active active = ACTIVE.get(owner.getUUID());
        if (active == null || !(owner.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        long now = serverLevel.getGameTime();
        List<CarltonEntity> field = CarltonHandler.aliveOf(serverLevel, owner.getUUID());

        if (field.isEmpty() || now >= active.until) {
            ACTIVE.remove(owner.getUUID());
            ServerPlayNetworking.send(owner, new WaltzCamPayload(owner.position(), false));
            return;
        }

        CarltonEntity bound = null;
        for (CarltonEntity c : field) {
            if (c.getUUID().equals(active.bound)) {
                bound = c;
                break;
            }
        }
        if (bound == null) {
            return;
        }

        Player best = null;
        double bestDist = FACE_RANGE * FACE_RANGE;
        for (Player p : serverLevel.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && !p.getUUID().equals(owner.getUUID()))) {
            double d = bound.distanceToSqr(p);
            if (d <= bestDist) {
                bestDist = d;
                best = p;
            }
        }
        if (best != null) {
            double dx = best.getX() - bound.getX();
            double dz = best.getZ() - bound.getZ();
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            bound.setYRot(yaw);
            bound.setYHeadRot(yaw);
        }
    }

    public static boolean isDancing(CarltonEntity e) {
        for (Active a : ACTIVE.values()) {
            if (a.bound.equals(e.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** 局末/局初清场：先把还挂着的相机放掉，再清表。 */
    public static void clearAll(net.minecraft.server.MinecraftServer server) {
        if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (ACTIVE.remove(player.getUUID()) != null) {
                    ServerPlayNetworking.send(player, new WaltzCamPayload(player.position(), false));
                }
            }
        }
        ACTIVE.clear();
    }
}
