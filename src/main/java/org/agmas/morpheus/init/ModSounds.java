package org.agmas.morpheus.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * 圆舞曲全场音乐。走 ratatouille 的 BackgroundAmbience 播放，
 * 那条链自带条件驱动淡入淡出，条件消失即停，不需要自建停止通道。
 */
public class ModSounds {

    public static final SoundEvent WALTZ_MUSIC = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("morpheus", "waltz_music"));

    public static final SoundEvent CARLTON_DASH = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("morpheus", "carlton_dash"));

    public static final SoundEvent CARLTON_VANISH = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("morpheus", "carlton_vanish"));

    public static final SoundEvent SILENT_CLOCK = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath("morpheus", "silent_clock"));

    /** 锚点循环音：每 40 tick 由服务端重播一次，固定 6 格传播。 */
    public static final SoundEvent SILENT_CLOCK_LOOP = SoundEvent.createFixedRangeEvent(
            ResourceLocation.fromNamespaceAndPath("morpheus", "silent_clock_loop"), 6.0F);

    public static void init() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, WALTZ_MUSIC.getLocation(), WALTZ_MUSIC);
        Registry.register(BuiltInRegistries.SOUND_EVENT, CARLTON_DASH.getLocation(), CARLTON_DASH);
        Registry.register(BuiltInRegistries.SOUND_EVENT, CARLTON_VANISH.getLocation(), CARLTON_VANISH);
        Registry.register(BuiltInRegistries.SOUND_EVENT, SILENT_CLOCK.getLocation(), SILENT_CLOCK);
        Registry.register(BuiltInRegistries.SOUND_EVENT, SILENT_CLOCK_LOOP.getLocation(), SILENT_CLOCK_LOOP);
    }
}
