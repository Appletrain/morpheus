package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 闹钟静悄悄：挑一只卡尔顿当锚 a，a 与 a 半径 5 内的其它卡尔顿进入隐身。
 * 非杀手玩家踏进 a 半径 3 时触发：a 半径 5 内每个隐身卡尔顿各对半径 5 内的玩家扣 20 理智（可叠加），
 * 随后全部卡尔顿收回，进入 60 秒冷却。
 */
public final class MorpheusClockHandler {

    public static final double HIDE_RADIUS = 5.0D;
    public static final double TRIGGER_RADIUS = 3.0D;
    public static final float SANITY_COST = -0.2F;
    public static final int COOLDOWN_TICKS = 1200;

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

    public static boolean onCooldown(Player owner) {
        Long until = COOLDOWN.get(owner.getUUID());
        return until != null && owner.level().getGameTime() < until;
    }

    /** 开启闹钟。返回是否成功。 */
    public static boolean activate(Player owner) {
        if (onCooldown(owner) || isActive(owner)) {
            return false;
        }
        CarltonEntity anchor = CarltonHandler.nearest(owner, CarltonHandler.SELECT_RANGE);
        if (anchor == null) {
            return false;
        }
        ANCHOR.put(owner.getUUID(), anchor.getUUID());
        List<CarltonEntity> around = new ArrayList<>();
        around.add(anchor);
        for (CarltonEntity e : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            if (!e.getUUID().equals(anchor.getUUID()) && e.distanceTo(anchor) <= HIDE_RADIUS) {
                around.add(e);
            }
        }
        for (CarltonEntity e : around) {
            e.setHidden(true);
        }
        return true;
    }

    /** 每 tick：查有没有非杀手玩家踏进锚点半径 3。 */
    public static void tick(Player owner) {
        UUID anchorId = ANCHOR.get(owner.getUUID());
        if (anchorId == null) {
            return;
        }
        CarltonEntity anchor = CarltonHandler.byId(owner.level(), anchorId);
        if (anchor == null || !anchor.isAlive()) {
            cancel(owner);
            return;
        }
        List<Player> intruders = owner.level().getEntitiesOfClass(Player.class,
                anchor.getBoundingBox().inflate(TRIGGER_RADIUS),
                p -> p.isAlive() && !p.isSpectator() && !isKillerSide(p));
        if (!intruders.isEmpty()) {
            trigger(owner, anchor);
        }
    }

    private static boolean isKillerSide(Player p) {
        return CarltonHandler.isMorpheus(p);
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
                    && p.distanceToSqr(pos) <= HIDE_RADIUS * HIDE_RADIUS)) {
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
                if (mood != null) {
                    mood.addMood(SANITY_COST);
                }
            }
        }
        for (CarltonEntity e : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            e.discard();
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
