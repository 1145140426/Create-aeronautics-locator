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

    /**
     * 按优先级列出可能的世界目录：
     * <ol>
     *   <li>{@code mp/<服务器>}（Xaero 新版布局）及其子世界；</li>
     *   <li>{@code Multiplayer_<服务器>}（旧版布局，直接躺在 minimap 下）及其子世界；</li>
     *   <li>单机存档目录 {@code <世界名>}；</li>
     *   <li>兜底：{@code mp/} 下所有目录、minimap 下所有目录，按修改时间倒序。</li>
     * </ol>
     */
    public static List<Path> candidateRoots(Path base, String serverHint, String levelHint) {
        List<Path> roots = new ArrayList<>();
        String needle = sanitize(serverHint == null ? "" : serverHint);

        // 1) mp/<服务器>
        Path mp = base.resolve("mp");
        if (Files.isDirectory(mp) && !needle.isEmpty()) {
            for (Path server : listDirs(mp)) {
                if (matchesServer(server.getFileName().toString(), needle)) {
                    roots.add(server);
                    roots.addAll(listDirs(server));
                }
            }
        }

        // 2) Multiplayer_<服务器>（旧式，直接位于 minimap 下）
        if (!needle.isEmpty()) {
            for (Path dir : listDirs(base)) {
                String name = dir.getFileName().toString();
                if ("mp".equals(name)) {
                    continue;
                }
                if (matchesServer(name, needle)) {
                    roots.add(dir);
                    roots.addAll(listDirs(dir));
                }
            }
        }

        // 3) 单机存档
        if (levelHint != null && !levelHint.isBlank()) {
            Path named = base.resolve(levelHint);
            if (Files.isDirectory(named)) {
                roots.add(named);
                roots.addAll(listDirs(named));
            }
        }

        // 4) 兜底：mp 下所有服务器目录 + minimap 下所有目录，按修改时间倒序
        List<Path> byTime = new ArrayList<>();
        if (Files.isDirectory(mp)) {
            for (Path server : listDirs(mp)) {
                byTime.add(server);
                byTime.addAll(listDirs(server));
            }
        }
        for (Path dir : listDirs(base)) {
            if (!"mp".equals(dir.getFileName().toString())) {
                byTime.add(dir);
                byTime.addAll(listDirs(dir));
            }
        }
        byTime.sort(Comparator.comparingLong(WaypointScanner::lastModified).reversed());
        roots.addAll(byTime);

        // 去重 + 只保留真的像世界目录的
        List<Path> unique = new ArrayList<>();
        for (Path p : roots) {
            if (p != null && !unique.contains(p) && looksLikeWorldRoot(p)) {
                unique.add(p);
            }
        }
        return unique;
    }

    /** 目录名是否对应这个服务器地址（兼容旧式 {@code Multiplayer_} 前缀与非法字符替换）。 */
    private static boolean matchesServer(String dirName, String needle) {
        String name = sanitize(dirName);
        if (name.startsWith("multiplayer_")) {
            name = name.substring("multiplayer_".length());
        }
        if (needle.isEmpty()) {
            return false;
        }
        return name.equals(needle) || name.startsWith(needle) || needle.startsWith(name);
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
            String dimension = dimensionOf(folder);
            // 1.0.2：不同 Xaero 版本的路径点文件名不同
            //   waypoints.txt                       ← 关闭多世界检测时
            //   mw$<worldId>_<subId>.txt            ← 开启多世界检测时（本机实测就是这种）
            // 因此读取该维度目录下所有 .txt，并用 (名字+坐标) 去重。
            List<Path> files = listTxt(dimDir);
            for (Path file : files) {
                try {
                    for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                        RawEntry entry = parseLine(dimension, line);
                        if (entry != null && !containsEntry(entries, entry)) {
                            entries.add(entry);
                        }
                    }
                } catch (IOException ignored) {
                    // 单个文件读失败不影响其它文件
                }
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
            if (child.getFileName().toString().startsWith("dim%") && !listTxt(child).isEmpty()) {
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

    /** 列出一个维度目录下的所有 .txt 路径点文件（不同 Xaero 版本命名不同）。 */
    private static List<Path> listTxt(Path dir) {
        List<Path> files = new ArrayList<>();
        if (dir == null || !Files.isDirectory(dir)) {
            return files;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path p : stream) {
                String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (Files.isRegularFile(p) && name.endsWith(".txt") && !name.equals("config.txt")) {
                    files.add(p);
                }
            }
        } catch (IOException ignored) {
            // 读不到就当没有
        }
        return files;
    }

    private static boolean containsEntry(List<RawEntry> entries, RawEntry candidate) {
        for (RawEntry e : entries) {
            if (e.name().equals(candidate.name()) && e.x() == candidate.x()
                    && e.z() == candidate.z() && e.dimension().equals(candidate.dimension())) {
                return true;
            }
        }
        return false;
    }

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
