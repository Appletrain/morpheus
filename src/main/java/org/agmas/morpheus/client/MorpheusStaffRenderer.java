package org.agmas.morpheus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.item.MorpheusStaffItem;
import org.joml.Matrix4f;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/** 法杖渲染器：物品栏画 slot 平面图；模型由物品自己的 modelPath 决定（主手件 right，副手件 left）。 */
public class MorpheusStaffRenderer extends GeoItemRenderer<MorpheusStaffItem> {

    public MorpheusStaffRenderer(MorpheusStaffItem item) {
        super(new DefaultedItemGeoModel<MorpheusStaffItem>(item.modelPath()));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack poseStack,
                             MultiBufferSource bufferSource, int light, int overlay) {
        if (ctx == ItemDisplayContext.GUI && stack.getItem() instanceof MorpheusStaffItem item) {
            drawSlot(poseStack, bufferSource, item.slotTexture(), light, overlay);
            return;
        }
        super.renderByItem(stack, ctx, poseStack, bufferSource, light, overlay);
    }

    /** 进到这里时原版已经 translate(-0.5,-0.5,-0.5)，画 0..1 才落进格子里。 */
    static void drawSlot(PoseStack poseStack, MultiBufferSource buffer, ResourceLocation tex,
                         int light, int overlay) {
        ResourceLocation full = ResourceLocation.fromNamespaceAndPath(
                tex.getNamespace(), "textures/" + tex.getPath() + ".png");
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(full));
        Matrix4f m = poseStack.last().pose();
        vc.addVertex(m, 0.0f, 1.0f, 0.0f).setColor(255, 255, 255, 255).setUv(0.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(m, 1.0f, 1.0f, 0.0f).setColor(255, 255, 255, 255).setUv(1.0f, 0.0f).setOverlay(overlay).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(m, 1.0f, 0.0f, 0.0f).setColor(255, 255, 255, 255).setUv(1.0f, 1.0f).setOverlay(overlay).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
        vc.addVertex(m, 0.0f, 0.0f, 0.0f).setColor(255, 255, 255, 255).setUv(0.0f, 1.0f).setOverlay(overlay).setLight(light).setNormal(0.0f, 0.0f, 1.0f);
    }
}
