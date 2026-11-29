package com.example.aerolocator.mixin;

import com.example.aerolocator.client.WaypointLocatorButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.gui.GuiWaypoints;

/**
 * 在 Xaero 的「路径点管理」界面底栏右下角挂上「获取定位」按钮。
 *
 * <p>只往界面里**追加一个原版按钮**，不替换、不改动 Xaero 自己的任何控件与布局。
 */
@Mixin(GuiWaypoints.class)
public abstract class GuiWaypointsMixin {

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private void aerolocator$addGetLocatorButton(CallbackInfo ci) {
        try {
            WaypointLocatorButton.attach((Object) this);
        } catch (Throwable ignored) {
            // 绝不因为按钮挂不上去而影响路径点界面本身
        }
    }
}
