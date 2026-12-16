package org.agmas.morpheus.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.mixin.client.MorpheusFovInvoker;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 两件事：自己名下每只卡尔顿身上一个 K，卡尔顿 6 格内被标记的玩家画一对红色括号。
 * 被标记的名单由服务端推过来：阵营判定在服务端，客户端拿不到别人的角色。
 */
@Environment(EnvType.CLIENT)
public final class CarltonMarkHud {

    private static final int COLOR = 0xFFFF3030;
    /** 圆舞曲：被选卡尔顿淡灰、被选玩家橙黄。 */
    private static final int WALTZ_CARLTON_COLOR = 0xFFB9BCC4;
    private static final int WALTZ_TARGET_COLOR = 0xFFFFB03A;
    private static final int Y_COLOR = 0xFF66E0FF;
    private static final String Y_TEXT = "K";
    private static final double Y_HEIGHT = -0.15D;
    private static final double Y_RANGE = 64.0D;
    /** 括号半宽（屏幕像素）：满尺寸时的值。 */
    private static final int HALF_PX = 11;
    /** 括号高度（屏幕像素）：满尺寸时的值。 */
    private static final int BRACKET_H = 24;
    /** 距离缩放（自拟值）：SCALE_NEAR 内原尺寸，SCALE_FAR 起缩到 SCALE_MIN，中间线性。 */
    private static final double SCALE_NEAR = 10.0D;
    private static final double SCALE_FAR = 50.0D;
    private static final float SCALE_MIN = 0.45F;
    private static final List<UUID> TARGETS = new ArrayList<>();

    private CarltonMarkHud() {
    }

    public static void apply(List<UUID> next) {
        TARGETS.clear();
        TARGETS.addAll(next);
    }

    public static void render(GuiGraphics gfx, DeltaTracker tracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        float partialTick = tracker.getGameTimeDeltaPartialTick(false);

        drawOwnCarltons(gfx, mc, partialTick);
        drawBrackets(gfx, mc, partialTick);
    }

    /** 自己名下的卡尔顿各画一个 K，压在立绘上 */
    private static void drawOwnCarltons(GuiGraphics gfx, Minecraft mc, float partialTick) {
        UUID self = mc.player.getUUID();
        for (CarltonEntity c : mc.level.getEntitiesOfClass(CarltonEntity.class,
                mc.player.getBoundingBox().inflate(Y_RANGE))) {
            if (!self.equals(c.getOwner())) {
                continue;
            }
            Vec3 base = c.getPosition(partialTick);
            Vector3f p = worldToScreen(base.x, base.y + c.getBbHeight() + Y_HEIGHT, base.z, partialTick, mc);
            if (Float.isNaN(p.x)) {
                continue;
            }
            int w = mc.font.width(Y_TEXT);
            int x = Math.round(p.x) - w / 2;
            int y = Math.round(p.y) - mc.font.lineHeight;
            gfx.drawString(mc.font, Y_TEXT, x, y, Y_COLOR, false);
        }
    }

    private static void drawBrackets(GuiGraphics gfx, Minecraft mc, float partialTick) {
        // 圆舞曲期间：两槽各一种颜色，走的是服务端推下来的同一份镜像
        if (WaltzCameraState.isActive()) {
            UUID pickedCarlton = WaltzPickState.carlton();
            if (pickedCarlton != null) {
                for (CarltonEntity c : mc.level.getEntitiesOfClass(CarltonEntity.class,
                        mc.player.getBoundingBox().inflate(Y_RANGE))) {
                    if (c.getUUID().equals(pickedCarlton)) {
                        drawAt(gfx, mc, partialTick, c.getPosition(partialTick),
                                c.getBbWidth(), c.getBbHeight(), WALTZ_CARLTON_COLOR);
                        break;
                    }
                }
            }
            UUID pickedTarget = WaltzPickState.target();
            if (pickedTarget != null && mc.level.getPlayerByUUID(pickedTarget) instanceof AbstractClientPlayer pt
                    && pt.isAlive() && !pt.isSpectator()) {
                drawAt(gfx, mc, partialTick, pt.getPosition(partialTick),
                        pt.getBbWidth(), pt.getBbHeight(), WALTZ_TARGET_COLOR);
            }
            return;
        }
        if (TARGETS.isEmpty()) {
            return;
        }
        for (UUID id : TARGETS) {
            if (!(mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer target)) {
                continue;
            }
            if (!target.isAlive() || target.isSpectator()) {
                continue;
            }
            drawAt(gfx, mc, partialTick, target.getPosition(partialTick),
                    target.getBbWidth(), target.getBbHeight(), COLOR);
        }
    }

    /** 一对象的一对括号：中心对齐实体中部，大小按到镜头的距离缩放。 */
    private static void drawAt(GuiGraphics gfx, Minecraft mc, float partialTick, Vec3 base,
                               float bbWidth, float bbHeight, int color) {
        double cy = base.y + bbHeight * 0.5D;
        Vector3f mid = worldToScreen(base.x, cy, base.z, partialTick, mc);
        if (Float.isNaN(mid.x)) {
            return;
        }
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        double dist = eye.distanceTo(new Vec3(base.x, cy, base.z));
        float scale = scaleFor(dist);
        int half = Math.max(3, Math.round(HALF_PX * scale));
        int h = Math.max(6, Math.round(BRACKET_H * scale));
        int cx = Math.round(mid.x);
        int y0 = Math.round(mid.y) - h / 2;
        int y1 = y0 + h;
        drawBracket(gfx, cx - half, y0, y1, color);
        drawBracket(gfx, cx + half - 1, y0, y1, color);
    }

    private static float scaleFor(double dist) {
        if (dist <= SCALE_NEAR) {
            return 1.0F;
        }
        if (dist >= SCALE_FAR) {
            return SCALE_MIN;
        }
        double t = (dist - SCALE_NEAR) / (SCALE_FAR - SCALE_NEAR);
        return (float) (1.0D - t * (1.0D - SCALE_MIN));
    }

    /** 一条竖线加上下两短横，像括号 */
    private static void drawBracket(GuiGraphics gfx, int x, int y0, int y1, int color) {
        gfx.fill(x, y0, x + 1, y1, color);
        gfx.fill(x - 1, y0, x + 2, y0 + 1, color);
        gfx.fill(x - 1, y1 - 1, x + 2, y1, color);
    }

    private static Vector3f worldToScreen(double x, double y, double z, float partialTick, Minecraft mc) {
        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 eye = cam.getPosition();
        Vector3f v = new Vector3f((float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z));
        cam.rotation().conjugate(new Quaternionf()).transform(v);
        double fov = ((MorpheusFovInvoker) mc.gameRenderer).morpheus$fov(cam, partialTick, true);
        Matrix4f proj = mc.gameRenderer.getProjectionMatrix(fov);
        Vector4f clip = new Vector4f(v.x, v.y, v.z, 1.0F).mul(proj);
        if (clip.w <= 0.0F) {
            return new Vector3f(Float.NaN, Float.NaN, -1.0F);
        }
        clip.div(clip.w);
        int gw = mc.getWindow().getGuiScaledWidth();
        int gh = mc.getWindow().getGuiScaledHeight();
        return new Vector3f((clip.x * 0.5F + 0.5F) * gw, (clip.y * -0.5F + 0.5F) * gh, clip.z);
    }
}
