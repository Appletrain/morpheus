package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/** 客户端请求退出附身（蹲下、目标消失）。无载荷。 */
public record PossessExitPayload() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PossessExitPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("possess_exit"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PossessExitPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> { }, buf -> new PossessExitPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
