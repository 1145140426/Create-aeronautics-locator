package com.example.aerolocator.client.xaero;

import com.example.aerolocator.Aerolocator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import xaero.map.MapProcessor;
import xaero.map.gui.GuiMap;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.world.MapDimension;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Xaero 世界地图的只读对接层（编译期依赖 Xaero 公开类，仅客户端）。
 *
 * <p>坐标换算完全照抄 Xaero 自己在 {@code GuiMap.render} 里的实现：
 * <pre>
 *   mouseBlockPosX = floor(cameraX + (rawMouseX - windowWidth  / 2) / scale)
 *   mouseBlockPosZ = floor(cameraZ + (rawMouseY - windowHeight / 2) / scale)
 *   mouseBlockDim  = mapProcessor.mapWorld.currentDimension.dimId
 * </pre>
 * 其中 {@code rawMouseX/Y} 与 Xaero 一样来自 {@code Misc.getMouseX/Y(mc, false)}。
 * 优先读 Xaero 已经写好的 {@code mouseBlockPos*} 字段，读不到再自己算。
 */
public final class XaeroIntegration {
    public static final String WORLD_MAP_MODID = "xaeroworldmap";
    /** Xaero 用 32767 表示「Y 未知」（非洞穴模式）。 */
    private static final int UNKNOWN_Y = 32767;

    private static Field mouseXField;
    private static Field mouseYField;
    private static Field mouseZField;
    private static Field mouseDimField;
    private static Field cameraXField;
    private static Field cameraZField;
    private static Field scaleField;
    private static boolean fieldsLookedUp;
    private static java.lang.reflect.Field rightClickMenuField;

    private XaeroIntegration() {
    }

