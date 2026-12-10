package org.agmas.morpheus.client;

import net.exmo.sre.camera.client.AdvancedCameraDirector;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 附身状态：本体留在原地不动，相机挂在卡尔顿眼睛上。
 * 朝向读玩家自己的 yaw/pitch——鼠标转的是相机，卡尔顿跟着转在服务端做。
 */
@Environment(EnvType.CLIENT)
public final class PossessState {

    private static final float DEFAULT_FOV = 70.0F;

    private static int entityId = 0;
    /** 附身那一刻本体的位置，开着视角期间每帧拉回来。 */
    private static Vec3 anchor = null;

    private PossessState() {
    }

    public static boolean isActive() {
        return entityId != 0;
    }

    public static int entityId() {
        return entityId;
    }

    public static void set(int id) {
        if (id != 0) {
            Minecraft mc = Minecraft.getInstance();
            anchor = mc.player != null ? mc.player.position() : null;
        } else {
            anchor = null;
        }
        entityId = id;
        if (id == 0) {
            AdvancedCameraDirector.clearFixedOverride();
        }
    }

    public static void clear() {
        entityId = 0;
        anchor = null;
        AdvancedCameraDirector.clearFixedOverride();
    }

    public static void tick(Minecraft mc) {
        if (entityId == 0) {
            return;
        }
        if (mc.player == null || mc.level == null) {
            clear();
            return;
        }
        Entity target = mc.level.getEntity(entityId);
        if (target == null || !target.isAlive()) {
            clear();
            return;
        }
        if (mc.player.isShiftKeyDown()) {
            org.agmas.morpheus.net.PossessExitPayload exit = new org.agmas.morpheus.net.PossessExitPayload();
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(exit);
            clear();
            return;
        }
        holdBody(mc);
        Vec3 eye = target.getEyePosition();
        AdvancedCameraDirector.setFixedOverride(eye, mc.player.getYRot(), mc.player.getXRot(), DEFAULT_FOV);
    }

    /** 客户端本地把本体钉住：位置写回锚点、速度清零。只靠服务端补会先走一步再被拉回。 */
    private static void holdBody(Minecraft mc) {
        if (anchor == null) {
            return;
        }
        mc.player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        mc.player.absMoveTo(anchor.x, anchor.y, anchor.z, mc.player.getYRot(), mc.player.getXRot());
        // 插值基准也要一起拉回，只改 position 时渲染仍会从上一帧位置插到锚点。
        mc.player.setOldPosAndRot();
        mc.player.fallDistance = 0.0F;
        mc.player.setSprinting(false);
    }
}
