package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/**
 * 附身状态同步：entityId 为 0 表示退出。
 * 服务端只发本人，别人看不到相机在动。
 */
public record PossessPayload(int entityId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<PossessPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("possess"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PossessPayload> CODEC =
            StreamCodec.of(PossessPayload::write, PossessPayload::read);

    private static void write(RegistryFriendlyByteBuf buf, PossessPayload p) {
        buf.writeVarInt(p.entityId);
    }

    private static PossessPayload read(RegistryFriendlyByteBuf buf) {
        return new PossessPayload(buf.readVarInt());
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
