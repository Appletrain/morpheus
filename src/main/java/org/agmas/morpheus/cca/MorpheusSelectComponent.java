package org.agmas.morpheus.cca;

import io.wifi.starrailexpress.api.RoleComponent;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

/**
 * 莫菲丝的两个选中槽：自己名下的卡尔顿、以及要点名的玩家。
 * 两槽并存互不覆盖；点同一个目标就清那一槽；点另一个目标覆盖同一槽。
 */
public class MorpheusSelectComponent implements RoleComponent {

    private final Player player;
    private UUID carlton;
    private UUID target;

    public MorpheusSelectComponent(Player player) {
        this.player = player;
    }

    @Override
    public Player getPlayer() {
        return player;
    }

    @Override
    public void init() {
        carlton = null;
        target = null;
    }

    @Override
    public void clear() {
        init();
    }

    // 两个槽只在服务端用，客户端要的东西走 CarltonMarkPayload 推 UUID 名单，不需要同步。
    @Override
    public void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
    }

    @Override
    public void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registries) {
    }

    public Optional<UUID> getCarlton() {
        return Optional.ofNullable(carlton);
    }

    public Optional<UUID> getTarget() {
        return Optional.ofNullable(target);
    }

    public void setCarlton(UUID id) {
        carlton = id;
    }

    public void setTarget(UUID id) {
        target = id;
    }

    public void clearCarlton() {
        carlton = null;
    }

    public void clearTarget() {
        target = null;
    }
}
