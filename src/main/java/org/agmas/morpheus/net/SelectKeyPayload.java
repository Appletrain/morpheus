package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.agmas.morpheus.Morpheus;

/** 左键选中请求：带上射线起点与方向，服务端照这条线算命中。 */
public record SelectKeyPayload(double ex, double ey, double ez, double dx, double dy, double dz)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SelectKeyPayload> TYPE =
            new CustomPacketPayload.Type<>(Morpheus.id("select_key"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SelectKeyPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> {
                buf.writeDouble(p.ex);
                buf.writeDouble(p.ey);
                buf.writeDouble(p.ez);
                buf.writeDouble(p.dx);
                buf.writeDouble(p.dy);
                buf.writeDouble(p.dz);
            }, buf -> {
                double ex = buf.readDouble();
                double ey = buf.readDouble();
                double ez = buf.readDouble();
                double dx = buf.readDouble();
                double dy = buf.readDouble();
                double dz = buf.readDouble();
                return new SelectKeyPayload(ex, ey, ez, dx, dy, dz);
            });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
