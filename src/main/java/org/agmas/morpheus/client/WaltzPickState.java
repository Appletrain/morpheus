package org.agmas.morpheus.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

import java.util.UUID;

/** 圆舞曲期间两个槽在客户端的一份镜像，只用来决定括号颜色。 */
@Environment(EnvType.CLIENT)
public final class WaltzPickState {

    private static UUID carlton = null;
    private static UUID target = null;

    private WaltzPickState() {
    }

    public static void apply(UUID c, UUID t) {
        carlton = c;
        target = t;
    }

    public static void clear() {
        carlton = null;
        target = null;
    }

    public static UUID carlton() {
        return carlton;
    }

    public static UUID target() {
        return target;
    }
}
