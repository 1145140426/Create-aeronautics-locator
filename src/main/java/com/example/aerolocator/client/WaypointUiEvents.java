package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 两个界面上的「可用状态 + 悬浮提示」刷新。
 *
 * <p><b>本类不引用任何 Xaero 类</b>：装了 Xaero 时才转交给
 * {@code client.xaero.XaeroCompat}；没装时本类只会去刷新路径点管理界面的按钮
 * （那个界面本身也是 Xaero 的，不存在就什么也不做）—— 因此模组在无 Xaero 环境里照常运行。
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID, value = Dist.CLIENT)
public final class WaypointUiEvents {

    private WaypointUiEvents() {
    }

    private static boolean xaeroLoaded() {
        ModList modList = ModList.get();
        return modList != null && (modList.isLoaded("xaeroworldmap") || modList.isLoaded("xaerominimap"));
    }

    @SubscribeEvent
    public static void onRender(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (screen == null) {
            return;
        }
        if (isWaypointScreen(screen)) {
            WaypointLocatorButton.refresh(screen);
            return;
        }
        if (!xaeroLoaded()) {
            return;
        }
        // 世界地图：不可用时在鼠标旁提示（所有 Xaero 类都只出现在 XaeroCompat 里）
        com.example.aerolocator.client.xaero.XaeroCompat.renderMenuTooltipIfNeeded(
                screen, event.getGuiGraphics(), event.getMouseX(), event.getMouseY());
    }

    private static boolean isWaypointScreen(Screen screen) {
        String name = screen.getClass().getName();
        return name.startsWith("xaero.") && name.toLowerCase(java.util.Locale.ROOT).contains("waypoint");
    }
}
