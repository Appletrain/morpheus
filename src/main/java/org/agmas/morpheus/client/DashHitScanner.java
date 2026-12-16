package org.agmas.morpheus.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.agmas.morpheus.content.entity.CarltonEntity;
import org.agmas.morpheus.net.CarltonHitPayload;

import java.util.List;

/**
 * 冲刺命中由客户端判：扫描正在冲的那些卡尔顿，判定盒里撞到活人就报给服务端结算。
 * 服务端收到后校验并走 onHitPlayer（扣时间、接替、冷却）。客户端本地不结算任何东西。
 */
@Environment(EnvType.CLIENT)
public final class DashHitScanner {

    private static final double RANGE = 128.0D;

    private DashHitScanner() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        for (CarltonEntity c : mc.level.getEntitiesOfClass(CarltonEntity.class,
                mc.player.getBoundingBox().inflate(RANGE))) {
            if (!c.isDashingNow() || c.isHitReported()) {
                continue;
            }
            if (!mc.player.getUUID().equals(c.getOwner())) {
                continue;
            }
            List<Player> hit = c.level().getEntitiesOfClass(Player.class,
                    c.getBoundingBox().inflate(CarltonEntity.HIT_INFLATE),
                    p -> p.isAlive() && !p.isSpectator() && !p.getUUID().equals(c.getOwner()));
            if (hit.isEmpty()) {
                continue;
            }
            c.markHitReported();
            ClientPlayNetworking.send(new CarltonHitPayload(c.getId(), hit.get(0).getId()));
        }
    }
}
