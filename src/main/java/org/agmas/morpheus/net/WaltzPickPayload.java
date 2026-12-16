package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

import java.util.UUID;

/** 圆舞曲期间两个选中槽：被选中的卡尔顿（淡灰括号）与点名的玩家（橙黄括号）。空槽用 0 表示。 */
public record WaltzPickPayload(UUID carlton, UUID target) implements CustomPacketPayload {

    private static final UUID NONE = new UUID(0L, 0L);

    public static final CustomPacketPayload.Type<WaltzPickPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("waltz_pick"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaltzPickPayload> CODEC = StreamCodec.ofMember(
            (p, buf) -> {
                buf.writeUUID(p.carlton() == null ? NONE : p.carlton());
                buf.writeUUID(p.target() == null ? NONE : p.target());
            },
            buf -> {
                UUID c = buf.readUUID();
                UUID t = buf.readUUID();
                return new WaltzPickPayload(NONE.equals(c) ? null : c, NONE.equals(t) ? null : t);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
