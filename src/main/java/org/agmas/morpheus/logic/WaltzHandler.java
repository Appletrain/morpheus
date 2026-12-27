package org.agmas.morpheus.logic;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.cca.MorpheusComponents;
import org.agmas.morpheus.cca.MorpheusSelectComponent;
import org.agmas.morpheus.cca.MorpheusWaltzComponent;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.WaltzCamPayload;
import org.agmas.morpheus.net.WaltzHudPayload;
import org.agmas.morpheus.net.WaltzMusicPayload;
import org.agmas.morpheus.net.WaltzPickPayload;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * 碰碰圆舞曲：开舞曲时定住一只卡尔顿（优先左键选中的那只），
 * 之后它只朝向左键点名的玩家、无视距离；没有点名就不转。
 * 结束条件只有两条：场上没有卡尔顿了，或者时间到。选中那只消失只是停转，不换目标、不退出。
 * 状态记在玩家 CCA 组件上（MorpheusWaltzComponent），不挂世界实体：实体所在区块不加载时
 * 实体 tick 不走，时长会飘；挂人身上人走到哪算到哪，掉线即随组件一起消失。
 * 时长记墙钟毫秒不记游戏刻：本机掉 tick 时游戏刻会拖，主人要的是真实四十秒。
 */
public final class WaltzHandler {

    public static final int DURATION_TICKS = 800;
    public static final long DURATION_MS = DURATION_TICKS * 50L;

    /** 自己正在舞曲里的人：由自己过期清。 */
    private static final Set<UUID> PARTICIPANTS = new HashSet<>();
    /** 收到过满条加无穷的旁观者：由「全场还有没有人 active」清，不看自己身上有没有组件。 */
    private static final Set<UUID> SPECTATORS = new HashSet<>();

    /** 音乐包含杀手阵营，与旁观者 HUD 分开记录。 */
    private static final MusicAudience MUSIC = new MusicAudience();

    static final class MusicAudience {
        private final Set<UUID> listeners = new HashSet<>();

        boolean update(UUID listener, boolean anyActive) {
            return anyActive ? listeners.add(listener) : listeners.remove(listener);
        }
    }

    private WaltzHandler() {
    }

    /** 每 tick 算好的冲刺方向（从绑定的卡尔顿指向左键选中的玩家），右键那一瞬直接取用。 */
    private record Aim(UUID carlton, Vec3 dir) {
    }

    private static final java.util.Map<UUID, Aim> AIM = new java.util.HashMap<>();

