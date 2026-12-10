package org.agmas.morpheus.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import org.agmas.morpheus.init.ModItems;
import org.agmas.morpheus.net.SelectKeyPayload;

/**
 * 手持法杖左键：只向服务端报一次「我要选」。
 * 选哪只由服务端按视线算，客户端不参与拾取，所以没有距离上限。
 */
public final class CarltonPicker {

    private static boolean wasDown = false;
    private static boolean suppress = false;

    private CarltonPicker() {
    }

    public static void tick(Minecraft mc) {
        boolean down = mc.options.keyAttack.isDown();
        boolean rising = down && !wasDown;
        wasDown = down;

        if (!rising) {
            return;
        }
        suppress = false;
        if (mc.player == null || mc.screen != null) {
            return;
        }
        if (!mc.player.getMainHandItem().is(ModItems.STAFF)) {
            return;
        }
        ClientPlayNetworking.send(new SelectKeyPayload());
        suppress = true;
    }

    /** 取一次标记，取完即清。 */
    public static boolean consumeSuppress() {
        boolean b = suppress;
        suppress = false;
        return b;
    }
}
