package com.example.aerolocator.mixin;

import com.example.aerolocator.client.xaero.GetLocatorOption;
import com.example.aerolocator.client.xaero.XaeroIntegration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.GuiMap;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.misc.Misc;

import java.util.ArrayList;
import java.util.Optional;

/**
 * 把「获取定位」加进**世界地图本身的右键菜单**。
 *
 * <p>照 XaeroPlus 的做法：{@code GuiMap#getRightClickOptions()} 每次调用都会新建一个
 * {@code ArrayList} 交给 {@code GuiRightClickMenu}，所以在 {@code RETURN} 处往里追加一条，
 * Xaero 弹出的原生菜单里就自然带上了我们这一项 —— 不需要替换它的任何控件。
 */
@Mixin(GuiMap.class)
public abstract class GuiMapMixin {

    @Inject(method = "getRightClickOptions", at = @At("RETURN"), require = 0)
    private void aerolocator$addGetLocatorOption(CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        try {
            ArrayList<RightClickOption> options = cir.getReturnValue();
            if (options == null || options.isEmpty()) {
                return;
            }
            GuiMap map = (GuiMap) (Object) this;
            Minecraft minecraft = Minecraft.getInstance();
            // Xaero 自己也是用这两个值算鼠标坐标的（见 GuiMap.render）
            double rawX = Misc.getMouseX(minecraft, false);
            double rawY = Misc.getMouseY(minecraft, false);
            Optional<GlobalPos> target = XaeroIntegration.computeTargetRaw(map, rawX, rawY);
            if (target.isEmpty()) {
                return;
            }
            GetLocatorOption option = new GetLocatorOption(options.size(), map,
                    target.get().dimension().location(), target.get().pos(), null);
            // 生存模式且没有未激活定位器时置灰（点击无效），悬停提示由 WaypointUiEvents 画
            if (!com.example.aerolocator.client.LocatorClientTools.canGetLocator()) {
                option.setActive(false);
            }
            options.add(option);
        } catch (Throwable ignored) {
            // 宁可不加条目，也绝不打断 Xaero 的菜单构建
        }
    }
}
