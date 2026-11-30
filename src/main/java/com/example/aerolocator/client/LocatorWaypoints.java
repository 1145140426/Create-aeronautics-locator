package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 读取 Xaero 的路径点文件，供定位器 UI 做「路径点名自动补全」。
 *
 * <p>实际的文件扫描逻辑在 {@link WaypointScanner}（纯文件系统、无 Minecraft 依赖，可离线测试）。
 * 本类只负责：找到 {@code <gameDir>/xaero/minimap}、判断当前是单机还是联机（拿世界名 / 服务器地址），
 * 再把扫描结果映射成 UI 用的 {@link Entry}。
 *
 * <p><b>1.0.1 修复</b>：联机时 Xaero 把路径点放在
 * {@code xaero/minimap/mp/<服务器>/dim%N/waypoints.txt}（多世界检测开启时还多一层子世界），
 * 旧实现只扫 minimap 的直接子目录，所以服务器里「自动匹配已有路径点」是空的。
 */
public final class LocatorWaypoints {

    /** 一条路径点。 */
    public record Entry(String dimension, String name, int x, int y, int z, int color) {
    }

    /** 维度显示名 → 维度键（用于 UI 切换与生成定位）。 */
    public record DimensionOption(String label, ResourceLocation dimensionId, String folder) {
    }

    private LocatorWaypoints() {
    }

    /** 扫描当前世界的所有路径点（单机与联机都支持）。 */
    public static List<Entry> load() {
        List<Entry> entries = new ArrayList<>();
        Path base = minimapBase();
        if (base == null) {
            return entries;
        }
        try {
            for (WaypointScanner.RawEntry raw : WaypointScanner.scan(base, serverHint(), levelHint())) {
                entries.add(new Entry(raw.dimension(), raw.name(), raw.x(), raw.y(), raw.z(), raw.color()));
            }
        } catch (Throwable t) {
            Aerolocator.LOGGER.warn("[{}] 读取 Xaero 路径点失败（自动补全将为空）：{}",
                    Aerolocator.MOD_ID, t.toString());
        }
        return entries;
    }

    /** 可选维度列表（当前维度排第一）。 */
    public static List<DimensionOption> dimensions(List<Entry> entries) {
        Map<String, DimensionOption> options = new LinkedHashMap<>();
        Minecraft minecraft = Minecraft.getInstance();
        ResourceLocation current = minecraft.level == null
                ? Level.OVERWORLD.location()
                : minecraft.level.dimension().location();
        options.put(current.toString(), new DimensionOption(labelOf(current.toString()), current, ""));
        for (Entry entry : entries) {
            options.computeIfAbsent(entry.dimension(), key -> {
                ResourceLocation id = toResourceLocation(key);
                return id == null ? null : new DimensionOption(labelOf(key), id, key);
            });
        }
        options.values().removeIf(java.util.Objects::isNull);
        return new ArrayList<>(options.values());
    }

    /** 按前缀过滤某维度的路径点（供补全用）。 */
    public static List<Entry> matching(List<Entry> entries, String dimensionId, String prefix) {
        String needle = prefix.toLowerCase(java.util.Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (!entry.dimension().equals(dimensionId)) {
                continue;
            }
            if (needle.isEmpty() || entry.name().toLowerCase(java.util.Locale.ROOT).startsWith(needle)) {
                result.add(entry);
            }
        }
        return result;
    }

    private static java.lang.reflect.Method fromIndexMethod;
    private static java.lang.reflect.Method getHexMethod;
    private static boolean paletteLooked;

    /**
     * 颜色索引 → 实际显示色。
     *
     * <p>直接用 Xaero 自己的调色板：{@code xaero.hud.minimap.waypoint.WaypointColor}
     * 是一个 21 色枚举，{@code fromIndex(int)} + {@code getHex()} 就是地图上画路径点的颜色。
     * 没装 Xaero 时退回一个近似色板。
     */
    public static int colorRgb(int index) {
        lookupPalette();
        if (fromIndexMethod != null && getHexMethod != null) {
            try {
                Object color = fromIndexMethod.invoke(null, index);
                Object hex = getHexMethod.invoke(color);
                if (hex instanceof Integer value) {
                    return value & 0xFFFFFF;
                }
            } catch (Throwable ignored) {
                // 退回近似色板
            }
        }
        int[] fallback = {
                0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
                0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
        };
        return fallback[Math.max(0, Math.min(fallback.length - 1, index))];
    }

    private static void lookupPalette() {
        if (paletteLooked) {
            return;
        }
        paletteLooked = true;
        try {
            Class<?> type = Class.forName("xaero.hud.minimap.waypoint.WaypointColor");
            fromIndexMethod = type.getMethod("fromIndex", int.class);
            getHexMethod = type.getMethod("getHex");
        } catch (Throwable ignored) {
            fromIndexMethod = null;
            getHexMethod = null;
        }
    }

    @Nullable
    private static ResourceLocation toResourceLocation(String key) {
        if (key.startsWith("dim%")) {
            return null;      // 未知维度的数值编号：不下拉、不生成定位
        }
        return ResourceLocation.tryParse(key);
    }

    private static String labelOf(String key) {
        return switch (key) {
            case "minecraft:overworld" -> "主世界";
            case "minecraft:the_nether" -> "下界";
            case "minecraft:the_end" -> "末地";
            default -> key;
        };
    }

    // ------------------------------------------------------------------ 场景判定

    /** {@code <gameDir>/xaero/minimap}；目录不存在返回 null。 */
    @Nullable
    private static Path minimapBase() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        try {
            Path base = minecraft.gameDirectory.toPath().resolve("xaero").resolve("minimap");
            return java.nio.file.Files.isDirectory(base) ? base : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 联机时返回服务器地址（Xaero 用它做 mp/ 下的目录名）。 */
    @Nullable
    private static String serverHint() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.hasSingleplayerServer()) {
                return null;      // 单机走世界名
            }
            ServerData server = minecraft.getCurrentServer();
            if (server == null) {
                return null;
            }
            String ip = server.ip;
            return (ip == null || ip.isBlank()) ? server.name : ip;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 单机时返回世界名（存档目录名）。 */
    @Nullable
    private static String levelHint() {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (!minecraft.hasSingleplayerServer()) {
                return null;
            }
            var server = minecraft.getSingleplayerServer();
            if (server == null) {
                return null;
            }
            return server.getWorldData().getLevelName();
        } catch (Throwable t) {
            return null;
        }
    }
}
