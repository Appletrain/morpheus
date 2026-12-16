package org.agmas.morpheus.client;

import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import dev.doctor4t.ratatouille.client.util.ambience.BackgroundAmbience;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.agmas.morpheus.init.ModSounds;

/**
 * 圆舞曲音乐：整条播放链交给 ratatouille 的 BackgroundAmbience。
 * 它每 tick 用 predicate 判真假，真就淡入、假就淡出，条件一消失音乐自己停。
 * 本地不需要 stop 通道，也不需要自己管 SoundInstance 的生命周期。
 * 条件只吃服务端推下来的开关，不吃 HUD 的 dancing——HUD 那条对杀手阵营永远为假，
 * 而音乐是全场，包括杀手。开关只在状态变化那一 tick 推，不每 tick 刷。
 */
@Environment(EnvType.CLIENT)
public final class WaltzMusic {

    private static final int FADE_TICKS = 40;
    private static boolean registered = false;
    private static boolean enabled = false;

    private WaltzMusic() {
    }

    public static void init() {
        if (registered) {
            return;
        }
        registered = true;
        AmbienceUtil.registerBackgroundAmbience(
                new BackgroundAmbience(ModSounds.WALTZ_MUSIC, player -> enabled, FADE_TICKS));
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    /** 离开世界时请求断开，这条链是常驻的，条件必须复位，否则下次进服会直接响。 */
    public static void reset() {
        enabled = false;
    }
}
