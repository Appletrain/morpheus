package org.agmas.morpheus.init;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import org.agmas.morpheus.Morpheus;
import org.agmas.morpheus.content.entity.CarltonEntity;

public class ModEntities {

    public static final EntityType<CarltonEntity> CARLTON = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Morpheus.id("carlton"),
            FabricEntityTypeBuilder.<CarltonEntity>create(MobCategory.MISC, CarltonEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.2F))
                    .trackRangeBlocks(64)
                    .trackedUpdateRate(1)
                    .build());

    public static void init() {
        FabricDefaultAttributeRegistry.register(CARLTON, CarltonEntity.createAttributes());
    }
}
