package org.agmas.morpheus.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.SelectPickPayload;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 客户端本地拾取：点下去当帧就在本地算出命中的是哪一只，同步写镜像并报给服务端。
 * 服务端收到后按同一规则落槽，不再重算射线——省掉一个 HUD 推送周期（5 tick）。
 */
@Environment(EnvType.CLIENT)
public final class LocalPick {

    public static final double RANGE = 128.0D;
    private static final double CARLTON_INFLATE = 0.3D;
    private static final double PLAYER_INFLATE = 0.4D;

    private LocalPick() {
    }

    /** 圆舞曲视角下用相机眼与屏幕点方向，其余情况用玩家自己。 */
    public static void selectAt(double screenX, double screenY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Vec3 eye;
        Vec3 dir;
        if (WaltzCameraState.isActive()) {
            eye = WaltzCameraState.cameraEye();
            dir = WaltzCameraState.pick(screenX, screenY);
        } else if (PossessState.isActive()) {
            // 附身时相机挂在那只卡尔顿眼睛上、本体钉在原地：射线得从卡尔顿眼睛发，
            // 从本体发的话准星指着另一只也点不到。
            net.minecraft.world.entity.Entity t = mc.level.getEntity(PossessState.entityId());
            if (t == null) {
                return;
            }
            eye = t.getEyePosition(1.0F);
            dir = mc.player.getViewVector(1.0F);
        } else {
            eye = mc.player.getEyePosition(1.0F);
            dir = mc.player.getViewVector(1.0F);
        }
        select(eye, dir);
    }

    public static void select(Vec3 eye, Vec3 dir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || dir.lengthSqr() < 1.0E-6D) {
            return;
        }
        Vec3 end = eye.add(dir.normalize().scale(RANGE));
        UUID owner = mc.player.getUUID();

        CarltonEntity bestCarlton = null;
        double bestDist = RANGE * RANGE;
        // 附身时射线从被附身那只的眼睛发出，它的碰撞盒含着起点，
        // 不排掉就会每次先点到自己、一下把附身关掉。
        int possessedId = PossessState.isActive() ? PossessState.entityId() : 0;
        List<CarltonEntity> carltons = mc.level.getEntitiesOfClass(CarltonEntity.class, box(eye, end),
                e -> owner.equals(e.getOwner()) && e.getId() != possessedId);
        for (CarltonEntity e : carltons) {
            Optional<Vec3> hit = e.getBoundingBox().inflate(CARLTON_INFLATE).clip(eye, end);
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
            UUID now = WaltzPickState.carlton();
            UUID want = bestCarlton.getUUID();
            UUID next = want.equals(now) ? null : want;
            WaltzPickState.apply(next, WaltzPickState.target());
            ClientPlayNetworking.send(new SelectPickPayload(SelectPickPayload.KIND_CARLTON, want));
            return;
        }

        if (!WaltzCameraState.isActive()) {
            return;
        }
        Player bestPlayer = null;
        double bestPDist = RANGE * RANGE;
        List<Player> players = mc.level.getEntitiesOfClass(Player.class, box(eye, end),
                p -> p != mc.player && p.isAlive() && !p.isSpectator());
        for (Player p : players) {
            Optional<Vec3> hit = p.getBoundingBox().inflate(PLAYER_INFLATE).clip(eye, end);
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
            UUID now = WaltzPickState.target();
            UUID want = bestPlayer.getUUID();
            UUID next = want.equals(now) ? null : want;
            WaltzPickState.apply(WaltzPickState.carlton(), next);
            ClientPlayNetworking.send(new SelectPickPayload(SelectPickPayload.KIND_TARGET, want));
        }
    }

    private static AABB box(Vec3 a, Vec3 b) {
        return new AABB(a, b).inflate(1.0D);
    }
}
