package org.agmas.morpheus.logic;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.PossessPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 法杖：选最近卡尔顿、附身视角、操控冲刺。 */
public final class StaffHandler {

    /** 未选中时右键自动挑最近卡尔顿的范围。左键选中不受它限制。 */
    public static final double SELECT_RANGE = 10.0D;
    public static final int DASH_COOLDOWN_TICKS = 200;
    public static final int DASH_KILL_COOLDOWN_TICKS = 600;
    public static final double DASH_DISTANCE = 6.0D;
    /** 左键按视线选的最远距离。不判方块遮挡，墙后也选得到。 */
    public static final double LOOK_RANGE = 128.0D;

    /** 玩家 UUID -> 正在附身的卡尔顿 UUID。不落盘，掉线即失效。 */
    private static final Map<UUID, UUID> POSSESSED = new HashMap<>();
    /** 玩家 UUID -> 法杖冷却到期 tick。 */
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
    /** 玩家 UUID ->) 附身期间被钉住的本体位置。 */
    private static final Map<UUID, Vec3> ANCHOR = new HashMap<>();

    private StaffHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("StaffHandler ready");
    }

    public static boolean isPossessing(Player player) {
        return POSSESSED.containsKey(player.getUUID());
    }

    public static CarltonEntity possessedOf(Player player) {
        UUID id = POSSESSED.get(player.getUUID());
        if (id == null) {
            return null;
        }
        for (CarltonEntity e : CarltonHandler.aliveOf(player.level(), null)) {
            if (id.equals(e.getUUID())) {
                return e;
            }
        }
        return null;
    }

    private static boolean onCooldown(Player player) {
        Long until = COOLDOWN_UNTIL.get(player.getUUID());
        return until != null && player.level().getGameTime() < until;
    }

    public static void setCooldown(Player player, int ticks) {
        COOLDOWN_UNTIL.put(player.getUUID(), player.level().getGameTime() + ticks);
    }

    /** 右键法杖。返回是否消费这次交互。 */
    public static boolean useStaff(ServerPlayer player) {
        if (!CarltonHandler.isMorpheus(player)) {
            Morpheus.LOGGER.info("[Staff] deny: not morpheus");
            return false;
        }
        if (player.isShiftKeyDown()) {
            release(player);
            Morpheus.LOGGER.info("[Staff] release (shift)");
            return true;
        }
        CarltonEntity current;
        if (isPossessing(player)) {
            current = possessedOf(player);
            if (current == null) {
                release(player);
                Morpheus.LOGGER.info("[Staff] deny: possessed carlton gone");
                return false;
            }
        } else {
            // 没选中的时候，右键直接控制十格内最近的那只，不切视角。
            current = CarltonHandler.nearest(player, CarltonHandler.SELECT_RANGE);
            if (current == null) {
                Morpheus.LOGGER.info("[Staff] deny: no carlton within {} blocks", CarltonHandler.SELECT_RANGE);
                return false;
            }
        }
        if (onCooldown(player)) {
            Morpheus.LOGGER.info("[Staff] deny: player cooldown");
            return false;
        }
        if (!current.canDash()) {
            Morpheus.LOGGER.info("[Staff] deny: carlton canDash=false");
            return false;
        }
        Vec3 look = player.getLookAngle();
        if (look.x * look.x + look.z * look.z < 1.0E-4D) {
            Morpheus.LOGGER.info("[Staff] deny: looking straight down, no flat dir");
            return false;
        }
        current.dash(new Vec3(look.x, 0.0D, look.z));
        current.setYRot(player.getYRot());
        setCooldown(player, DASH_COOLDOWN_TICKS);
        // 接 SRE/SRE 物品表：空放也进遮罩，与内部表同步
        player.getCooldowns().addCooldown(
                org.agmas.morpheus.init.ModItems.STAFF, DASH_COOLDOWN_TICKS);
        Morpheus.LOGGER.info("[Staff] dash look=({},{}) carltonPos={}",
                String.format("%.2f", look.x), String.format("%.2f", look.z), current.position());
        return true;
    }

    public static void possess(ServerPlayer player, CarltonEntity target) {
        POSSESSED.put(player.getUUID(), target.getUUID());
        ANCHOR.putIfAbsent(player.getUUID(), player.position());
        ServerPlayNetworking.send(player, new PossessPayload(target.getId()));
    }

    /** 左键按视线选：服务端从眼睛沿视线找，命中哪只选哪只。不判距离、不判遮挡。 */
    public static boolean selectByLook(ServerPlayer player) {
        if (!player.getMainHandItem().is(org.agmas.morpheus.init.ModItems.STAFF)) {
            return false;
        }
        if (!CarltonHandler.isMorpheus(player)) {
            return false;
        }
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition(1.0F);
        net.minecraft.world.phys.Vec3 look = player.getViewVector(1.0F);
        net.minecraft.world.phys.Vec3 end = eye.add(look.scale(LOOK_RANGE));

        CarltonEntity best = null;
        double bestDist = LOOK_RANGE * LOOK_RANGE;
        for (CarltonEntity e : CarltonHandler.aliveOf(player.level(), player.getUUID())) {
            java.util.Optional<net.minecraft.world.phys.Vec3> hit =
                    e.getBoundingBox().inflate(0.3D).clip(eye, end);
            if (hit.isEmpty()) {
                continue;
            }
            double d = eye.distanceToSqr(hit.get());
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        if (best == null) {
            Morpheus.LOGGER.info("[Staff] deny: nothing in sight");
            return false;
        }
        return select(player, best);
    }

    /** 左键选中：只有主人能选自己名下的卡尔顿，选中即进视角。 */
    public static boolean select(ServerPlayer player, CarltonEntity target) {
        if (!CarltonHandler.isMorpheus(player)) {
            return false;
        }
        if (!player.getMainHandItem().is(org.agmas.morpheus.init.ModItems.STAFF)) {
            return false;
        }
        if (target == null || !target.isAlive()) {
            return false;
        }
        if (!player.getUUID().equals(target.getOwner())) {
            return false;
        }
        possess(player, target);
        Morpheus.LOGGER.info("[Staff] select carlton={} eye={}", target.getId(), target.getEyePosition());
        return true;
    }

    public static void release(ServerPlayer player) {
        ANCHOR.remove(player.getUUID());
        if (POSSESSED.remove(player.getUUID()) != null) {
            ServerPlayNetworking.send(player, new PossessPayload(0));
        }
    }

    /** 局末/局初清场：先把还挂着视角的人放掉，再清表。 */
    public static void releaseAll(net.minecraft.server.MinecraftServer server) {
        if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                release(player);
            }
        }
        POSSESSED.clear();
        COOLDOWN_UNTIL.clear();
        ANCHOR.clear();
    }

    /** 每 tick 校验：附身目标没了、人变旁观、拿的不是法杖，就收。 */
    public static void tick(ServerPlayer player) {
        if (!isPossessing(player)) {
            return;
        }
        if (player.isDeadOrDying() || player.isSpectator()) {
            release(player);
            return;
        }
        CarltonEntity target = possessedOf(player);
        if (target == null || !target.isAlive()) {
            release(player);
            return;
        }
        target.setYRot(player.getYRot());
        target.setYHeadRot(player.getYRot());
        lockBody(player);
    }

    /** 附身期间本体钉在原地：位置写回锚点，水平速度清零，保留竖直分量让重力正常。 */
    private static void lockBody(ServerPlayer player) {
        Vec3 anchor = ANCHOR.get(player.getUUID());
        if (anchor == null) {
            return;
        }
        player.setDeltaMovement(0.0D, player.getDeltaMovement().y, 0.0D);
        player.setPos(anchor.x, anchor.y, anchor.z);
        player.fallDistance = 0.0F;
    }
}
