package org.agmas.morpheus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import org.agmas.morpheus.client.CarltonBracketRenderer;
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

        ClientPlayNetworking.registerGlobalReceiver(PossessPayload.TYPE, (payload, context) ->
                context.client().execute(() -> PossessState.set(payload.entityId())));

        ClientPlayNetworking.registerGlobalReceiver(WaltzCamPayload.TYPE, (payload, context) ->
                context.client().execute(() -> WaltzCameraState.set(payload.anchor(), payload.enable())));

        ClientPlayNetworking.registerGlobalReceiver(CarltonMarkPayload.TYPE, (payload, context) ->
                context.client().execute(() -> CarltonMarkHud.apply(payload.targets())));

        ClientTickEvents.END_CLIENT_TICK.register(CarltonPicker::tick);
        ClientTickEvents.END_CLIENT_TICK.register(PossessState::tick);
        ClientTickEvents.END_CLIENT_TICK.register(WaltzCameraState::tick);

        WorldRenderEvents.AFTER_ENTITIES.register(CarltonBracketRenderer::render);
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register(CarltonMarkHud::render);
    }
}
