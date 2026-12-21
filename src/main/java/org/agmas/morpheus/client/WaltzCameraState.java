package org.agmas.morpheus.client;

import net.exmo.sre.camera.client.AdvancedCameraDirector;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import net.minecraft.world.phys.Vec3;

/**
 * 圆舞曲特殊视角：相机在锚点外侧固定距离，初始为垂直俯视，之后由鼠标改变朝向。
 * WASD 按屏幕平面移动锚点（上下随俯仰倾斜，左右恒水平），滚轮沿水平朝向前后推拉锚点，均不限范围。
 */
@Environment(EnvType.CLIENT)
public final class WaltzCameraState {

    private static final float FOV = 70.0F;
    private static final double MOVE_SPEED = 0.4D;
    private static final double SCROLL_SPEED = 1.2D;
    private static final double CAM_DISTANCE = 10.0D;
    /** 缓冲带：滚轮在这段距离内只改相机离锚点多远，到边后再滚才挪锚点。 */
    private static final double MIN_CAM_DISTANCE = 5.0D;
    private static final double MAX_CAM_DISTANCE = 10.0D;
    private static final float START_PITCH = 90.0F;
    private static final float SENSITIVITY = 0.18F;
    private static final double PAD = 12.0D;

    private static Vec3 anchor = null;
    private static double camDistance = CAM_DISTANCE;
    private static float camYaw = 0.0F;
    private static float camPitch = START_PITCH;
    private static double lastMouseX = 0.0D;
    private static double lastMouseY = 0.0D;
    private static boolean released = false;
    private static boolean dragging = false;

    private WaltzCameraState() {
    }

    public static boolean isActive() {
        return anchor != null;
    }

    /** 圆舞曲视角下的相机偏航：右键冲刺要用它当方向。 */
    public static float getYaw() {
        return camYaw;
    }

    /** 圆舞曲视角下的相机俯仰。 */
    public static float getPitch() {
        return camPitch;
    }

    public static void set(Vec3 pos, boolean enable) {
        if (!enable) {
            clear();
            return;
        }
        anchor = pos;
        camDistance = CAM_DISTANCE;
        Minecraft mc = Minecraft.getInstance();
        camYaw = wrapDegrees(mc.player != null ? mc.player.getYRot() : 0.0F);
        camPitch = START_PITCH;
        lastMouseX = mc.mouseHandler.xpos();
        lastMouseY = mc.mouseHandler.ypos();
        ensureUnlocked(mc);
    }

    public static void disconnect() {
        // The disconnect screen owns the cursor now.
        released = false;
        clear();
        WaltzPickState.clear();
    }

