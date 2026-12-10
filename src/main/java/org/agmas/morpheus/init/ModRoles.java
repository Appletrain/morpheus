package org.agmas.morpheus.init;

import org.agmas.morpheus.game.roles.killer.MorpheusRole;
import org.agmas.morpheus.Morpheus;

public class ModRoles {

    public static void init() {
        MorpheusRole.init();
        Morpheus.LOGGER.info("Registered role: MORPHEUS={}", MorpheusRole.MORPHEUS_ID);
    }
}
