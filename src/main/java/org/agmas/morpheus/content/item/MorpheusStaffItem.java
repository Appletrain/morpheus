package org.agmas.morpheus.content.item;

import java.util.function.Consumer;

import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.client.MorpheusStaffRenderer;
import org.agmas.morpheus.logic.StaffHandler;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.instance.SingletonAnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;

/** 莫菲丝法杖：右键冲刺；未附身时右键选最近卡尔顿；蹲下退出。3D 模型走 GeckoLib。 */
public class MorpheusStaffItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = new SingletonAnimatableInstanceCache(this);
    private final ResourceLocation modelPath;
    /** 副手件：主手拿织梦机时自动塞进副手，只负责显示左手模型，不能右键冲刺。 */
    private final boolean companion;
    private GeoRenderProvider renderProvider;

    public MorpheusStaffItem(Properties properties) {
        this(properties, Morpheus.id("morpheus_staff"), false);
    }

    public MorpheusStaffItem(Properties properties, ResourceLocation modelPath, boolean companion) {
        super(properties);
        this.modelPath = modelPath;
        this.companion = companion;
    }

    public boolean isCompanion() {
        return companion;
    }

    /** geo 与贴图的资源名，GeckoLib 自己拼 geo/item/<path>.geo.json 与 textures/item/<path>.png */
    public ResourceLocation modelPath() {
        return modelPath;
    }

    /** 物品栏图标，与 3D 贴图分开用 _slot 那张。 */
    public ResourceLocation slotTexture() {
        return Morpheus.id("item/morpheus_staff_slot");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (companion) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        return StaffHandler.useStaff(serverPlayer) ? InteractionResultHolder.success(stack)
                : InteractionResultHolder.fail(stack);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(getRenderProvider());
    }

    @Override
    public GeoRenderProvider getRenderProvider() {
        if (renderProvider == null) {
            renderProvider = new GeoRenderProvider() {
                private MorpheusStaffRenderer renderer;

                @Override
                public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                    if (renderer == null) {
                        renderer = new MorpheusStaffRenderer(MorpheusStaffItem.this);
                    }
                    return renderer;
                }
            };
        }
        return renderProvider;
    }
}
