package org.agmas.morpheus.mixin.client;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.client.CarltonPicker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 手持法杖那一左键已经被选择器接管，原版攻击这一下取消。空手照常。 */
@Mixin(MultiPlayerGameMode.class)
public class AttackSelectMixin {

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void morpheus$selectCarlton(Player player, Entity target, CallbackInfo ci) {
        if (CarltonPicker.consumeSuppress()) {
            ci.cancel();
        }
    }
}
