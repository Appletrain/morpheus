package org.agmas.morpheus.mixin.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MouseHandler;
import org.agmas.morpheus.client.WaltzCameraState;
import org.agmas.morpheus.net.WaltzDashKeyPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 圆舞曲视角下左键只当拖拽用：既不攻击，也不把鼠标抓回窗口。按住状态由 GLFW 直接读。 */
@Mixin(MouseHandler.class)
public class MousePressMixin {

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void morpheus$waltzPress(long window, int button, int action, int modifiers, CallbackInfo ci) {
        if (!WaltzCameraState.isActive()) {
            return;
        }
        // 任何界面打开时都不掺和鼠标：这里 cancel 掉，GUI 就收不到点击，商店点不动。
        net.minecraft.client.Minecraft ins = net.minecraft.client.Minecraft.getInstance();
        if (ins.screen != null) {
            WaltzCameraState.setDragging(false);
            return;
        }
        // 左键：按下沿按光标所在屏幕位置发一次选择，同时整段当拖拽用。按下瞬间没有位移，不会误转镜头。
        if (button == 0) {
            WaltzCameraState.setDragging(action == 1);
            if (action == 1) {
                // 本地当帧算命中，镜像同刻更新，服务端只落槽：省掉一个 HUD 推送周期
                org.agmas.morpheus.client.LocalPick.selectAt(
                        ins.mouseHandler.xpos(), ins.mouseHandler.ypos());
            }
            ci.cancel();
            return;
        }
        // 右键：视角期间本体被钉住、朝向不跟鼠标走，方向只能把相机角发给服务端
        if (button == 1) {
            if (action == 1) {
                ClientPlayNetworking.send(
                        new WaltzDashKeyPayload(WaltzCameraState.getYaw(), WaltzCameraState.getPitch()));
            }
            ci.cancel();
        }
    }
}
