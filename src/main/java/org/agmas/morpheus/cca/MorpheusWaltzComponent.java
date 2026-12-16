package org.agmas.morpheus.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 圆舞曲状态挂在玩家身上：到期时刻、绑定那只、开曲时钉住的位置。
 * 到期时刻记的是墙钟毫秒不是游戏刻——服务器掉 tick 时游戏刻会拖，
 * 而主人要的是真实四十秒，所以这里跟系统时钟走。
 */
public class MorpheusWaltzComponent implements RoleComponent {

    private final Player player;
    private long untilMs;
    private UUID bound;
    private Vec3 lock;

    public MorpheusWaltzComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        untilMs = 0L;
        bound = null;
        lock = null;
    }

    @Override
    public void clear() {
        init();
    }

    // 只在服务端用。客户端要的东西走 WaltzHudPayload 与 WaltzPickPayload 单独推，不走同步 NBT。
    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
    }

    public boolean isActive() {
        return bound != null && System.currentTimeMillis() < untilMs;
    }

    public void start(long untilMsIn, UUID boundIn, Vec3 lockIn) {
        this.untilMs = untilMsIn;
        this.bound = boundIn;
        this.lock = lockIn;
    }

    public long getUntilMs() {
        return untilMs;
    }

    public UUID getBound() {
        return bound;
    }

    public void setBound(UUID id) {
        this.bound = id;
    }

    public Vec3 getLock() {
        return lock;
    }
}
