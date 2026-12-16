package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/** 冲刺命中由客户端判：报冲刺的那只与撞到的玩家，服务端只校验后结算。 */
public record CarltonHitPayload(int carltonId, int victimId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CarltonHitPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("carlton_hit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarltonHitPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> {
                buf.writeVarInt(p.carltonId);
                buf.writeVarInt(p.victimId);
            }, buf -> {
                int carltonId = buf.readVarInt();
                int victimId = buf.readVarInt();
                return new CarltonHitPayload(carltonId, victimId);
            });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
