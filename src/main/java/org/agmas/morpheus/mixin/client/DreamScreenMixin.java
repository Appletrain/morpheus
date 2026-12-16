package org.agmas.morpheus.mixin.client;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.GameType;
import org.agmas.morpheus.client.DreamPlayerWidget;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.noellesroles.client.PlayerPaginationHelper;
import org.agmas.noellesroles.client.RoleScreenHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** 借 SRE 的背包屏挂一份玩家列表：只有莫菲丝看得到，点人走技能入口。 */
@Mixin(LimitedInventoryScreen.class)
public abstract class DreamScreenMixin implements PlayerPaginationHelper.ScreenWithChildren {

    @Shadow
    @Final
    public LocalPlayer player;

    @Unique
    private static final PlayerPaginationHelper.PaginationTextProvider morpheus$TEXT_PROVIDER =
            new PlayerPaginationHelper.PaginationTextProvider() {
                @Override
                public String getPageTranslationKey() {
                    return "hud.pagination.page";
                }

                @Override
                public String getPrevTranslationKey() {
                    return "hud.pagination.prev";
                }

                @Override
                public String getNextTranslationKey() {
                    return "hud.pagination.next";
                }
            };

    @Unique
    private RoleScreenHelper<PlayerInfo> morpheus$helper;

    @Unique
    private RoleScreenHelper<PlayerInfo> morpheus$helper() {
        if (morpheus$helper == null) {
            morpheus$helper = new RoleScreenHelper<>(player, MorpheusRole.MORPHEUS,
                    this::morpheus$createWidget, morpheus$TEXT_PROVIDER, null, this::morpheus$eligible);
        }
        return morpheus$helper;
    }

    @Unique
    private List<PlayerInfo> morpheus$eligible() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) {
            return List.of();
        }
        return mc.getConnection().getOnlinePlayers().stream()
                .filter(info -> !info.getProfile().getId().equals(mc.player.getUUID()))
                .filter(info -> info.getGameMode() == GameType.ADVENTURE)
                .toList();
    }

    @Unique
    private Button morpheus$createWidget(int x, int y, PlayerInfo info, int extra) {
        DreamPlayerWidget widget = new DreamPlayerWidget(x, y, info);
        ((LimitedScreenInvoker) this).morpheus$addWidget(widget);
        return widget;
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void morpheus$onRender(GuiGraphics gfx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        morpheus$helper().onRender(gfx, this);
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void morpheus$onInit(CallbackInfo ci) {
        morpheus$helper().onInit(this);
    }

    @Override
    public void addDrawableChild(Button widget) {
        ((LimitedScreenInvoker) this).morpheus$addWidget(widget);
    }

    @Override
    public void removeDrawableChild(Button widget) {
        ((LimitedScreenInvoker) this).morpheus$removeWidget(widget);
    }

    @Override
    public void clearChildren() {
        ((LimitedScreenInvoker) this).morpheus$clearWidgets();
    }
}
