package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/**
 * 圆舞曲 HUD 状态。推的是「结束时刻」不是「剩余多少」：
 * 客户端每帧拿它跟自己墙钟对表算比例，所以服务端掉 tick 不会让数字变慢。
 * endTimeMs 为负表示收件人看的是满条加 ∞（非杀手阵营）。dancing=false 表示清掉不画。
 * 注意：read 必须与 write 逐字段同序，禁一行嵌套构造。
 */
public record WaltzHudPayload(boolean dancing, long endTimeMs, long totalMs) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WaltzHudPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("waltz_hud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaltzHudPayload> CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.dancing());
                        buf.writeLong(p.endTimeMs());
                        buf.writeLong(p.totalMs());
                    },
                    buf -> {
                        boolean dancing = buf.readBoolean();
                        long endTimeMs = buf.readLong();
                        long totalMs = buf.readLong();
                        return new WaltzHudPayload(dancing, endTimeMs, totalMs);
                    });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