    public static void clear() {
        if (anchor != null) {
            AdvancedCameraDirector.clearFixedOverride();
            WaltzPickState.clear();
            if (released) {
                Minecraft.getInstance().mouseHandler.grabMouse();
                released = false;
            }
        }
        anchor = null;
        dragging = false;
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
        double pitchRad = Math.toRadians(camPitch);
        // 沿完整视线方向推拉：俯视时就是上下纵深，不是只走水平面
        Vec3 look = new Vec3(-Math.sin(yawRad) * Math.cos(pitchRad),
                -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad));
        // 滚轮正向往前：先在 5~10 格缓冲带里把相机推近锚点，到边后多出来的量才用来挪锚点
        double want = camDistance - delta * SCROLL_SPEED;
        if (want < MIN_CAM_DISTANCE) {
            camDistance = MIN_CAM_DISTANCE;
            anchor = anchor.add(look.scale(MIN_CAM_DISTANCE - want));
        } else if (want > MAX_CAM_DISTANCE) {
            camDistance = MAX_CAM_DISTANCE;
            anchor = anchor.subtract(look.scale(want - MAX_CAM_DISTANCE));
        } else {
            camDistance = want;
        }
    }

    /** 读裸键：绕开 KeyMapping.isDown，特殊视角下不吃自己注册的输入锁，同时保留改键设置。 */
    private static boolean rawDown(Minecraft mc, KeyMapping key) {
        InputConstants.Key bound = InputConstants.getKey(key.saveString());
        return InputConstants.isKeyDown(mc.getWindow().getWindow(), bound.getValue());
    }

    private static void moveAnchor(Minecraft mc) {
        if (anchor == null || mc.player == null || mc.screen != null) {
            return;
        }
        double yawRad = Math.toRadians(camYaw);
        double pitchRad = Math.toRadians(camPitch);
        double sinYaw = Math.sin(yawRad);
        double cosYaw = Math.cos(yawRad);
        double sinPitch = Math.sin(pitchRad);
        double cosPitch = Math.cos(pitchRad);
        // 屏幕右向量：只受偏航影响，抬头低头都水平
        Vec3 right = new Vec3(-cosYaw, 0.0D, -sinYaw);
        // 屏幕上向量：随俯仰倾斜，垂直俯视时退化成水平前方
        Vec3 up = new Vec3(-sinYaw * sinPitch, cosPitch, cosYaw * sinPitch);
        double x = 0.0D;
        double y = 0.0D;
        double z = 0.0D;
        if (rawDown(mc, mc.options.keyUp)) {
            x += up.x;
            y += up.y;
            z += up.z;
        }
        if (rawDown(mc, mc.options.keyDown)) {
            x -= up.x;
            y -= up.y;
            z -= up.z;
        }
        if (rawDown(mc, mc.options.keyRight)) {
            x += right.x;
            z += right.z;
        }
        if (rawDown(mc, mc.options.keyLeft)) {
            x -= right.x;
            z -= right.z;
        }
        double len = Math.sqrt(x * x + y * y + z * z);
        if (len < 1.0E-6D) {
            return;
        }
        anchor = anchor.add(x / len * MOVE_SPEED, y / len * MOVE_SPEED, z / len * MOVE_SPEED);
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

    /** 左键按住才算拖拽：松开时相机朝向不动。 */
    public static boolean isDragging(Minecraft mc) {
        return dragging;
    }

    /** glfwGetKey 查不了鼠标键，按下状态只能由 onPress 记。 */
    public static void setDragging(boolean value) {
        dragging = value;
    }

    /** 光标近边就拉回中心，这样一直拖也不会顶到屏幕边停住。 */
    private static void keepCursorInside(Minecraft mc) {
        double w = mc.getWindow().getScreenWidth();
        double h = mc.getWindow().getScreenHeight();
        if (lastMouseX < PAD || lastMouseY < PAD || lastMouseX > w - PAD || lastMouseY > h - PAD) {
            GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), w / 2.0D, h / 2.0D);
            lastMouseX = w / 2.0D;
            lastMouseY = h / 2.0D;
        }
    }

    /** 进视角就放开鼠标抓取，让光标能自由移动；被别处抢回去就再放一次。 */
    private static void ensureUnlocked(Minecraft mc) {
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
            released = true;
        }
    }

    /** 光标自由后玩家朝向不再被鼠标推动，相机朝向只能由拖动改，所以这里读光标增量。 */
    private static void followMouse(Minecraft mc) {
        double mx = mc.mouseHandler.xpos();
        double my = mc.mouseHandler.ypos();
        if (isDragging(mc)) {
            camYaw = wrapDegrees(camYaw + (float) ((mx - lastMouseX) * SENSITIVITY));
            camPitch = camPitch + (float) ((my - lastMouseY) * SENSITIVITY);
            if (camPitch > 90.0F) {
                camPitch = 90.0F;
            }
            if (camPitch < -90.0F) {
                camPitch = -90.0F;
            }
        }
        lastMouseX = mx;
        lastMouseY = my;
    }

    /** 相机眼睛位置：选人射线从这里出，不是从被钉住的本体。 */
    public static Vec3 cameraEye() {
        return anchor == null ? Vec3.ZERO : anchor.subtract(lookDir().scale(camDistance));
    }

    /** 相机视线方向。 */
    public static Vec3 look() {
        return lookDir();
    }

    /** 屏幕上任意一点转成世界方向：固定 FOV 加窗口尺寸，再按相机朝向旋转到世界。 */
    public static Vec3 pick(double screenX, double screenY) {
        Minecraft mc = Minecraft.getInstance();
        double w = mc.getWindow().getScreenWidth();
        double h = mc.getWindow().getScreenHeight();
        if (w <= 0.0D || h <= 0.0D) {
            return lookDir();
        }
        double tanHalf = Math.tan(Math.toRadians(FOV) * 0.5D);
        double nx = (2.0D * screenX / w - 1.0D) * tanHalf * (w / h);
        double ny = (1.0D - 2.0D * screenY / h) * tanHalf;
        double yawRad = Math.toRadians(camYaw);
        double pitchRad = Math.toRadians(camPitch);
        double sinYaw = Math.sin(yawRad);
        double cosYaw = Math.cos(yawRad);
        double sinPitch = Math.sin(pitchRad);
        double cosPitch = Math.cos(pitchRad);
        Vec3 right = new Vec3(-cosYaw, 0.0D, -sinYaw);
        Vec3 up = new Vec3(-sinYaw * sinPitch, cosPitch, cosYaw * sinPitch);
        Vec3 forward = new Vec3(-sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
        Vec3 dir = right.scale(nx).add(up.scale(ny)).add(forward);
        return dir.lengthSqr() < 1.0E-8D ? forward : dir.normalize();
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
            disconnect();
            return;
        }
        if (mc.screen == null) {
            ensureUnlocked(mc);
            followMouse(mc);
            keepCursorInside(mc);
        }
        moveAnchor(mc);
        Vec3 eye = anchor.subtract(lookDir().scale(camDistance));
        AdvancedCameraDirector.setFixedOverride(eye, camYaw, camPitch, FOV);
    }
}
