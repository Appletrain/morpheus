package org.agmas.morpheus;

import com.habitrain.core.api.client.input.ClientInputLockApi;
import com.habitrain.core.api.role.v3.client.RoleInventoryPanelSpec;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.morpheus.client.DreamPlayerWidget;
import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import org.agmas.morpheus.client.CarltonMarkHud;
import org.agmas.morpheus.client.CarltonPicker;
import org.agmas.morpheus.client.CarltonRenderer;
import org.agmas.morpheus.client.PossessState;
import org.agmas.morpheus.client.WaltzCameraState;
import org.agmas.morpheus.init.ModEntities;
import org.agmas.morpheus.net.CarltonMarkPayload;
import org.agmas.morpheus.net.PossessPayload;
import org.agmas.morpheus.net.WaltzCamPayload;

@Environment(EnvType.CLIENT)
public class MorpheusClient implements RoleClientBootstrap.Initializer {

    @Override
    public void onInitializeClient() {
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide() && (player.getMainHandItem().is(org.agmas.morpheus.init.ModItems.STAFF)
                        || CarltonPicker.consumeSuppress()) ? net.minecraft.world.InteractionResult.FAIL
                        : net.minecraft.world.InteractionResult.PASS);
        RoleInventoryPanelSpec.Registry.register(new RoleInventoryPanelSpec.PlayerAvatarGridSpec(
                Morpheus.id("dream"), 100, Component.translatable("announcement.star.role.morpheus"),
                player -> SREGameWorldComponent.KEY.get(player.level()).isRole(player, MorpheusRole.MORPHEUS),
                (player, id, alive) -> {
                    var info = player.connection.getPlayerInfo(id);
                    return !player.getUUID().equals(id) && info != null && info.getGameMode() == GameType.ADVENTURE;
                }, RoleInventoryPanelSpec.AvatarBadgeRenderer.NONE, (player, id) -> {}),
                (screen, x, y, info) -> new DreamPlayerWidget(x, y, info));
        io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen.registerPanelAdapter(
                screen -> new org.agmas.morpheus.client.StoreCooldownOverlay());
        org.agmas.morpheus.client.MorpheusTooltip.init();
        EntityRendererRegistry.register(ModEntities.CARLTON, CarltonRenderer::new);
        ClientInputLockApi.registerInputLock(Morpheus.id("possession"), player ->
                PossessState.isActive() || WaltzCameraState.isActive()
                        ? ClientInputLockApi.LOCK_MOVEMENT | ClientInputLockApi.LOCK_JUMP : 0);
        ClientInputLockApi.SCROLL.register((player, x, y) -> {
            if (!WaltzCameraState.isActive()) return false;
            WaltzCameraState.onScroll(y);
            return true;
        });
        ClientInputLockApi.MOUSE_BUTTON.register((player, button, action, modifiers) -> {
            if (!WaltzCameraState.isActive()) return false;
            if (button == 0) {
                WaltzCameraState.setDragging(action == 1);
                if (action == 1) {
                    var mouse = net.minecraft.client.Minecraft.getInstance().mouseHandler;
                    org.agmas.morpheus.client.LocalPick.selectAt(mouse.xpos(), mouse.ypos());
                }
                return true;
            }
            if (button != 1) return false;
            if (action == 1) ClientPlayNetworking.send(new org.agmas.morpheus.net.WaltzDashKeyPayload(
                    WaltzCameraState.getYaw(), WaltzCameraState.getPitch()));
            return true;
        });
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.screen != null && WaltzCameraState.isActive()) WaltzCameraState.setDragging(false);
        });

        org.agmas.morpheus.client.WaltzMusic.init();

        ClientPlayNetworking.registerGlobalReceiver(PossessPayload.TYPE, (payload, context) ->
                context.client().execute(() -> PossessState.set(payload.entityId())));

        ClientPlayNetworking.registerGlobalReceiver(WaltzCamPayload.TYPE, (payload, context) ->
                context.client().execute(() -> WaltzCameraState.set(payload.anchor(), payload.enable())));

        ClientPlayNetworking.registerGlobalReceiver(CarltonMarkPayload.TYPE, (payload, context) ->
                context.client().execute(() -> CarltonMarkHud.apply(payload.targets())));

        ClientPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.WaltzPickPayload.TYPE, (payload, context) ->
                context.client().execute(() -> org.agmas.morpheus.client.WaltzPickState.apply(
                        payload.carlton(), payload.target())));

        ClientPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.WaltzHudPayload.TYPE, (payload, context) ->
                context.client().execute(() -> org.agmas.morpheus.client.WaltzHud.apply(
                        payload.dancing(), payload.endTimeMs(), payload.totalMs())));

        ClientPlayNetworking.registerGlobalReceiver(org.agmas.morpheus.net.WaltzMusicPayload.TYPE, (payload, context) ->
                context.client().execute(() -> org.agmas.morpheus.client.WaltzMusic.setEnabled(payload.on())));

        ClientTickEvents.END_CLIENT_TICK.register(CarltonPicker::tick);
        ClientTickEvents.END_CLIENT_TICK.register(org.agmas.morpheus.client.DashHitScanner::tick);
        ClientTickEvents.END_CLIENT_TICK.register(PossessState::tick);
        ClientTickEvents.END_CLIENT_TICK.register(WaltzCameraState::tick);

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(() -> {
                    if (client.getConnection() != null && client.getConnection() != handler) return;
                    WaltzCameraState.disconnect();
                    PossessState.clear();
                    CarltonPicker.reset();
                    CarltonMarkHud.apply(java.util.List.of());
                    org.agmas.morpheus.client.WaltzHud.apply(false, 0L, 1L);
                    org.agmas.morpheus.client.WaltzMusic.reset();
                }));

        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(CarltonMarkHud::render);
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(org.agmas.morpheus.client.WaltzHud::render);
        org.agmas.morpheus.client.MorpheusHud.register();
    }
}
