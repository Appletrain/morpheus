package org.agmas.morpheus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.content.entity.CarltonEntity;

/**
 * 卡尔顿半径 6 内最近的一名非主人玩家，画一对竖直括号。
 * 每只卡尔顿各标一名，同一玩家被多只标到时只画一次。
 */
@Environment(EnvType.CLIENT)
public class CarltonBracketRenderer {

    private static final double RANGE = 6.0D;

    public static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Vec3 cam = context.camera().getPosition();
        PoseStack pose = context.matrixStack();
        VertexConsumer vc = context.consumers().getBuffer(RenderType.lines());

        for (CarltonEntity c : mc.level.getEntitiesOfClass(CarltonEntity.class,
                mc.player.getBoundingBox().inflate(64.0D))) {
            if (!mc.player.getUUID().equals(c.getOwner())) {
                continue;
            }
            Player best = null;
            double bestDist = RANGE * RANGE;
            for (Player p : mc.level.players()) {
                if (p == mc.player || !p.isAlive() || p.isSpectator()) {
                    continue;
                }
                double d = c.distanceToSqr(p);
                if (d <= bestDist) {
                    bestDist = d;
                    best = p;
                }
            }
            if (best == null) {
                continue;
            }
            drawBrackets(pose, vc, best, cam);
        }
    }

    private static void drawBrackets(PoseStack pose, VertexConsumer vc, Player target, Vec3 cam) {
        double halfW = target.getBbWidth() * 0.5D + 0.12D;
        double x = target.getX() - cam.x;
        double z = target.getZ() - cam.z;
        double y0 = target.getY() - cam.y;
        double y1 = y0 + target.getBbHeight();
        double yMid = (y0 + y1) * 0.5D;
        for (int side = -1; side <= 1; side += 2) {
            double bx = x + halfW * side;
            AABB upper = new AABB(bx, yMid, z, bx, y1, z);
            AABB lower = new AABB(bx, y0, z, bx, yMid, z);
            LevelRenderer.renderLineBox(pose, vc, upper.inflate(0.001D), 1.0F, 1.0F, 1.0F, 1.0F);
            LevelRenderer.renderLineBox(pose, vc, lower.inflate(0.001D), 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
