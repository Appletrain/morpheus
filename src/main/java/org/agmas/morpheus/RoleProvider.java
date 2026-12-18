package org.agmas.morpheus;

import com.habitrain.core.api.role.v2.RoleExtensionEntrypoint;
import com.habitrain.core.api.role.v2.RoleExtensionRegistrar;
import com.habitrain.core.api.role.v2.definition.RoleDefinition;
import org.agmas.morpheus.game.roles.killer.MorpheusRole;

public final class RoleProvider implements RoleExtensionEntrypoint {
    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleExtensionRegistrar registrar) {
        registrar.add(RoleDefinition.fromRole(MorpheusRole.MORPHEUS));
    }
}
