package org.agmas.morpheus.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.agmas.morpheus.Morpheus;

/** 碰碰圆舞曲的特殊视角：锚点位置 + 开关。 */
public record WaltzCamPayload(Vec3 anchor, boolean enable) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WaltzCamPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Morpheus.MOD_ID, "waltz_cam"));

    public static final StreamCodec<FriendlyByteBuf, WaltzCamPayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.enable());
                buf.writeDouble(payload.anchor().x);
                buf.writeDouble(payload.anchor().y);
                buf.writeDouble(payload.anchor().z);
            },
            buf -> {
                boolean enable = buf.readBoolean();
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                return new WaltzCamPayload(new Vec3(x, y, z), enable);
            });

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
