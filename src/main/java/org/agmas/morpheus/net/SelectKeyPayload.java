package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/** 左键选中请求：只报「我要选」，选哪只由服务端按视线算，所以没有距离上限。 */
public record SelectKeyPayload() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SelectKeyPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("select_key"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SelectKeyPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> { }, buf -> new SelectKeyPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
