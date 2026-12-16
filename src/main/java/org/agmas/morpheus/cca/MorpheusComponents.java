package org.agmas.morpheus.cca;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.Morpheus;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentFactoryRegistry;
import org.ladysnake.cca.api.v3.entity.EntityComponentInitializer;
import org.ladysnake.cca.api.v3.entity.RespawnCopyStrategy;

/**
 * CCA 注册。三件缺一静默失效：组件类、注册类、fabric.mod.json 的
 * "cardinal-components" entrypoint。
 */
public class MorpheusComponents implements EntityComponentInitializer {

    public static final ComponentKey<MorpheusSelectComponent> SELECT_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(Morpheus.MOD_ID, "select"), MorpheusSelectComponent.class);

    public static final ComponentKey<MorpheusWaltzComponent> WALTZ_KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(Morpheus.MOD_ID, "waltz"), MorpheusWaltzComponent.class);

    /** 拿不到（未注册或实体类型不匹配）时返 null，调用方自行判空。 */
    public static MorpheusSelectComponent getSelect(Player player) {
        if (player == null) {
            return null;
        }
        return SELECT_KEY.maybeGet(player).orElse(null);
    }

    public static MorpheusWaltzComponent getWaltz(Player player) {
        if (player == null) {
            return null;
        }
        return WALTZ_KEY.maybeGet(player).orElse(null);
    }

    @Override
    public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
        registry.beginRegistration(Player.class, SELECT_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(MorpheusSelectComponent::new);
        registry.beginRegistration(Player.class, WALTZ_KEY)
                .respawnStrategy(RespawnCopyStrategy.NEVER_COPY)
                .end(MorpheusWaltzComponent::new);
    }
}
