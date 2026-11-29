package com.example.aerolocator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 读取 Xaero 的路径点文件，供定位器 UI 做「路径点名自动补全」。
 *
 * <p>Xaero 把路径点存在 <code>&lt;游戏目录&gt;/xaero/minimap/&lt;世界&gt;/dim%N/waypoints.txt</code>，
 * 每行格式（首行是注释）：
 * <pre>waypoint:name:initials:x:y:z:color:disabled:type:set:rotate:tp_yaw:visibility:destination</pre>
 * 目录名 dim%N 对应维度编号：0 = 主世界、-1 = 下界、1 = 末地，其它编号按原样保留。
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

    /** 扫描当前世界的所有路径点。 */
    public static List<Entry> load() {
        List<Entry> entries = new ArrayList<>();
        Path root = findRoot();
        if (root == null) {
            return entries;
        }
        try (DirectoryStream<Path> dims = Files.newDirectoryStream(root)) {
            for (Path dir : dims) {
                if (!Files.isDirectory(dir)) {
                    continue;
                }
                String folder = dir.getFileName().toString();
                Path file = dir.resolve("waypoints.txt");
                if (!Files.isRegularFile(file)) {
                    continue;
                }
                String dimension = dimensionOf(folder);
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    Entry entry = parseLine(dimension, line);
                    if (entry != null) {
                        entries.add(entry);
                    }
                }
            }
        } catch (IOException ignored) {
            // 读不到就当没有路径点，UI 仍然可用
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
        String needle = prefix.toLowerCase(Locale.ROOT);
        List<Entry> result = new ArrayList<>();
        for (Entry entry : entries) {
            if (!entry.dimension().equals(dimensionId)) {
                continue;
            }
            if (needle.isEmpty() || entry.name().toLowerCase(Locale.ROOT).startsWith(needle)) {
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
     * <p><b>直接用 Xaero 自己的调色板</b>：{@code xaero.hud.minimap.waypoint.WaypointColor}
     * 是一个 21 色枚举，{@code fromIndex(int)} + {@code getHex()} 就是地图上画路径点的颜色，
     * 这样界面里的小色块与地图上的路径点颜色完全一致（之前硬编码的 16 色标准色板对不上）。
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
    private static Entry parseLine(String dimension, String line) {
        if (!line.startsWith("waypoint:")) {
            return null;
        }
        String[] parts = line.split(":", 8);
        if (parts.length < 7) {
            return null;
        }
        try {
            String name = parts[1];
            int x = Integer.parseInt(parts[3]);
            int y = Integer.parseInt(parts[4]);
            int z = Integer.parseInt(parts[5]);
            int color = Integer.parseInt(parts[6]);
            if (name.isEmpty()) {
                return null;
            }
            return new Entry(dimension, name, x, y, z, color);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** dim%0 → minecraft:overworld，dim%-1 → the_nether，dim%1 → the_end。 */
    private static String dimensionOf(String folder) {
        if (!folder.startsWith("dim%")) {
            return folder;
        }
        String id = folder.substring(4);
        return switch (id) {
            case "0" -> "minecraft:overworld";
            case "-1" -> "minecraft:the_nether";
            case "1" -> "minecraft:the_end";
            default -> "dim%" + id;
        };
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

    /** 找到当前世界的路径点根目录：<gameDir>/xaero/minimap/<世界>。 */
    @Nullable
    private static Path findRoot() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        Path base = minecraft.gameDirectory.toPath().resolve("xaero").resolve("minimap");
        if (!Files.isDirectory(base)) {
            return null;
        }
        // 取最近修改过的子目录（当前世界）
        Path best = null;
        long bestTime = Long.MIN_VALUE;
        try (DirectoryStream<Path> worlds = Files.newDirectoryStream(base)) {
            for (Path world : worlds) {
                if (!Files.isDirectory(world)) {
                    continue;
                }
                Path dim = world.resolve("dim%0");
                Path candidate = Files.isDirectory(dim) ? dim : world;
                long time = Files.getLastModifiedTime(candidate).toMillis();
                if (time > bestTime) {
                    bestTime = time;
                    best = world;
                }
            }
        } catch (IOException ignored) {
            return null;
        }
        return best;
    }
}
