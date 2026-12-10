package org.agmas.morpheus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.joml.Matrix4f;

/**
 * 占位渲染：立绘平面正对相机。模型文件到位后换 GeckoLib。
 * 隐身的卡尔顿只有主人看得见，别人客户端直接不画。
 */
@Environment(EnvType.CLIENT)
public class CarltonRenderer extends EntityRenderer<CarltonEntity> {

    private static final ResourceLocation TEXTURE = Morpheus.id("textures/entity/carlton.png");
    private static final float WIDTH = 1.0F;
    private static final float HEIGHT = 1.2F;
    private static boolean LOGGED = false;

    public CarltonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(CarltonEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (entity.isHidden()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !mc.player.getUUID().equals(entity.getOwner())) {
                return false;
            }
        }
        return super.shouldRender(entity, frustum, camX, camY, camZ);
    }

    @Override
    public ResourceLocation getTextureLocation(CarltonEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(CarltonEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        if (!LOGGED) {
            LOGGED = true;
            Morpheus.LOGGER.info("[Carlton] render first call hidden={}", entity.isHidden());
        }
        poseStack.pushPose();
        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        Matrix4f mat = poseStack.last().pose();
        boolean hidden = entity.isHidden();
        VertexConsumer vc = hidden
                ? bufferSource.getBuffer(RenderType.entityTranslucent(TEXTURE))
                : bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        int alpha = hidden ? 110 : 255;
        float hw = WIDTH * 0.5F;
        float y1 = 0.0F;
        float y2 = HEIGHT;
        int ol = OverlayTexture.NO_OVERLAY;
        vc.addVertex(mat, -hw, y1, 0.0F).setColor(255, 255, 255, alpha)
                .setUv(0.0F, 1.0F).setOverlay(ol).setLight(packedLight).setNormal(0.0F, 0.0F, 1.0F);
        vc.addVertex(mat, hw, y1, 0.0F).setColor(255, 255, 255, alpha)
                .setUv(1.0F, 1.0F).setOverlay(ol).setLight(packedLight).setNormal(0.0F, 0.0F, 1.0F);
        vc.addVertex(mat, hw, y2, 0.0F).setColor(255, 255, 255, alpha)
                .setUv(1.0F, 0.0F).setOverlay(ol).setLight(packedLight).setNormal(0.0F, 0.0F, 1.0F);
        vc.addVertex(mat, -hw, y2, 0.0F).setColor(255, 255, 255, alpha)
                .setUv(0.0F, 0.0F).setOverlay(ol).setLight(packedLight).setNormal(0.0F, 0.0F, 1.0F);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}