    public static void init() {
        Morpheus.LOGGER.info("WaltzHandler ready");
        // 掉线后重连必须重新推送音乐与 HUD。
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            PARTICIPANTS.remove(id);
            SPECTATORS.remove(id);
            MUSIC.listeners.remove(id);
        });
    }

    public static boolean begin(ServerPlayer owner) {
        MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(owner);
        if (comp == null) {
            return false;
        }
        // 疯魔那套：已在舞曲中直接拒，不许叠第二次刷新起点
        if (comp.isActive()) {
            return false;
        }
        CarltonEntity target = pickCarlton(owner);
        if (target == null) {
            return false;
        }
        // 被选中的这只切成圆舞曲形态：自动转、带括号、只在舞曲期间存在
        target.setForm(CarltonEntity.FORM_WALTZ, 0);
        // 开曲时把场上其余卡尔顿也一并切过去，闹钟放出来的那只锚不动
        for (CarltonEntity c : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
            if (!MorpheusClockHandler.isAnchor(owner, c)) {
                c.setForm(CarltonEntity.FORM_WALTZ, 0);
            }
        }
        comp.start(System.currentTimeMillis() + DURATION_MS, target.getUUID(), owner.position());
        ServerPlayNetworking.send(owner, new WaltzCamPayload(target.position(), true));
        pushHudStart(owner.server);
        return true;
    }

    private static void syncMusic(ServerPlayer listener, boolean anyActive) {
        if (MUSIC.update(listener.getUUID(), anyActive)) {
            ServerPlayNetworking.send(listener, new WaltzMusicPayload(anyActive));
        }
    }

    /** 开舞曲时定住的那只：优先用左键选中的，槽空或那只没了才退回十格最近。 */
    private static CarltonEntity pickCarlton(ServerPlayer owner) {
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(owner);
        if (sel != null) {
            Optional<UUID> id = sel.getCarlton();
            if (id.isPresent()) {
                for (CarltonEntity c : CarltonHandler.aliveOf(owner.level(), owner.getUUID())) {
                    if (c.getUUID().equals(id.get())) {
                        return c;
                    }
                }
            }
        }
        return CarltonHandler.nearest(owner, CarltonHandler.SELECT_RANGE);
    }

    /**
     * 换绑定：绑定的那只被击杀后会在原地生一只接替。
     * 不回写的话下一次冲刺按旧 UUID 找不到，表现为「只能冲一次」。
     * 附身表与选中槽同理：只在本就有这只时才改，不替玩家补一个他没选的槽。
     */
    public static void rebind(ServerPlayer owner, CarltonEntity born) {
        if (born == null) {
            return;
        }
        MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(owner);
        if (comp == null) {
            return;
        }
        UUID old = comp.getBound();
        comp.setBound(born.getUUID());
        if (old != null) {
            StaffHandler.rebindPossession(owner, old, born);
        }
    }

    public static void tick(ServerPlayer owner) {
        MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(owner);
        // 这里不能拿 comp.isActive() 当入口：到期那一刻 isActive 已经为假，
        // 结束分支就永远进不去，表现为圆舞曲不会结束、实体也不回收。只判「这场开过没」。
        if (comp == null || comp.getBound() == null || comp.getUntilMs() <= 0L
                || !(owner.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        long nowMs = System.currentTimeMillis();
        // 舞曲期间本体钉在开曲那刻的位置：客户端同时压输入，两端一起掐才不会走两步被拉回
        Vec3 lock = comp.getLock();
        if (lock != null) {
            owner.setDeltaMovement(0.0D, owner.getDeltaMovement().y, 0.0D);
            owner.setPos(lock.x, lock.y, lock.z);
            owner.fallDistance = 0.0F;
        }
        List<CarltonEntity> field = CarltonHandler.aliveOf(serverLevel, owner.getUUID());

        if (field.isEmpty() || nowMs >= comp.getUntilMs()) {
            boolean timedOut = nowMs >= comp.getUntilMs();
            comp.clear();
            // 时长只认组件这一份（墙钟）：到点由这里统一清场，实体自己不再倒计时
            if (timedOut) {
                for (CarltonEntity c : field) {
                    if (c.isWaltzForm()) {
                        CarltonHandler.reclaim(owner, c);
                    }
                }
            }
            AIM.remove(owner.getUUID());
            ServerPlayNetworking.send(owner, new WaltzCamPayload(owner.position(), false));
            return;
        }

        // 朝向跟着左键选中的那只走，与冲刺同一套解析
        CarltonEntity bound = resolveBound(owner, comp, field);
        if (bound == null) {
            return;
        }
        comp.setBound(bound.getUUID());
        // 舞曲中换选的那只没经过 begin 的 setForm：补上，否则渲染不认、结束也回收不到。
        if (!bound.isWaltzForm() && !MorpheusClockHandler.isAnchor(owner, bound)) {
            bound.setForm(CarltonEntity.FORM_WALTZ, 0);
        }

        Player best = null;
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(owner);
        if (sel != null && sel.getTarget().isPresent()) {
            Player picked = serverLevel.getPlayerByUUID(sel.getTarget().get());
            if (picked != null && picked.isAlive() && !picked.isSpectator()) {
                best = picked;
            }
        }
        if (best != null) {
            double dx = best.getX() - bound.getX();
            double dz = best.getZ() - bound.getZ();
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            bound.setYRot(yaw);
            bound.setYHeadRot(yaw);
            // 选中的方向和朝向同一份解析：这里顺手算好给右键用，右键不再自己算一遍。
            Vec3 aim = best.getEyePosition(1.0F).subtract(bound.getEyePosition(1.0F));
            if (aim.lengthSqr() > 1.0E-6D) {
                AIM.put(owner.getUUID(), new Aim(bound.getUUID(), aim));
            }
        } else {
            AIM.remove(owner.getUUID());
        }
    }

    /**
     * 按所有在线施放者的状态同步全场音乐与 HUD，最后一人离线或结束时才关音乐。
     * 判别「舞曲是否还在」看的是全场有没有人 active，不是收件人自己身上有没有组件 ——
     * 旁观者身上永远没有组件，按自己判会开出满条后下一 tick 立刻自己清掉（条一闪就没了）。
     */
    public static void tickHud(MinecraftServer server) {
        if (server == null) {
            return;
        }
        List<ServerPlayer> list = server.getPlayerList().getPlayers();
        boolean anyActive = false;
        for (ServerPlayer p : list) {
            MorpheusWaltzComponent c = MorpheusComponents.getWaltz(p);
            if (c != null && c.isActive()) {
                anyActive = true;
                break;
            }
        }
        for (ServerPlayer p : list) {
            UUID id = p.getUUID();
            syncMusic(p, anyActive);
            MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(p);
            if (comp != null && comp.isActive()) {
                PARTICIPANTS.add(id);
                SPECTATORS.remove(id);
                continue;
            }
            if (PARTICIPANTS.remove(id)) {
                ServerPlayNetworking.send(p, new WaltzHudPayload(false, 0L, DURATION_MS));
                ServerPlayNetworking.send(p, new WaltzPickPayload(null, null));
                continue;
            }
            if (!anyActive) {
                if (SPECTATORS.remove(id)) {
                    ServerPlayNetworking.send(p, new WaltzHudPayload(false, 0L, DURATION_MS));
                }
            } else if (!isKillerSide(p) && !SPECTATORS.contains(id)) {
                // 中途进场的旁观者也补一条满条
                ServerPlayNetworking.send(p, new WaltzHudPayload(true, -1L, DURATION_MS));
                SPECTATORS.add(id);
            }
        }
        // 兜底对账：Disconnect 事件漏掉时（掉线判定在下一 tick 才生效）也不会留死人。
        if (!PARTICIPANTS.isEmpty() || !SPECTATORS.isEmpty() || !MUSIC.listeners.isEmpty()) {
            Set<UUID> online = new HashSet<>();
            for (ServerPlayer p : list) {
                online.add(p.getUUID());
            }
            PARTICIPANTS.retainAll(online);
            SPECTATORS.retainAll(online);
            MUSIC.listeners.retainAll(online);
        }
    }

    /** 开曲那一瞬把 HUD 推给全场：自己在舞曲里看真实倒计时，其余非杀手看满条加无穷。 */
    public static void pushHudStart(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            syncMusic(p, true);
            MorpheusWaltzComponent mine = MorpheusComponents.getWaltz(p);
            if (mine != null && mine.isActive()) {
                ServerPlayNetworking.send(p, new WaltzHudPayload(true, mine.getUntilMs(), DURATION_MS));
                pushPick(p);
                PARTICIPANTS.add(id);
                SPECTATORS.remove(id);
            } else if (!isKillerSide(p)) {
                ServerPlayNetworking.send(p, new WaltzHudPayload(true, -1L, DURATION_MS));
                SPECTATORS.add(id);
            }
        }
    }

    /** 两个选中槽只在服务端，画括号的客户端拿不到，所以跟着 HUD 一起推。 */
    private static void pushPick(ServerPlayer p) {
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(p);
        if (sel == null) {
            ServerPlayNetworking.send(p, new WaltzPickPayload(null, null));
            return;
        }
        ServerPlayNetworking.send(p, new WaltzPickPayload(
                sel.getCarlton().orElse(null), sel.getTarget().orElse(null)));
    }

    /** 非杀手阵营才看得到无穷符号。阵营判定只能在服务端做。 */
    private static boolean isKillerSide(ServerPlayer p) {
        SREGameWorldComponent world = SREGameWorldComponent.KEY.maybeGet(p.level()).orElse(null);
        if (world == null) {
            return false;
        }
        SRERole role = world.getRole(p);
        return role != null && role.canUseKiller();
    }

    /**
     * 圆舞曲视角下右键：让绑定的那只卡尔顿沿相机朝向冲刺。
     * 视角期间本体被钉住，玩家自己的朝向不跟鼠标走，所以方向只能由客户端把相机角传上来。
     */
    public static void dashBound(ServerPlayer owner, float yaw, float pitch) {
        MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(owner);
        if (comp == null || !comp.isActive()) {
            return;
        }
        CarltonEntity bound = resolveBound(owner, comp, CarltonHandler.aliveOf(owner.level(), owner.getUUID()));
        if (bound == null) {
            return;
        }
        if (!bound.canDash()) {
            return;
        }
        // 已经在 tick 里每 tick 算好：直接取上一 tick 那一份（同一只卡尔顿才算数）。
        Aim cached = AIM.get(owner.getUUID());
        Player target = null;
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(owner);
        if (sel != null && sel.getTarget().isPresent()) {
            Player byId = owner.level().getPlayerByUUID(sel.getTarget().get());
            if (byId != null && byId.isAlive() && !byId.isSpectator()) {
                target = byId;
            }
        }
        Vec3 dir;
        if (target != null) {
            dir = (cached != null && cached.carlton().equals(bound.getUUID()))
                    ? cached.dir()
                    : target.getEyePosition(1.0F).subtract(bound.getEyePosition(1.0F));
        } else {
            double yawRad = Math.toRadians(yaw);
            double pitchRad = Math.toRadians(pitch);
            double cosPitch = Math.cos(pitchRad);
            dir = new Vec3(-Math.sin(yawRad) * cosPitch, -Math.sin(pitchRad), Math.cos(yawRad) * cosPitch);
        }
        if (dir.lengthSqr() < 1.0E-6D) {
            return;
        }
        bound.dash(dir);
        bound.setYRot(yaw);
        owner.level().playSound(null, bound.blockPosition(),
                net.minecraft.sounds.SoundEvents.ENDER_DRAGON_FLAP,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /**
     * 当前该操控哪只：左键选中槽里的那只优先，槽空或那只不在了才用开舞曲时绑定的。
     * 舞曲期间左键换选只写槽不切绑定，所以两边要对齐，不能各读各的。
     */
    private static CarltonEntity resolveBound(ServerPlayer owner, MorpheusWaltzComponent comp,
                                              List<CarltonEntity> field) {
        MorpheusSelectComponent sel = MorpheusComponents.getSelect(owner);
        if (sel != null && sel.getCarlton().isPresent()) {
            UUID want = sel.getCarlton().get();
            for (CarltonEntity c : field) {
                if (c.getUUID().equals(want)) {
                    return c;
                }
            }
        }
        UUID boundId = comp.getBound();
        if (boundId != null) {
            for (CarltonEntity c : field) {
                if (c.getUUID().equals(boundId)) {
                    return c;
                }
            }
        }
        return field.isEmpty() ? null : field.get(0);
    }

    /** 这只在不在跳舞：圆舞曲形态即跳舞期间那只，与「这个人是否在圆舞曲视角里」不是一件事。 */
    public static boolean isDancing(CarltonEntity e) {
        return e != null && e.isWaltzForm();
    }

    /** 这个人自己是否正在圆舞曲视角里（选人门要用）。 */
    public static boolean isWaltzing(ServerPlayer player) {
        MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(player);
        return comp != null && comp.isActive();
    }

    /** 局末/局初清场：先放相机，再关 HUD，最后清组件。顺序反了客户端会卡住。 */
    public static void clearAll(MinecraftServer server) {
        if (server != null) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                MorpheusWaltzComponent comp = MorpheusComponents.getWaltz(player);
                // 只判「这场开过没」：isActive 到期那一刻已经为假，用它当门会让过期组件不被清、
                // 相机包也不发，客户端固定相机残留并带进下一局。
                if (comp != null && comp.getBound() != null) {
                    comp.clear();
                }
                ServerPlayNetworking.send(player, new WaltzCamPayload(player.position(), false));
                ServerPlayNetworking.send(player, new WaltzHudPayload(false, 0L, DURATION_MS));
                ServerPlayNetworking.send(player, new WaltzPickPayload(null, null));
                ServerPlayNetworking.send(player, new WaltzMusicPayload(false));
            }
        }
        PARTICIPANTS.clear();
        SPECTATORS.clear();
        MUSIC.listeners.clear();
        AIM.clear();
    }
}
