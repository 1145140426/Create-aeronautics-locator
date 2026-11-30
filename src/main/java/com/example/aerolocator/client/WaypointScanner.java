package com.example.aerolocator.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 纯文件系统层面的 Xaero 路径点扫描器（<b>不引用任何 Minecraft 类</b>，因此可以离线测试）。
 *
 * <p>Xaero 的存储结构随场景不同：
 * <pre>
 * 单机：        &lt;gameDir&gt;/xaero/minimap/&lt;世界名&gt;/dim%0/waypoints.txt
 * 多人服务器：  &lt;gameDir&gt;/xaero/minimap/mp/&lt;服务器&gt;/dim%0/waypoints.txt
 * 多世界检测开：&lt;gameDir&gt;/xaero/minimap/mp/&lt;服务器&gt;/&lt;子世界&gt;/dim%0/waypoints.txt
 * </pre>
 * 1.0.1 之前只扫「minimap 的直接子目录」，所以**联机时找不到路径点**（路径点藏在 mp/ 里面）。
 * 这里改为：先按服务器地址/世界名精确匹配，再逐层兜底扫描，最后按修改时间挑最新的一个世界目录，
 * 且只返回**同一个世界**里的条目，不会把服务器和单机的路径点混在一起。
 */
public final class WaypointScanner {

    /** 一条原始路径点（维度键 + 名字 + 坐标 + 颜色索引）。 */
    public record RawEntry(String dimension, String name, int x, int y, int z, int color) {
    }

    private WaypointScanner() {
    }

    /**
     * 扫描路径点。
     *
     * @param minimapBase {@code <gameDir>/xaero/minimap}
     * @param serverHint  联机时的服务器地址（可空）
     * @param levelHint   单机时的世界名（可空）
     */
    public static List<RawEntry> scan(Path minimapBase, String serverHint, String levelHint) {
        if (minimapBase == null || !Files.isDirectory(minimapBase)) {
            return List.of();
        }
        for (Path root : candidateRoots(minimapBase, serverHint, levelHint)) {
            List<RawEntry> entries = readWorld(root);
            if (!entries.isEmpty()) {
                return entries;
            }
        }
        return List.of();
    }

    /** 按优先级列出可能的世界目录。 */
    public static List<Path> candidateRoots(Path base, String serverHint, String levelHint) {
        List<Path> roots = new ArrayList<>();

        Path mp = base.resolve("mp");
        if (Files.isDirectory(mp)) {
            List<Path> servers = listDirs(mp);
            // 1) 服务器目录名与地址匹配（Xaero 会把非法字符换成 _）
            if (serverHint != null && !serverHint.isBlank()) {
                String needle = sanitize(serverHint);
                for (Path server : servers) {
                    String name = sanitize(server.getFileName().toString());
                    if (name.equals(needle) || name.startsWith(needle) || needle.startsWith(name)) {
                        roots.add(server);
                        // 多世界检测：服务器下面还有子世界
                        for (Path sub : listDirs(server)) {
                            roots.add(sub);
                        }
                    }
                }
            }
        }

        // 2) 单机世界名（必须排在 mp 兜底之前，否则单机存档会被服务器目录抢走）
        if (levelHint != null && !levelHint.isBlank()) {
            Path named = base.resolve(levelHint);
            if (Files.isDirectory(named)) {
                roots.add(named);
                roots.addAll(listDirs(named));
            }
        }

        // 3) 兜底：mp 下所有服务器目录 + 它们的子世界，按修改时间倒序
        if (Files.isDirectory(mp)) {
            List<Path> byTime = new ArrayList<>();
            for (Path server : listDirs(mp)) {
                byTime.add(server);
                byTime.addAll(listDirs(server));
            }
            byTime.sort(Comparator.comparingLong(WaypointScanner::lastModified).reversed());
            roots.addAll(byTime);
        }

        // 4) 最后兜底：minimap 的直接子目录（单机旧结构），以及任何含 dim% 的目录
        List<Path> direct = listDirs(base);
        direct.sort(Comparator.comparingLong(WaypointScanner::lastModified).reversed());
        for (Path dir : direct) {
            if (!"mp".equals(dir.getFileName().toString())) {
                roots.add(dir);
                roots.addAll(listDirs(dir));
            }
        }

        // 去重并保持顺序
        List<Path> unique = new ArrayList<>();
        for (Path p : roots) {
            if (p != null && !unique.contains(p) && looksLikeWorldRoot(p)) {
                unique.add(p);
            }
        }
        return unique;
    }

    /** 读取一个世界目录下所有 dim%&#42;/waypoints.txt。 */
    public static List<RawEntry> readWorld(Path worldRoot) {
        List<RawEntry> entries = new ArrayList<>();
        if (worldRoot == null || !Files.isDirectory(worldRoot)) {
            return entries;
        }
        for (Path dimDir : listDirs(worldRoot)) {
            String folder = dimDir.getFileName().toString();
            if (!folder.startsWith("dim%")) {
                continue;
            }
            Path file = dimDir.resolve("waypoints.txt");
            if (!Files.isRegularFile(file)) {
                continue;
            }
            String dimension = dimensionOf(folder);
            try {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    RawEntry entry = parseLine(dimension, line);
                    if (entry != null) {
                        entries.add(entry);
                    }
                }
            } catch (IOException ignored) {
                // 单个维度读失败不影响其它维度
            }
        }
        return entries;
    }

    /** dim%0 → minecraft:overworld，dim%-1 → the_nether，dim%1 → the_end，其它保留原样。 */
    public static String dimensionOf(String folder) {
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

    /** 该目录是否像一个世界目录（至少有一个 dim%&#42;/waypoints.txt）。 */
    public static boolean looksLikeWorldRoot(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) {
            return false;
        }
        for (Path child : listDirs(dir)) {
            if (child.getFileName().toString().startsWith("dim%")
                    && Files.isRegularFile(child.resolve("waypoints.txt"))) {
                return true;
            }
        }
        return false;
    }

    /** waypoint:name:initials:x:y:z:color:... */
    public static RawEntry parseLine(String dimension, String line) {
        if (line == null || !line.startsWith("waypoint:")) {
            return null;
        }
        String[] parts = line.split(":", 8);
        if (parts.length < 7) {
            return null;
        }
        try {
            String name = parts[1];
            if (name.isEmpty()) {
                return null;
            }
            return new RawEntry(dimension, name,
                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
                    Integer.parseInt(parts[5]), Integer.parseInt(parts[6]));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    // ------------------------------------------------------------------ 工具

    private static List<Path> listDirs(Path dir) {
        List<Path> dirs = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) {
            return dirs;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                if (Files.isDirectory(p)) {
                    dirs.add(p);
                }
            }
        } catch (IOException ignored) {
            // 读不到就当空目录
        }
        return dirs;
    }

    private static long lastModified(Path dir) {
        try {
            Path marker = dir.resolve("dim%0").resolve("waypoints.txt");
            Path target = Files.isRegularFile(marker) ? marker : dir;
            return Files.getLastModifiedTime(target).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    /** Xaero 会把目录名里的非法字符替换成下划线，这里统一成小写字母数字。 */
    static String sanitize(String raw) {
        return raw == null ? "" : raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
    }
}
