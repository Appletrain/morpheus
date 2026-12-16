package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

import java.util.UUID;

/** 美梦无尽时：背包屏里点中一个玩家，把 UUID 交给服务端（服务端自己判角色、存活与冷却）。 */
public record DreamSelectPayload(UUID target) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<DreamSelectPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("dream_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DreamSelectPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> buf.writeUUID(p.target()),
                    buf -> new DreamSelectPayload(buf.readUUID()));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
