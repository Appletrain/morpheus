package org.agmas.morpheus;

import net.fabricmc.api.ClientModInitializer;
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
public class MorpheusClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.CARLTON, CarltonRenderer::new);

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
                (handler, client) -> org.agmas.morpheus.client.WaltzMusic.reset());

        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(CarltonMarkHud::render);
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(org.agmas.morpheus.client.WaltzHud::render);
        org.agmas.morpheus.client.MorpheusHud.register();
    }
}
