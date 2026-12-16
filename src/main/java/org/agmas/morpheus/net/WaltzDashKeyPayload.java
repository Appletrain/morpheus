package org.agmas.morpheus.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.morpheus.Morpheus;

/** 圆舞曲视角下按右键：带上相机朝向，服务端按这个方向放绑定的那只卡尔顿冲刺。 */
public record WaltzDashKeyPayload(float yaw, float pitch) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WaltzDashKeyPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Morpheus.MOD_ID, "waltz_dash_key"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaltzDashKeyPayload> CODEC =
            StreamCodec.ofMember((p, buf) -> {
                buf.writeFloat(p.yaw());
                buf.writeFloat(p.pitch());
            }, buf -> new WaltzDashKeyPayload(buf.readFloat(), buf.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
