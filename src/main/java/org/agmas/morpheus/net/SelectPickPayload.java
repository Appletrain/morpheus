package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

import java.util.UUID;

/**
 * 左键选中结果：客户端自己算完命中，把命中的那一只报给服务端落槽，服务端不再重算射线。
 * kind 1 = 卡尔顿、2 = 玩家；槽的开关（同则清、异则覆盖）由两端按同一规则各自执行。
 */
public record SelectPickPayload(int kind, UUID id) implements CustomPacketPayload {

    public static final int KIND_CARLTON = 1;
    public static final int KIND_TARGET = 2;

    public static final CustomPacketPayload.Type<SelectPickPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("select_pick"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SelectPickPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> {
                buf.writeVarInt(p.kind);
                buf.writeUUID(p.id);
            }, buf -> {
                int kind = buf.readVarInt();
                UUID id = buf.readUUID();
                return new SelectPickPayload(kind, id);
            });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
