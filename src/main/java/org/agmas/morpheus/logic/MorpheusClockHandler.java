package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 闹钟静悄悄：在准心 6 格处凭空生成一只卡尔顿当锚，锚与锚半径 5 内的其它卡尔顿进入隐身。
 * 非杀手玩家踏进锚半径 3 时触发：锚半径 5 内每个隐身卡尔顿各对自己半径 5 内的玩家扣 20 理智（可叠加），
 * 随后全部卡尔顿收回，进入 60 秒冷却。
 */
public final class MorpheusClockHandler {

    public static final double HIDE_RADIUS = 5.0D;
    public static final double TRIGGER_RADIUS = 3.0D;
    public static final float SANITY_COST = -0.2F;
    public static final int COOLDOWN_TICKS = 1200;
    /** 锚点音的循环周期（tick）：音频 2.02 秒，取 40 刚好接上。 */
    public static final int LOOP_TICKS = 40;

    /** 主人 UUID -> 锚点卡尔顿 UUID。 */
    private static final Map<UUID, UUID> ANCHOR = new HashMap<>();
    /** 主人 UUID -> 冷却到期 tick。 */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();

    private MorpheusClockHandler() {
    }

    public static void init() {
        Morpheus.LOGGER.info("MorpheusClockHandler ready");
    }

    public static boolean isActive(Player owner) {
        return ANCHOR.containsKey(owner.getUUID());
    }

    /** 这只在不在当闹钟锚：只有锚本身算隐身那只，半径内被连带的其它卡尔顿不算。 */
    public static boolean isAnchor(Player owner, CarltonEntity e) {
        if (owner == null || e == null) {
            return false;
        }
        UUID id = ANCHOR.get(owner.getUUID());
        return id != null && id.equals(e.getUUID());
    }

    public static boolean onCooldown(Player owner) {
        Long until = COOLDOWN.get(owner.getUUID());
        return until != null && owner.level().getGameTime() < until;
    }

    /** 开启闹钟。返回是否成功。 */
    public static boolean activate(Player owner) {
        if (onCooldown(owner) || isActive(owner)) {
            return false;
        }
        if (!CarltonHandler.canSummon(owner)) {
            return false;
        }
        BlockHitResult hit = (BlockHitResult) owner.pick(CarltonHandler.PLACE_RANGE, 0.0F, false);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            return false;
        }
        CarltonEntity anchor = CarltonHandler.summonAt(owner.level(), owner, hit.getLocation());
        if (anchor == null) {
            return false;
        }
        ANCHOR.put(owner.getUUID(), anchor.getUUID());
        anchor.setHidden(true);
        for (CarltonEntity e : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            if (!e.getUUID().equals(anchor.getUUID()) && e.distanceTo(anchor) <= HIDE_RADIUS) {
                e.setHidden(true);
            }
        }
        return true;
    }

    /** 每 tick：维持隐身范围同步，并查有没有非杀手玩家踏进锚点半径 3。 */
    public static void tick(Player owner) {
        UUID anchorId = ANCHOR.get(owner.getUUID());
        if (anchorId == null) {
            return;
        }
        CarltonEntity anchor = null;
        java.util.List<CarltonEntity> all = CarltonHandler.aliveOf(owner.level(), owner.getUUID());
        for (CarltonEntity e : all) {
            if (anchorId.equals(e.getUUID())) {
                anchor = e;
                break;
            }
        }
        if (anchor == null || !anchor.isAlive()) {
            cancel(owner);
            return;
        }
        // 锚存在期间循环音：每 40 tick 由服务端重播一次（音频 2.02 秒 = 40.4 tick），固定 6 格
        if (owner.level().getGameTime() % LOOP_TICKS == 0) {
            owner.level().playSound(null, anchor.blockPosition(),
                    org.agmas.morpheus.init.ModSounds.SILENT_CLOCK_LOOP,
                    net.minecraft.sounds.SoundSource.AMBIENT, 1.0F, 1.0F);
        }
        // 每 tick 同步：锚自己常隐，锚半径 5 内的其它卡尔顿隐，出圈的恢复
        for (CarltonEntity e : all) {
            if (e == anchor) {
                e.setHidden(true);
            } else {
                e.setHidden(e.distanceTo(anchor) <= HIDE_RADIUS);
            }
        }
        List<Player> intruders = owner.level().getEntitiesOfClass(Player.class,
                anchor.getBoundingBox().inflate(TRIGGER_RADIUS),
                p -> p.isAlive() && !p.isSpectator() && !isKillerSide(p));
        if (!intruders.isEmpty()) {
            trigger(owner, anchor);
        }
    }

    /** 杀手与杀手中立都不触发:按 isKillerTeam 判(isKiller 比它窄,canUseKiller 挡不住杀手中立)。 */
    private static boolean isKillerSide(Player p) {
        if (!(p instanceof ServerPlayer sp)) {
            return false;
        }
        SREGameWorldComponent world = SREGameWorldComponent.KEY.maybeGet(sp.level()).orElse(null);
        if (world == null) {
            return false;
        }
        SRERole role = world.getRole(sp);
        return role != null && role.isKillerTeam();
    }

    private static void trigger(Player owner, CarltonEntity anchor) {
        List<CarltonEntity> hidden = new ArrayList<>();
        for (CarltonEntity e : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            if (e.isHidden() && e.distanceTo(anchor) <= HIDE_RADIUS) {
                hidden.add(e);
            }
        }
        if (!(owner.level() instanceof ServerLevel serverLevel)) {
            cancel(owner);
            return;
        }
        for (CarltonEntity e : hidden) {
            Vec3 pos = e.position();
            for (Player p : serverLevel.getPlayers(p -> p.isAlive() && !p.isSpectator()
                    && !isKillerSide(p)
                    && p.distanceToSqr(pos) <= HIDE_RADIUS * HIDE_RADIUS)) {
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
                if (mood != null) {
                    mood.addMood(SANITY_COST);
                }
            }
        }
        serverLevel.playSound(null, anchor.blockPosition(),
                org.agmas.morpheus.init.ModSounds.SILENT_CLOCK,
                net.minecraft.sounds.SoundSource.AMBIENT, 1.6F, 1.0F);
        for (CarltonEntity e : hidden) {
            // 收回而不是凭空消失：手上那只退回背包，塞不下就丢脚下
            if (owner instanceof ServerPlayer sp) {
                CarltonHandler.reclaim(sp, e);
            } else {
                e.discard();
            }
        }
        ANCHOR.remove(owner.getUUID());
        COOLDOWN.put(owner.getUUID(), owner.level().getGameTime() + COOLDOWN_TICKS);
    }

    public static void cancel(Player owner) {
        ANCHOR.remove(owner.getUUID());
        for (CarltonEntity e : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            e.setHidden(false);
        }
    }

    public static void clearAll() {
        ANCHOR.clear();
        COOLDOWN.clear();
    }
}
