package org.agmas.morpheus.content.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import io.wifi.starrailexpress.game.GameUtils;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.logic.CarltonHandler;
import org.agmas.morpheus.logic.StaffHandler;

import java.util.List;
import java.util.UUID;

/** 卡尔顿：法杖操控冲刺、命中玩家以自身换取击杀。受伤即消失。 */
public class CarltonEntity extends PathfinderMob {

    public static final int DASH_COOLDOWN_TICKS = 40;

    private UUID owner;
    private int dashCooldown = 0;
    private boolean dashing = false;
    private Vec3 dashDir = Vec3.ZERO;
    private int dashTicks = 0;
    /** 圆舞曲形态剩余寿命，只在服务端走。 */
    private int waltzTicks = 0;
    /** 闹钟隐身：同步到客户端，只影响渲染，不参与命中判定。 */
    private static final EntityDataAccessor<Boolean> DATA_HIDDEN =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.BOOLEAN);
    /** 主人 UUID 也要同步：客户端画标记要判断这只归谁，普通字段在客户端恒为 null。 */
    private static final EntityDataAccessor<java.util.Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    /** 形态：0 常态（不转、无括号、命中即消失、一直存在），1 圆舞曲（自动转、有括号、有限寿命）。 */
    public static final int FORM_NORMAL = 0;
    public static final int FORM_WALTZ = 1;
    private static final EntityDataAccessor<Integer> DATA_FORM =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.INT);
    /** 冲刺状态同步：客户端只读这三项自己推演，冲刺期间的位置包一律丢弃。 */
    private static final EntityDataAccessor<Boolean> DATA_DASHING =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<org.joml.Vector3f> DATA_DASH_DIR =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_DASH_TICKS =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.INT);
    /** 冲刺起点：客户端从这一点起推，与服务端同起点同步数，终点必然对齐。 */
    private static final EntityDataAccessor<org.joml.Vector3f> DATA_DASH_START =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.VECTOR3);
    /** 客户端本地推演计数：-1 表示未开始。 */
    private int localDashTicks = -1;
    /** 客户端本地起跑墙钟：按真实时间推，服务端掉 tick 也匀速，不跟它走。 */
    private long dashStartMs = -1L;
    /** 客户端判定：这一趟冲刺已经报过命中了，不重复发。 */
    private boolean hitReported = false;
    private static final long DASH_TICK_MS = 50L;

    public CarltonEntity(EntityType<? extends CarltonEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HIDDEN, false);
        builder.define(DATA_OWNER, java.util.Optional.empty());
        builder.define(DATA_FORM, FORM_NORMAL);
        builder.define(DATA_DASHING, false);
        builder.define(DATA_DASH_DIR, new org.joml.Vector3f(0.0F, 0.0F, 0.0F));
        builder.define(DATA_DASH_TICKS, DASH_TICKS);
        builder.define(DATA_DASH_START, new org.joml.Vector3f(0.0F, 0.0F, 0.0F));
    }

    public int getForm() {
        return this.entityData.get(DATA_FORM);
    }

    public boolean isWaltzForm() {
        return getForm() == FORM_WALTZ;
    }

    /** 切到圆舞曲形态并给寿命（tick）。传 0 表示变回常态、清掉寿命。 */
    public void setForm(int form, int lifeTicks) {
        this.entityData.set(DATA_FORM, form);
        this.waltzTicks = lifeTicks;
    }

    public int getWaltzTicks() {
        return waltzTicks;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    public UUID getOwner() {
        return this.entityData.get(DATA_OWNER).orElse(owner);
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
        this.entityData.set(DATA_OWNER, java.util.Optional.ofNullable(owner));
    }

    @Override
    protected void registerGoals() {
        // 不主动移动，位移全部由法杖操控
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) {
            owner = tag.getUUID("Owner");
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // 贴墙窒息不该算伤害：冲刺是直接挪坐标，钻进方块后靠再冲一次脱身
        if (source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
            return false;
        }
        if (this.level().isClientSide()) {
            return false;
        }
        this.discard();
        this.level().playSound(null, this.blockPosition(),
                org.agmas.morpheus.init.ModSounds.CARLTON_VANISH,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.0F);
        return true;
    }

    /** 空手右键回收：只有主人本人、4 格内。 */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (owner == null || !owner.equals(player.getUUID())) {
            return InteractionResult.PASS;
        }
        if (player.distanceTo(this) > CarltonHandler.RECLAIM_RANGE) {
            return InteractionResult.PASS;
        }
        CarltonHandler.reclaim((ServerPlayer) player, this);
        return InteractionResult.SUCCESS;
    }

    public boolean isHidden() {
        return this.entityData.get(DATA_HIDDEN);
    }

    public void setHidden(boolean hidden) {
        this.entityData.set(DATA_HIDDEN, hidden);
        this.setInvisible(hidden);
    }

    public boolean canDash() {
        return dashCooldown <= 0 && !dashing;
    }

    /** 冲刺总距离 6 格：浮空穿墙，每 tick 直接改坐标，不走物理也不吃摩擦。 */
    public static final double DASH_DISTANCE = 6.0D;
    /** 步数 8：同样 6 格，每 tick 挪 0.75；0.4 秒冲完，约 15 格/秒。 */
    public static final int DASH_TICKS = 8;
    public static final double DASH_STEP = DASH_DISTANCE / DASH_TICKS;

    /** 命中判定外扩 0.3：本体 0.6 + 外扩 0.6 = 宽 1.2，判定宽必须 ≥ 每 tick 位移（现 0.75）。 */
    public static final double HIT_INFLATE = 0.3D;

    public void dash(Vec3 direction) {
        if (!canDash()) {
            return;
        }
        // 不再抹掉 y：跟着视线走，朝上朝下都能冲
        if (direction.lengthSqr() < 1.0E-6D) {
            return;
        }
        this.dashDir = direction.normalize();
        this.dashTicks = DASH_TICKS;
        this.dashing = true;
        this.dashCooldown = DASH_COOLDOWN_TICKS;
        this.setDeltaMovement(Vec3.ZERO);
        // 只同步「开冲」这一件事：方向与总步数。之后客户端自己按 tick 推。
        this.entityData.set(DATA_DASH_START, new org.joml.Vector3f(
                (float) this.getX(), (float) this.getY(), (float) this.getZ()));
        this.entityData.set(DATA_DASH_DIR, new org.joml.Vector3f(
                (float) this.dashDir.x, (float) this.dashDir.y, (float) this.dashDir.z));
        this.entityData.set(DATA_DASH_TICKS, DASH_TICKS);
        this.entityData.set(DATA_DASHING, true);
        this.hitReported = false;
        if (!this.level().isClientSide()) {
            this.level().playSound(null, this.blockPosition(),
                    org.agmas.morpheus.init.ModSounds.CARLTON_DASH,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.75F, 1.0F);
        }
    }

    /**
     * 冲刺是每 tick 0.75 格的匀速直线，服务端也一 tick 一发位置包。
     * 原版 lerpTo 会按 steps 分几步收敛，包来得越密越追不上，观感就是「一格一格」。
     * 这里直接对齐到服务端位置，不做插值缓冲。
     */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // 冲刺期间位置由客户端本地推演，位置包完全不参与，连插值目标都不接。
        if (this.entityData.get(DATA_DASHING)) {
            this.setRot(yRot, xRot);
            return;
        }
        double dx = x - this.getX();
        double dz = z - this.getZ();
        if (dx * dx + dz * dz > 0.0025D) {
            Morpheus.LOGGER.info("[dashprobe] lerp gap target={} {} cur={} {} steps={}", x, z, this.getX(), this.getZ(), steps);
        }
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    /** 客户端本地推演：读到开冲标记那帧起算，之后每 tick 自己挪一步，不再等位置包。 */
    private void tickClientDash() {
        int total = this.entityData.get(DATA_DASH_TICKS);
        if (!this.entityData.get(DATA_DASHING)) {
            if (this.localDashTicks > 0) {
                snapToStep(total);
                Morpheus.LOGGER.info("[dashprobe] tail-fill done={}", total);
            }
            this.localDashTicks = -1;
            this.dashStartMs = -1L;
            // 客户端这份实体只有这里能把 hitReported 还原：服务端那次没认（目标已死/已不在冲）
            // 若不还原，这只以后每一趟都报不出命中，表现是能冲、撞到人却杀不了。
            this.hitReported = false;
            return;
        }
        if (this.localDashTicks < 0) {
            this.localDashTicks = total;
            this.dashStartMs = System.currentTimeMillis();
        }
        long elapsed = System.currentTimeMillis() - this.dashStartMs;
        int done = (int) Math.min((long) total, elapsed / DASH_TICK_MS + 1L);
        snapToStep(done);
        this.localDashTicks = total - done;
    }

    /** 客户端判定用：这只现在是不是在冲（读同步位，两端都可用）。 */
    public boolean isDashingNow() {
        return this.entityData.get(DATA_DASHING);
    }

    /** 这一趟冲刺客户端是否已经报过命中，报过不重复发。 */
    public boolean isHitReported() {
        return this.hitReported;
    }

    public void markHitReported() {
        this.hitReported = true;
    }

    /** 服务端收到客户端报的命中：校验这只还在冲、目标合法，再结算。 */
    public boolean handleClientHit(Player victim) {
        if (this.level().isClientSide() || !this.dashing || this.isRemoved()) {
            return false;
        }
        if (victim == null || !victim.isAlive() || victim.isSpectator()
                || victim.getUUID().equals(owner)) {
            return false;
        }
        onHitPlayer(victim);
        return true;
    }

    /** 绝对坐标落位：从起点算到第 done 步，中途谁写过都会被覆盖，不累积。 */
    private void snapToStep(int done) {
        org.joml.Vector3f st = this.entityData.get(DATA_DASH_START);
        org.joml.Vector3f rd = this.entityData.get(DATA_DASH_DIR);
        Vec3 dir = new Vec3(rd.x, rd.y, rd.z);
        if (dir.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 n = dir.normalize();
        this.setPos(st.x + n.x * DASH_STEP * done,
                st.y + n.y * DASH_STEP * done,
                st.z + n.z * DASH_STEP * done);
    }

    @Override
    public void tick() {
        boolean client = this.level().isClientSide();
        boolean dashingNow = this.entityData.get(DATA_DASHING);
        // 客户端冲刺期间位置由本地推演独占：先把原版从位置包反推出来的速度清零，
        // 否则 super.tick() 里的 travel 会再推一次位置，隔一拍就把推演结果打回上一步。
        if (client && dashingNow) {
            this.setDeltaMovement(Vec3.ZERO);
        }
        // 浮空穿墙：位移不交给物理，直接挪坐标，因此不受碰撞与重力影响
        if (!client && this.dashing && this.dashTicks > 0) {
            this.setPos(this.getX() + this.dashDir.x * DASH_STEP,
                    this.getY() + this.dashDir.y * DASH_STEP,
                    this.getZ() + this.dashDir.z * DASH_STEP);
            this.setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
        if (client) {
            if (dashingNow) {
                this.setDeltaMovement(Vec3.ZERO);
            }
            this.tickClientDash();
            return;
        }
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        // 舞曲形态不自己计时：终态由 WaltzHandler.tick 按 until 统一 discard。
        // 原先在这里自减 waltzTicks，区块不加载时不走，时长能超过 40 秒。
        if (!dashing) {
            return;
        }
        this.dashTicks--;
        // 命中由客户端判并报上来（handleClientHit），服务端这里不再自己扫人
        if (this.dashTicks <= 0) {
            this.dashing = false;
            this.entityData.set(DATA_DASHING, false);
        }
    }

    /** 命中玩家：消耗自身并击杀。击杀者是主人，主人不在就按无主处理。 */
    protected void onHitPlayer(Player target) {
        ServerPlayer killer = null;
        if (owner != null && this.level() instanceof ServerLevel serverLevel) {
            killer = serverLevel.getServer().getPlayerList().getPlayer(owner);
        }
        if (killer != null && !target.getUUID().equals(owner) && target instanceof ServerPlayer victim) {
            // 常态形态击杀不增加游戏时间：先记旧值，结算完把涨的那部分扣回去
            io.wifi.starrailexpress.cca.SREGameTimeComponent time =
                    io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY.get(victim.level());
            // 算不算圆舞曲击杀看主人此刻在不在舞曲里，不看这只的形态快照：
            // 舞曲中途换选的那只没经过 begin 的 setForm，形态仍是常态。
            boolean waltz = org.agmas.morpheus.logic.WaltzHandler.isWaltzing(killer);
            int before = time == null ? 0 : time.getTime();
            GameUtils.killPlayer(victim, true, killer, Morpheus.id("carlton_dash"), false);
            if (!waltz && time != null) {
                int diff = time.getTime() - before;
                if (diff > 0) {
                    time.addTime(-diff);
                }
            }
            StaffHandler.setCooldown(killer, StaffHandler.DASH_KILL_COOLDOWN_TICKS);
            // 接 SRE 的冷却遮罩：法杖进 600 tick 物品冷却，和内部表同步
            killer.getCooldowns().addCooldown(
                    org.agmas.morpheus.init.ModItems.STAFF, StaffHandler.DASH_KILL_COOLDOWN_TICKS);
            // 击杀即接替：在尸体位置再生成一只。任何形态都走这一条，
            // 先撤掉自己再 summonAt，否则满员（5 只）时过不了那道门，击杀白打。
            this.discard();
            CarltonEntity born = CarltonHandler.summonAt(victim.level(), killer, victim.position());
            if (born != null) {
                if (waltz) {
                    // 时长归玩家组件管，实体只带形态标记，不再继承 tick 寿命
                    born.setForm(FORM_WALTZ, 0);
                }
                // 接替的那只 UUID 是新的：附身表与选中槽还记着旧的那只，同批换掉
                org.agmas.morpheus.logic.StaffHandler.rebindPossession(killer, this.getUUID(), born);
                if (waltz) {
                    // 舞曲绑定同理，不回写就再也冲不了
                    org.agmas.morpheus.logic.WaltzHandler.rebind(killer, born);
                }
            }
        }
    }
}
