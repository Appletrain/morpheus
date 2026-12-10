package org.agmas.morpheus.client;

import net.exmo.sre.camera.client.AdvancedCameraDirector;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * 圆舞曲特殊视角：相机在锚点外侧固定距离，初始为垂直俯视，之后由鼠标改变朝向。
 * WASD 按屏幕平面移动锚点，滚轮沿水平朝向前后推拉锚点，均不限范围。
 */
@Environment(EnvType.CLIENT)
public final class WaltzCameraState {

    private static final float FOV = 70.0F;
    private static final double MOVE_SPEED = 0.4D;
    private static final double SCROLL_SPEED = 1.2D;
    private static final double CAM_DISTANCE = 10.0D;
    private static final float START_PITCH = 90.0F;

    private static Vec3 anchor = null;
    private static float camYaw = 0.0F;
    private static float camPitch = START_PITCH;
    private static float lastPlayerYaw = 0.0F;
    private static float lastPlayerPitch = 0.0F;

    private WaltzCameraState() {
    }

    public static boolean isActive() {
        return anchor != null;
    }

    public static void set(Vec3 pos, boolean enable) {
        if (!enable) {
            clear();
            return;
        }
        anchor = pos;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            camYaw = mc.player.getYRot();
            camPitch = START_PITCH;
            lastPlayerYaw = mc.player.getYRot();
            lastPlayerPitch = mc.player.getXRot();
        } else {
            camYaw = 0.0F;
            camPitch = START_PITCH;
        }
    }

    public static void clear() {
        if (anchor != null) {
            AdvancedCameraDirector.clearFixedOverride();
        }
        anchor = null;
    }

    public static void onScroll(double delta) {
        if (anchor == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        double yawRad = Math.toRadians(camYaw);
        Vec3 flat = new Vec3(Math.sin(yawRad), 0.0D, -Math.cos(yawRad));
        anchor = anchor.add(flat.scale(-delta * SCROLL_SPEED));
    }

    private static void moveAnchor(Minecraft mc) {
        if (anchor == null || mc.player == null || mc.screen != null) {
            return;
        }
        double yawRad = Math.toRadians(camYaw);
        Vec3 flat = new Vec3(Math.sin(yawRad), 0.0D, -Math.cos(yawRad));
        Vec3 right = new Vec3(-Math.cos(yawRad), 0.0D, -Math.sin(yawRad));
        double x = 0.0D;
        double z = 0.0D;
        if (mc.options.keyUp.isDown()) {
            x += flat.x;
            z += flat.z;
        }
        if (mc.options.keyDown.isDown()) {
            x -= flat.x;
            z -= flat.z;
        }
        if (mc.options.keyRight.isDown()) {
            x += right.x;
            z += right.z;
        }
        if (mc.options.keyLeft.isDown()) {
            x -= right.x;
            z -= right.z;
        }
        double len = Math.sqrt(x * x + z * z);
        if (len < 1.0E-6D) {
            return;
        }
        anchor = anchor.add(x / len * MOVE_SPEED, 0.0D, z / len * MOVE_SPEED);
    }

    private static float wrapDegrees(float v) {
        v = v % 360.0F;
        if (v >= 180.0F) {
            v -= 360.0F;
        }
        if (v < -180.0F) {
            v += 360.0F;
        }
        return v;
    }

    private static void followMouse(Minecraft mc) {
        float py = mc.player.getYRot();
        float pp = mc.player.getXRot();
        camYaw = wrapDegrees(camYaw + wrapDegrees(py - lastPlayerYaw));
        camPitch = camPitch + (pp - lastPlayerPitch);
        if (camPitch > 90.0F) {
            camPitch = 90.0F;
        }
        if (camPitch < -90.0F) {
            camPitch = -90.0F;
        }
        lastPlayerYaw = py;
        lastPlayerPitch = pp;
    }

    private static Vec3 lookDir() {
        double yawRad = Math.toRadians(camYaw);
        double pitchRad = Math.toRadians(camPitch);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3(-Math.sin(yawRad) * cosPitch, -Math.sin(pitchRad), Math.cos(yawRad) * cosPitch);
    }

    public static void tick(Minecraft mc) {
        if (anchor == null) {
            return;
        }
        if (mc.player == null) {
            clear();
            return;
        }
        followMouse(mc);
        moveAnchor(mc);
        Vec3 eye = anchor.subtract(lookDir().scale(CAM_DISTANCE));
        AdvancedCameraDirector.setFixedOverride(eye, camYaw, camPitch, FOV);
    }
}