    public static boolean isLoaded() {
        try {
            ModList list = ModList.get();
            return list != null && list.isLoaded(WORLD_MAP_MODID);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void lookupFields() {
        if (fieldsLookedUp) {
            return;
        }
        fieldsLookedUp = true;
        try {
            mouseXField = GuiMap.class.getDeclaredField("mouseBlockPosX");
            mouseYField = GuiMap.class.getDeclaredField("mouseBlockPosY");
            mouseZField = GuiMap.class.getDeclaredField("mouseBlockPosZ");
            mouseDimField = GuiMap.class.getDeclaredField("mouseBlockDim");
            cameraXField = GuiMap.class.getDeclaredField("cameraX");
            cameraZField = GuiMap.class.getDeclaredField("cameraZ");
            scaleField = GuiMap.class.getDeclaredField("scale");
            for (Field field : new Field[]{mouseXField, mouseYField, mouseZField, mouseDimField,
                    cameraXField, cameraZField, scaleField}) {
                field.setAccessible(true);
            }
        } catch (Throwable t) {
            Aerolocator.LOGGER.warn("[{}] GuiMap 字段不可用: {}", Aerolocator.MOD_ID, t.toString());
        }
    }

    /**
     * 用「窗口像素坐标」换算鼠标所指的世界坐标。
     *
     * @param rawMouseX Xaero 的 {@code Misc.getMouseX(mc, false)}，即未按 GUI 缩放过的像素坐标
     */
    public static Optional<GlobalPos> computeTargetRaw(GuiMap map, double rawMouseX, double rawMouseY) {
        lookupFields();

        // 1) Xaero 自己算好的字段
        ResourceKey<Level> dimension = readDimension(map);
        if (mouseXField != null) {
            try {
                int x = mouseXField.getInt(map);
                int y = mouseYField.getInt(map);
                int z = mouseZField.getInt(map);
                if (isPlausible(x) && isPlausible(z) && dimension != null) {
                    return Optional.of(GlobalPos.of(dimension, new BlockPos(x, resolveY(y), z)));
                }
            } catch (Throwable ignored) {
                // 走 2)
            }
        }

        // 2) 照抄 Xaero 的公式自己算
        try {
            if (cameraXField == null) {
                return Optional.empty();
            }
            double scale = scaleField.getDouble(map);
            if (scale <= 0.0) {
                return Optional.empty();
            }
            Minecraft minecraft = Minecraft.getInstance();
            int windowWidth = minecraft.getWindow().getWidth();
            int windowHeight = minecraft.getWindow().getHeight();
            double worldX = cameraXField.getDouble(map) + (rawMouseX - windowWidth / 2.0) / scale;
            double worldZ = cameraZField.getDouble(map) + (rawMouseY - windowHeight / 2.0) / scale;
            if (dimension == null) {
                dimension = currentMapDimension(map);
            }
            if (dimension == null) {
                return Optional.empty();
            }
            return Optional.of(GlobalPos.of(dimension,
                    new BlockPos((int) Math.floor(worldX), resolveY(UNKNOWN_Y), (int) Math.floor(worldZ))));
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    /** GUI 缩放坐标版本（诊断命令用）。 */
    public static Optional<GlobalPos> computeTarget(GuiMap map, double guiMouseX, double guiMouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        double guiScale = minecraft.getWindow().getGuiScale();
        return computeTargetRaw(map, guiMouseX * guiScale, guiMouseY * guiScale);
    }

    @Nullable
    private static ResourceKey<Level> readDimension(GuiMap map) {
        if (mouseDimField != null) {
            try {
                @SuppressWarnings("unchecked")
                ResourceKey<Level> dimension = (ResourceKey<Level>) mouseDimField.get(map);
                if (dimension != null) {
                    return dimension;
                }
            } catch (Throwable ignored) {
                // fall through
            }
        }
        return currentMapDimension(map);
    }

    /** Xaero 当前正在看的地图维度。 */
    @Nullable
    public static ResourceKey<Level> currentMapDimension(GuiMap map) {
        try {
            MapProcessor processor = map.getMapProcessor();
            if (processor == null || processor.getMapWorld() == null) {
                return null;
            }
            MapDimension dimension = processor.getMapWorld().getCurrentDimension();
            return dimension == null ? null : dimension.getDimId();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int resolveY(int xaeroY) {
        if (xaeroY != UNKNOWN_Y && xaeroY > -256 && xaeroY < 4096) {
            return xaeroY;
        }
        Player player = Minecraft.getInstance().player;
        return player == null ? 64 : (int) Math.floor(player.getY());
    }

    private static boolean isPlausible(int coordinate) {
        return Math.abs(coordinate) <= 30_000_000;
    }

    /**
     * 启动自检：强制加载 Xaero 的这两个类，检查我们的 mixin 处理器是否真的被织进去了。
     * 类名用字符串，避免没装 Xaero 时类加载失败。
     */
    public static String verifyMixins() {
        return "GuiMap=" + hasOurHandler("xaero.map.gui.GuiMap")
                + " WaypointReader=" + hasOurHandler("xaero.map.mods.gui.WaypointReader");
    }

    private static boolean hasOurHandler(String className) {
        try {
            Class<?> type = Class.forName(className, false, XaeroIntegration.class.getClassLoader());
            for (java.lang.reflect.Method method : type.getDeclaredMethods()) {
                if (method.getName().startsWith("aerolocator$")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // 类不存在 = 没装 Xaero
        }
        return false;
    }

    /** 诊断用：原始字段值，用来判断到底走了哪条路。 */
    public static String describeRawFields(GuiMap map) {
        lookupFields();
        try {
            return "mouseBlockPos=(" + (mouseXField == null ? "?" : mouseXField.get(map))
                    + "," + (mouseYField == null ? "?" : mouseYField.get(map))
                    + "," + (mouseZField == null ? "?" : mouseZField.get(map)) + ")"
                    + " dim=" + (mouseDimField == null ? "?" : mouseDimField.get(map))
                    + " camera=(" + (cameraXField == null ? "?" : cameraXField.get(map))
                    + "," + (cameraZField == null ? "?" : cameraZField.get(map)) + ")"
                    + " scale=" + (scaleField == null ? "?" : scaleField.get(map));
        } catch (Throwable t) {
            return "error: " + t;
        }
    }

    /** 诊断用：Xaero 原生菜单条目（含我们注入的那条）。 */
    public static List<String> describeOptions(GuiMap map) {
        List<String> names = new ArrayList<>();
        try {
            for (RightClickOption option : map.getRightClickOptions()) {
                names.add(option.getDisplayName().getString());
            }
        } catch (Throwable t) {
            names.add("error: " + t);
        }
        return names;
    }
    /** 读取 Xaero 当前下拉菜单的矩形 {x, y, w, h}；没有菜单时返回空。 */
    public static java.util.Optional<int[]> menuWidgetBounds(GuiMap map) {
        lookupFields();
        if (rightClickMenuField == null) {
            return java.util.Optional.empty();
        }
        try {
            Object menu = rightClickMenuField.get(map);
            if (menu instanceof net.minecraft.client.gui.components.AbstractWidget widget) {
                return java.util.Optional.of(new int[]{widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()});
            }
        } catch (Throwable ignored) {
            // ignore
        }
        return java.util.Optional.empty();
    }
}