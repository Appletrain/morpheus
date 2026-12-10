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
 * 两件事：自己名下每只卡尔顿上方一个 Y，卡尔顿 6 格内被标记的玩家画一对红色括号。
 * 被标记的名单由服务端推过来：阵营判定在服务端，客户端拿不到别人的角色。
 */
@Environment(EnvType.CLIENT)
public final class CarltonMarkHud {

    private static final int COLOR = 0xFFFF3030;
    private static final int Y_COLOR = 0xFF66E0FF;
    private static final String Y_TEXT = "Y";
    private static final double Y_HEIGHT = 0.35D;
    private static final double Y_RANGE = 64.0D;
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
        Quaternionf inv = mc.gameRenderer.getMainCamera().rotation().conjugate(new Quaternionf());
        Vector3f right = inv.transform(new Vector3f(1.0F, 0.0F, 0.0F));

        drawOwnCarltons(gfx, mc, partialTick);
        drawBrackets(gfx, mc, partialTick, right);
    }

    /** 自己名下的卡尔顿各画一个 Y，压在立绘上方一点 */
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

    private static void drawBrackets(GuiGraphics gfx, Minecraft mc, float partialTick, Vector3f right) {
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
            Vec3 base = target.getPosition(partialTick);
            double halfW = target.getBbWidth() * 0.5D + 0.06D;
            Vector3f mid = worldToScreen(base.x, base.y + target.getBbHeight() * 0.5D, base.z, partialTick, mc);
            Vector3f top = worldToScreen(base.x, base.y + target.getBbHeight() + 0.12D, base.z, partialTick, mc);
            Vector3f bottom = worldToScreen(base.x, base.y - 0.06D, base.z, partialTick, mc);
            Vector3f edge = worldToScreen(base.x + right.x * halfW, base.y + target.getBbHeight() * 0.5D,
                    base.z + right.z * halfW, partialTick, mc);
            if (Float.isNaN(mid.x) || Float.isNaN(top.x) || Float.isNaN(bottom.x) || Float.isNaN(edge.x)) {
                continue;
            }
            int halfPx = Math.max(3, Math.round(Math.abs(edge.x - mid.x)));
            int cx = Math.round(mid.x);
            int y0 = Math.min(Math.round(top.y), Math.round(bottom.y));
            int y1 = Math.max(Math.round(top.y), Math.round(bottom.y));
            if (y1 - y0 < 12) {
                y1 = y0 + 12;
            }
            drawBracket(gfx, cx - halfPx, y0, y1);
            drawBracket(gfx, cx + halfPx - 1, y0, y1);
        }
    }

    /** 一条竖线加上下两短横，像括号 */
    private static void drawBracket(GuiGraphics gfx, int x, int y0, int y1) {
        gfx.fill(x, y0, x + 1, y1, COLOR);
        gfx.fill(x - 1, y0, x + 2, y0 + 1, COLOR);
        gfx.fill(x - 1, y1 - 1, x + 2, y1, COLOR);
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
