package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Xaero「路径点管理界面」底栏的「获取定位」按钮。
 *
 * <p>可用条件（任一不满足就置灰 + 悬浮提示「没有定位器」）：
 * <ul>
 *   <li>列表里选中了某个路径点；</li>
 *   <li>创造模式，或背包里有一枚未激活定位器。</li>
 * </ul>
 */
public final class WaypointLocatorButton {
    private static final Map<Object, Button> BUTTONS = new WeakHashMap<>();
    private static final int WIDTH = 100;
    private static final int HEIGHT = 20;

    private WaypointLocatorButton() {
    }

    /** 在路径点管理界面底栏右下角挂一个按钮。 */
    public static void attach(Object screen) {
        if (!(screen instanceof net.minecraft.client.gui.screens.Screen mcScreen)) {
            return;
        }
        int x = mcScreen.width - WIDTH - 8;
        int y = mcScreen.height - HEIGHT - 8;
        Button button = Button.builder(Component.translatable("aerolocator.button.get_locator"),
                        b -> onClick(mcScreen))
                .bounds(x, y, WIDTH, HEIGHT)
                .build();
        addWidget(mcScreen, button);
        BUTTONS.put(screen, button);
        refresh(screen);
    }

    /** Screen#addRenderableWidget 是 protected，这里用反射调用（把按钮同时挂进 children/renderables/narratables）。 */
    private static void addWidget(net.minecraft.client.gui.screens.Screen screen,
                                  Button button) {
        try {
            for (java.lang.reflect.Method method : net.minecraft.client.gui.screens.Screen.class.getDeclaredMethods()) {
                if (method.getName().equals("addRenderableWidget") && method.getParameterCount() == 1) {
                    method.setAccessible(true);
                    method.invoke(screen, button);
                    return;
                }
            }
        } catch (Throwable t) {
            Aerolocator.LOGGER.warn("[{}] 无法把按钮挂到路径点界面", Aerolocator.MOD_ID, t);
        }
    }

    /** 每帧刷新按钮的可用状态与提示。 */
    public static void refresh(Object screen) {
        Button button = BUTTONS.get(screen);
        if (button == null) {
            return;
        }
        boolean hasWaypoint = LocatorClientTools.selectedWaypoint(screen) != null;
        boolean canGet = LocatorClientTools.canGetLocator();
        button.active = hasWaypoint && canGet;
        if (!canGet) {
            button.setTooltip(Tooltip.create(Component.translatable("aerolocator.tooltip.no_locator")));
        } else if (!hasWaypoint) {
            button.setTooltip(Tooltip.create(Component.translatable("aerolocator.tooltip.pick_waypoint")));
        } else {
            button.setTooltip(null);
        }
    }

    private static void onClick(Object screen) {
        if (!LocatorClientTools.canGetLocator()) {
            return;
        }
        LocatorClientTools.WaypointInfo waypoint = LocatorClientTools.selectedWaypoint(screen);
        if (waypoint == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ResourceLocation dimension = minecraft.level == null
                ? net.minecraft.world.level.Level.OVERWORLD.location()
                : minecraft.level.dimension().location();
        PacketDistributor.sendToServer(new Net.CreateLocatorPayload(dimension,
                new BlockPos(waypoint.x(), waypoint.y(), waypoint.z()), waypoint.name()));
        Aerolocator.LOGGER.debug("[{}] 路径点界面获取定位：{} @ {},{}", Aerolocator.MOD_ID,
                waypoint.name(), waypoint.x(), waypoint.z());
    }

    @Nullable
    public static Button buttonFor(Object screen) {
        return BUTTONS.get(screen);
    }
}
