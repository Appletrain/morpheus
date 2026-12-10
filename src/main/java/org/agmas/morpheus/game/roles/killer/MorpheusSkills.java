package org.agmas.morpheus.game.roles.killer;

import io.wifi.starrailexpress.api.RoleSkill;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.logic.MorpheusClockHandler;

/** 莫菲丝的按键技能。冷却由框架管，handler 返回 false 不扣冷却。 */
public final class MorpheusSkills {

    public static final int SILENT_CLOCK_COOLDOWN_SECONDS = 60;

    private MorpheusSkills() {
    }

    public static void init() {
        RoleSkill.register(MorpheusRole.MORPHEUS,
                RoleSkill.skill(Morpheus.id("silent_clock"), "skill.morpheus.silent_clock",
                                ctx -> MorpheusClockHandler.activate(ctx.player()))
                        .cooldownSeconds(SILENT_CLOCK_COOLDOWN_SECONDS)
                        .noAnnouncement()
                        .showOnHud(true)
                        .build());
        Morpheus.LOGGER.info("Morpheus skills registered");
    }
}
