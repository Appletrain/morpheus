package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 卡尔顿 6 格内被标记的玩家，只发给主人自己。
 * 阵营判定只能在服务端做，客户端拿不到别人的角色，所以这份名单必须推过来。
 */
public record CarltonMarkPayload(List<UUID> targets) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<CarltonMarkPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("carlton_marks"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarltonMarkPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.targets().size());
                for (UUID u : p.targets()) {
                    buf.writeUUID(u);
                }
            },
            buf -> {
                int n = buf.readVarInt();
                List<UUID> ids = new ArrayList<>(n);
                for (int i = 0; i < n; i++) {
                    ids.add(buf.readUUID());
                }
                return new CarltonMarkPayload(ids);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
