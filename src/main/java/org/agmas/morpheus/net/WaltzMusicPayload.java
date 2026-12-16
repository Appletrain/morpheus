package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/**
 * 圆舞曲音乐开关，纯客户端行为：收到 on=true 就登记一条由条件驱动的循环音，
 * on=false 就把条件关掉，让淡出自己走完。
 * 服务端只在状态变化那一 tick 推一次，不每 tick 刷。
 */
public record WaltzMusicPayload(boolean on) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WaltzMusicPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("waltz_music"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaltzMusicPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.on());
                    },
                    buf -> {
                        boolean on = buf.readBoolean();
                        return new WaltzMusicPayload(on);
                    });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
