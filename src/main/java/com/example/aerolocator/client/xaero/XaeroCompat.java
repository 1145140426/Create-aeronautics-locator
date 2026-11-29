package com.example.aerolocator.client.xaero;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.client.LocatorClientTools;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import xaero.map.gui.GuiMap;

import java.util.List;
import java.util.Optional;

/**
 * <b>所有直接引用 Xaero 类的客户端逻辑都集中在这里</b>。
 *
 * <p>本类只能在确认 {@code xaeroworldmap / xaerominimap} 已加载之后调用；
 * 没装 Xaero 时这个类永远不会被加载，所以模组本体不依赖它。
 */
public final class XaeroCompat {

    private XaeroCompat() {
    }

    // ------------------------------------------------------------------ 可用性判断

    /** 是否装了任意一个 Xaero 模组（不引用 Xaero 类，可安全调用）。 */
    public static boolean isLoaded() {
        return XaeroIntegration.isLoaded();
    }

    // ------------------------------------------------------------------ 世界地图：不可用提示

    /** 世界地图右键菜单里「获取定位」不可用时，鼠标悬停在菜单上会打出「没有定位器」。 */
    public static void renderMenuTooltipIfNeeded(Object screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (!(screen instanceof GuiMap map) || LocatorClientTools.canGetLocator()) {
            return;
        }
        Optional<int[]> bounds = XaeroIntegration.menuWidgetBounds(map);
        if (bounds.isEmpty()) {
            return;
        }
        int[] b = bounds.get();
        boolean insideMenu = mouseX >= b[0] && mouseX <= b[0] + b[2]
                && mouseY >= b[1] && mouseY <= b[1] + b[3];
        if (!insideMenu) {
            return;
        }
        Component text = Component.translatable("aerolocator.tooltip.no_locator");
        Minecraft minecraft = Minecraft.getInstance();
        int width = minecraft.font.width(text) + 6;
        int x = mouseX + 10;
        int y = mouseY + 10;
        graphics.fill(x - 2, y - 2, x + width + 2, y + 12, 0xA0100010);
        graphics.drawString(minecraft.font, text, x, y, 0xFFFF7070, false);
    }

    // ------------------------------------------------------------------ 调试命令

    /** 把世界地图现场的诊断信息追加到 lines。 */
    public static void appendMapDiagnostics(Object screen, List<String> lines) {
        if (!(screen instanceof GuiMap map)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        try {
            double rawX = xaero.map.misc.Misc.getMouseX(minecraft, false);
            double rawY = xaero.map.misc.Misc.getMouseY(minecraft, false);
            lines.add("raw = " + XaeroIntegration.describeRawFields(map));
            lines.add("computed = " + XaeroIntegration.computeTargetRaw(map, rawX, rawY));
        } catch (Throwable t) {
            lines.add("mapDiagnosticsFailed = " + t.getClass().getSimpleName());
        }
        lines.add("mapDimension = " + XaeroIntegration.currentMapDimension(map));
        lines.add("menuOptions = " + XaeroIntegration.describeOptions(map));
        lines.add("canGetLocator = " + LocatorClientTools.canGetLocator());
    }

    // ------------------------------------------------------------------ 导航台护目镜提示（与本类其它方法一致，只在装 Xaero 时才会走到）


    /** 视线命中的方块实体（供护目镜提示使用，避免在公共代码里摸客户端类）。 */
    public static BlockEntity lookingAtBlockEntity(Player player, double reach) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        HitResult hit = player.pick(reach, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)) {
            return null;
        }
        return minecraft.level.getBlockEntity(blockHit.getBlockPos());
    }

    static void log(String message) {
        Aerolocator.LOGGER.info("[{}] {}", Aerolocator.MOD_ID, message);
    }
}
