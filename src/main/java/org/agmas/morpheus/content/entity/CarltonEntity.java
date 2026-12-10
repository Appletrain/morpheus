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
    /** 闹钟隐身：同步到客户端，只影响渲染，不参与命中判定。 */
    private static final EntityDataAccessor<Boolean> DATA_HIDDEN =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.BOOLEAN);
    /** 主人 UUID 也要同步：客户端画标记要判断这只归谁，普通字段在客户端恒为 null。 */
    private static final EntityDataAccessor<java.util.Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(CarltonEntity.class, EntityDataSerializers.OPTIONAL_UUID);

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
        if (this.level().isClientSide()) {
            return false;
        }
        this.discard();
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
    /** 步数从 7 提到 12：同样 6 格，每 tick 只挪 0.5，画面上是连续推过去而不是一截一截跳。 */
    public static final int DASH_TICKS = 12;
    public static final double DASH_STEP = DASH_DISTANCE / DASH_TICKS;

    /** 命中判定外扩 0.3：一步 0.5 格（本体 0.6 + 外扩 0.6 = 宽 1.2），判定宽必须 ≥ 每 tick 位移才不会跳过细目标。 */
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
    }

    @Override
    public void tick() {
        // 浮空穿墙：位移不交给物理，直接挪坐标，因此不受碰撞与重力影响
        if (!this.level().isClientSide() && this.dashing && this.dashTicks > 0) {
            this.setPos(this.getX() + this.dashDir.x * DASH_STEP,
                    this.getY() + this.dashDir.y * DASH_STEP,
                    this.getZ() + this.dashDir.z * DASH_STEP);
            this.setDeltaMovement(Vec3.ZERO);
        }
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        if (!dashing) {
            return;
        }
        this.dashTicks--;
        // 命中判定：本体 0.6 外扩 0.3 得 1.2 宽，撞到任意存活、非旁观、非主人的玩家即结算
        List<Player> hit = this.level().getEntitiesOfClass(Player.class,
                this.getBoundingBox().inflate(HIT_INFLATE),
                p -> p.isAlive() && !p.isSpectator() && !p.getUUID().equals(owner));
        if (!hit.isEmpty()) {
            onHitPlayer(hit.get(0));
            return;
        }
        if (this.dashTicks <= 0) {
            this.dashing = false;
        }
    }

    /** 命中玩家：消耗自身并击杀。击杀者是主人，主人不在就按无主处理。 */
    protected void onHitPlayer(Player target) {
        ServerPlayer killer = null;
        if (owner != null && this.level() instanceof ServerLevel serverLevel) {
            killer = serverLevel.getServer().getPlayerList().getPlayer(owner);
        }
        if (killer != null && !target.getUUID().equals(owner) && target instanceof ServerPlayer victim) {
            GameUtils.killPlayer(victim, true, killer, Morpheus.id("carlton_dash"), false);
            StaffHandler.setCooldown(killer, StaffHandler.DASH_KILL_COOLDOWN_TICKS);
            // 接 SRE 的冷却遮罩：法杖进 600 tick 物品冷却，和内部表同步
            killer.getCooldowns().addCooldown(
                    org.agmas.morpheus.init.ModItems.STAFF, StaffHandler.DASH_KILL_COOLDOWN_TICKS);
        }
        this.discard();
    }
}
