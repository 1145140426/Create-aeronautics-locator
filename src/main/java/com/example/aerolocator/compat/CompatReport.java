package com.example.aerolocator.compat;

import com.example.aerolocator.Aerolocator;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 兼容性自检报告：列出本模组会对接的各个可选项是否安装、装的是什么版本，
 * 以及对接层当前是否真的启用。玩家反馈「某个功能没出现」时，跑一次 {@code /aerolocator compat} 就能定位。
 *
 * <p>本类只用 {@link ModList} 和字符串，不引用任何第三方模组的类，因此在任何环境下都能安全执行。
 */
public final class CompatReport {

    /** 关注的可选/必需前置。 */
    private static final String[][] WATCHED = {
            {"create", "机械动力 Create"},
            {"simulated", "机械动力：航空学 Create: Aeronautics"},
            {"sable", "Sable（航空学的依赖）"},
            {"xaeroworldmap", "Xaero's World Map"},
            {"xaerominimap", "Xaero's Minimap"},
            {"xaerolib", "XaeroLib"},
    };

    private CompatReport() {
    }

    public static List<String> lines() {
        List<String> lines = new ArrayList<>();
        lines.add("== aerolocator 兼容性报告 ==");
        lines.add("  本体: " + versionOf(Aerolocator.MOD_ID).orElse("?")
                + "   Minecraft: " + versionOf("minecraft").orElse("?")
                + "   NeoForge: " + versionOf("neoforge").orElse("?"));
        lines.add("  前置状态:");
        for (String[] entry : WATCHED) {
            boolean loaded = isLoaded(entry[0]);
            String version = versionOf(entry[0]).orElse("-");
            lines.add(String.format("    %-9s %-5s %s", entry[0], loaded ? "已装" : "未装",
                    loaded ? version : entry[1]));
        }
        lines.add("  对接状态:");
        lines.add("    导航台对接（simulated）: " + simulatedStatus());
        lines.add("    地图联动（Xaero）: " + xaeroStatus());
        lines.add("    护目镜提示: " + (isLoaded("create") ? "可用（create 已装）" : "不可用（未装 create）"));
        return lines;
    }

    private static String simulatedStatus() {
        if (!isLoaded("simulated")) {
            return "未启用（未安装 simulated）";
        }
        try {
            // 只在这个分支里碰对接层；它内部已做 try/catch，任何版本不匹配都会退化成“未注册”
            return SimulatedIntegration.describe();
        } catch (Throwable t) {
            return "未启用（对接层加载失败：" + t.getClass().getSimpleName() + "）";
        }
    }

    private static String xaeroStatus() {
        boolean worldMap = isLoaded("xaeroworldmap");
        boolean minimap = isLoaded("xaerominimap");
        if (!worldMap && !minimap) {
            return "未启用（未安装 Xaero 地图模组）";
        }
        StringBuilder sb = new StringBuilder("已启用（右键菜单 / 路径点按钮按需注入，注入失败不影响本体）");
        sb.append(" [worldmap=").append(worldMap ? "有" : "无")
                .append(", minimap=").append(minimap ? "有" : "无").append(']');
        return sb.toString();
    }

    private static boolean isLoaded(String modId) {
        ModList list = ModList.get();
        return list != null && list.isLoaded(modId);
    }

    private static Optional<String> versionOf(String modId) {
        ModList list = ModList.get();
        if (list == null) {
            return Optional.empty();
        }
        try {
            return list.getModContainerById(modId)
                    .map(container -> container.getModInfo().getVersion().toString());
        } catch (Throwable t) {
            return Optional.empty();
        }
    }
}
