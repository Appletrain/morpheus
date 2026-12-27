package org.agmas.morpheus.logic;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.cca.MorpheusComponents;
import org.agmas.morpheus.cca.MorpheusSelectComponent;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.PossessPayload;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    /** 普通形态冲刺的蓄力时长：按下后这么久才真的冲出去。圆舞曲冲刺不蓄力。 */
    public static final int DASH_CHARGE_TICKS = 10;
    /** 玩家 UUID -> 蓄力到期 tick（按下那一刻已经没有回头路）。 */
    private static final Map<UUID, Long> CHARGE_UNTIL = new HashMap<>();
    /** 玩家 UUID -> 法杖冷却到期 tick。 */
    private static final Map<UUID, Long> COOLDOWN_UNTIL = new HashMap<>();
    /** 玩家 UUID ->) 附身期间被钉住的本体位置。 */
    private static final Map<UUID, Vec3> ANCHOR = new HashMap<>();
    /** 由我们塞进副手那件左件的玩家。只收回自己塞的，不动玩家原本的副手物品。 */
    private static final Set<UUID> OFFHAND_GIVEN = new HashSet<>();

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
            return false;
        }
        if (player.isShiftKeyDown()) {
            release(player);
            return true;
        }
        CarltonEntity current;
        if (isPossessing(player)) {
            current = possessedOf(player);
            if (current == null) {
                release(player);
                return false;
            }
        } else {
            // 没选中的时候，右键直接控制十格内最近的那只，不切视角。
            current = CarltonHandler.nearest(player, CarltonHandler.SELECT_RANGE);
            if (current == null) {
                return false;
            }
        }
        if (onCooldown(player)
                || player.getCooldowns().isOnCooldown(org.agmas.morpheus.init.ModItems.STAFF)) {
            return false;
        }
        if (!current.canDash()) {
            return false;
        }
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6D) {
            return false;
        }
        // 按下只登记蓄力，DASH_CHARGE_TICKS 之后在 tick 里由当时的方向冲出去。
        CHARGE_UNTIL.put(player.getUUID(), player.level().getGameTime() + DASH_CHARGE_TICKS);
        // 音效在按下这一刻播（不等到真冲出去）
        player.level().playSound(null, current.blockPosition(),
                org.agmas.morpheus.init.ModSounds.CARLTON_DASH,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.0F);
        return true;
    }

    /** 蓄力到期就冲。方向在冲的那一刻现取，所以蓄力期间转头会跟着偏。 */
    private static void tickCharge(ServerPlayer player) {
        Long due = CHARGE_UNTIL.get(player.getUUID());
        if (due == null) {
            return;
        }
        if (player.isDeadOrDying() || player.isSpectator()) {
            CHARGE_UNTIL.remove(player.getUUID());
            return;
        }
        if (player.level().getGameTime() < due) {
            return;
        }
        CHARGE_UNTIL.remove(player.getUUID());
        CarltonEntity current = isPossessing(player)
                ? possessedOf(player)
                : CarltonHandler.nearest(player, CarltonHandler.SELECT_RANGE);
        if (current == null || !current.isAlive() || !current.canDash()) {
            return;
        }
        Vec3 look = player.getLookAngle();
        if (look.lengthSqr() < 1.0E-6D) {
            return;
        }
        current.dash(look, false);
        current.setYRot(player.getYRot());
        setCooldown(player, DASH_COOLDOWN_TICKS);
        // 接 SRE 物品表：空放也进遮罩，与内部表同步
        player.getCooldowns().addCooldown(
                org.agmas.morpheus.init.ModItems.STAFF, DASH_COOLDOWN_TICKS);
    }

    public static void possess(ServerPlayer player, CarltonEntity target) {
        POSSESSED.put(player.getUUID(), target.getUUID());
        MorpheusSelectComponent ps = MorpheusComponents.getSelect(player);
        if (ps != null) {
            ps.setCarlton(target.getUUID());
        }
        ANCHOR.putIfAbsent(player.getUUID(), player.position());
        ServerPlayNetworking.send(player, new PossessPayload(target.getId()));
    }

    /** 左键按视线选：服务端从眼睛沿视线找，命中哪只选哪只。不判距离、不判遮挡。 */
    /**
     * 左键按视线选。两槽并存：先算自己名下的卡尔顿，命中就写卡尔顿槽；没命中再算玩家，命中写玩家槽。
     * 点同一个目标清那一槽（卡尔顿清槽连带退附身），点另一个目标覆盖同一槽，点空地两槽都不动。
     * 服务端从眼睛沿视线找，不判距离、不判遮挡。选玩家无距离限制，阵营筛选也只在服务端做。
     */
    public static boolean selectByLook(ServerPlayer player, Vec3 eyeIn, Vec3 dirIn) {
        // 舞曲期间主手是圆舞曲道具，不是法杖，所以补一条「正在舞曲中」；否则视角里左键全被挡在门外。
        if (!player.getMainHandItem().is(org.agmas.morpheus.init.ModItems.STAFF)
                && !WaltzHandler.isWaltzing(player)) {
            return false;
        }
        if (!CarltonHandler.isMorpheus(player)) {
            return false;
        }
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(player);
        if (sel == null) {
            return false;
        }
        // 射线起点方向由客户端给（圆舞曲视角相机飘在体外十格），只接受本体附近的范围
        Vec3 eye = eyeIn;
        Vec3 dir = dirIn;
        if (dir == null || dir.lengthSqr() < 1.0E-6D
                || eye == null || eye.distanceToSqr(player.position()) > 64.0D * 64.0D) {
            eye = player.getEyePosition(1.0F);
            dir = player.getViewVector(1.0F);
        }
        Vec3 end = eye.add(dir.normalize().scale(LOOK_RANGE));

        CarltonEntity bestCarlton = null;
        double bestDist = LOOK_RANGE * LOOK_RANGE;
        for (CarltonEntity e : CarltonHandler.aliveOf(player.level(), player.getUUID())) {
            java.util.Optional<Vec3> hit = e.getBoundingBox().inflate(0.3D).clip(eye, end);
            if (hit.isEmpty()) {
                continue;
            }
            double d = eye.distanceToSqr(hit.get());
            if (d < bestDist) {
                bestDist = d;
                bestCarlton = e;
            }
        }
        if (bestCarlton != null) {
            java.util.Optional<UUID> cur = sel.getCarlton();
            if (cur.isPresent() && cur.get().equals(bestCarlton.getUUID())) {
                sel.clearCarlton();
                release(player);
                return true;
            }
            sel.setCarlton(bestCarlton.getUUID());
            // 舞曲期间本体被钉住、相机已交给圆舞曲覆盖，这里只记槽不进附身
            if (!WaltzHandler.isDancing(bestCarlton)) {
                possess(player, bestCarlton);
            }
            return true;
        }

        // 选玩家只在圆舞曲视角里做：常态手持法杖左键只认卡尔顿，不换目标。
        if (!WaltzHandler.isWaltzing(player)) {
            return false;
        }
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
            return false;
        }
        Player bestPlayer = null;
        double bestPDist = LOOK_RANGE * LOOK_RANGE;
        for (Player p : serverLevel.getPlayers(x -> x.isAlive() && !x.isSpectator()
                && !x.getUUID().equals(player.getUUID()))) {
            java.util.Optional<Vec3> hit = p.getBoundingBox().inflate(0.4D).clip(eye, end);
            if (hit.isEmpty()) {
                continue;
            }
            double d = eye.distanceToSqr(hit.get());
            if (d < bestPDist) {
                bestPDist = d;
                bestPlayer = p;
            }
        }
        if (bestPlayer != null) {
            java.util.Optional<UUID> cur = sel.getTarget();
            if (cur.isPresent() && cur.get().equals(bestPlayer.getUUID())) {
                sel.clearTarget();
            } else {
                sel.setTarget(bestPlayer.getUUID());
            }
            return true;
        }
        return false;
    }


    /**
     * 客户端算完命中的那只，这里只落槽，不再重算射线。
     * 槽语义与 selectByLook 一致：同则清、异则覆盖、点空地客户端不发包所以两槽都不动。
     */
    public static boolean pickSlot(ServerPlayer player, int kind, java.util.UUID id) {
        if (id == null || !CarltonHandler.isMorpheus(player)) {
            return false;
        }
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(player);
        if (sel == null) {
            return false;
        }
        if (kind == org.agmas.morpheus.net.SelectPickPayload.KIND_CARLTON) {
            CarltonEntity picked = null;
            for (CarltonEntity e : CarltonHandler.aliveOf(player.level(), player.getUUID())) {
                if (e.getUUID().equals(id)) {
                    picked = e;
                    break;
                }
            }
            if (picked == null) {
                return false;
            }
            java.util.Optional<java.util.UUID> cur = sel.getCarlton();
            if (cur.isPresent() && cur.get().equals(id)) {
                sel.clearCarlton();
                release(player);
                return true;
            }
            sel.setCarlton(id);
            // 舞曲期间只记槽；常态才进附身
            if (!WaltzHandler.isDancing(picked)) {
                possess(player, picked);
            }
            return true;
        }
        if (kind == org.agmas.morpheus.net.SelectPickPayload.KIND_TARGET) {
            if (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) {
                return false;
            }
            net.minecraft.world.entity.player.Player other = serverLevel.getPlayerByUUID(id);
            if (other == null || !other.isAlive() || other.isSpectator()
                    || other.getUUID().equals(player.getUUID())) {
                return false;
            }
            java.util.Optional<java.util.UUID> cur = sel.getTarget();
            if (cur.isPresent() && cur.get().equals(id)) {
                sel.clearTarget();
            } else {
                sel.setTarget(id);
            }
            return true;
        }
        return false;
    }

    /**
     * 圆舞曲里那只被消耗、原地生了接替，附身表与选中槽还记着旧 UUID。
     * 只在本就有这只时才跟着换：不替玩家补一个他没选的槽。
     * 同批换掉，就不会有「记着的那只不在了」的中间态，也就不会走 release 清相机。
     */
    public static void rebindPossession(ServerPlayer player, java.util.UUID oldId, CarltonEntity born) {
        if (oldId == null || born == null) {
            return;
        }
        java.util.UUID cur = POSSESSED.get(player.getUUID());
        if (cur != null && cur.equals(oldId)) {
            POSSESSED.put(player.getUUID(), born.getUUID());
            ServerPlayNetworking.send(player, new PossessPayload(born.getId()));
        }
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(player);
        if (sel != null && sel.getCarlton().isPresent() && sel.getCarlton().get().equals(oldId)) {
            sel.setCarlton(born.getUUID());
        }
    }

    public static void release(ServerPlayer player) {
        ANCHOR.remove(player.getUUID());
        CHARGE_UNTIL.remove(player.getUUID());
        MorpheusSelectComponent rs = MorpheusComponents.getSelect(player);
        if (rs != null) {
            rs.clearCarlton();
        }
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
        CHARGE_UNTIL.clear();
        ANCHOR.clear();
        OFFHAND_GIVEN.clear();
    }

    /** 每 tick 校验：附身目标没了、人变旁观、拿的不是法杖，就收。 */
    public static void tick(ServerPlayer player) {
        tickCharge(player);
        syncOffhand(player);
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

    /** 主手是织梦机就把左手那件塞进副手；主手切走就收回（只收自己塞的）。 */
    private static void syncOffhand(ServerPlayer player) {
        boolean holding = player.getMainHandItem().is(org.agmas.morpheus.init.ModItems.STAFF);
        ItemStack off = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND);
        UUID id = player.getUUID();
        if (holding) {
            if (off.isEmpty()) {
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,
                        new ItemStack(org.agmas.morpheus.init.ModItems.STAFF_OFF));
                OFFHAND_GIVEN.add(id);
            }
        } else if (OFFHAND_GIVEN.remove(id)
                && off.is(org.agmas.morpheus.init.ModItems.STAFF_OFF)) {
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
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
