package com.example.aerolocator.compat;

import com.example.aerolocator.Aerolocator;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import dev.simulated_team.simulated.index.SimDataComponents;
import dev.simulated_team.simulated.index.SimRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 机械动力：航空学（{@code simulated}）的对接层。
 *
 * <p><b>重要</b>：这个类引用了对方模组的类，所以只有在
 * {@link #isAvailable()} 为真时才可以碰它 —— 调用点都写成
 * {@code if (SimulatedIntegration.isAvailable()) SimulatedIntegration.init(...)}，
 * JVM 会延迟解析类引用，没装航空学时本类不会被加载，也就不会 NoClassDefFoundError。
 *
 * <p>对接方式（都是对方的公开 API，来自 create-aeronautics-bundled 1.21.1-1.3.2）：
 * <ul>
 *   <li>往注册表 {@code SimRegistries.Keys.NAVIGATION_TARGET} 注册我们自己的目标类型；</li>
 *   <li>把该类型的实例写进物品的 {@code simulated:target} 组件（{@code SimDataComponents.TARGET}）。</li>
 * </ul>
 */
public final class SimulatedIntegration {
    public static final String MOD_ID = "simulated";

    private static DeferredHolder<NavigationTarget, LocatorNavigationTarget> locatorTarget;
    private static boolean initialized;

    private SimulatedIntegration() {
    }

    /** 航空学是否在场（只读 ModList，不触发本类加载对方类）。 */
    public static boolean isAvailable() {
        try {
            ModList list = ModList.get();
            return list != null && list.isLoaded(MOD_ID);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        try {
            DeferredRegister<NavigationTarget> register =
                    DeferredRegister.create(SimRegistries.Keys.NAVIGATION_TARGET, Aerolocator.MOD_ID);
            locatorTarget = register.register("locator", LocatorNavigationTarget::new);
            register.register(modBus);
            Aerolocator.LOGGER.info("[{}] 已向 simulated:NAVIGATION_TARGET 注册 aerolocator:locator", Aerolocator.MOD_ID);
        } catch (Throwable t) {
            Aerolocator.LOGGER.error("[{}] 导航台目标类型注册失败（导航台对接将不可用）", Aerolocator.MOD_ID, t);
        }
    }

    /** 给定位物品挂上 simulated:target 组件；没装航空学或注册失败时静默跳过。 */
    public static void decorate(ItemStack stack) {
        if (locatorTarget == null) {
            return;
        }
        try {
            stack.set(SimDataComponents.TARGET, locatorTarget.get());
        } catch (Throwable t) {
            Aerolocator.LOGGER.warn("[{}] 写入 simulated:target 失败", Aerolocator.MOD_ID, t);
        }
    }

    /** 清掉 simulated:target（定位器回到未激活状态时用，避免导航台仍把它当目标）。 */
    public static void clear(ItemStack stack) {
        if (locatorTarget == null) {
            return;
        }
        try {
            stack.remove(SimDataComponents.TARGET);
        } catch (Throwable t) {
            Aerolocator.LOGGER.warn("[{}] 清除 simulated:target 失败", Aerolocator.MOD_ID, t);
        }
    }

    /** 供 /aerolocator navcheck 诊断用。 */
    public static String describe() {
        if (!isAvailable()) {
            return "simulated 未安装";
        }
        String version = "(版本未知)";
        try {
            version = ModList.get().getModContainerById(MOD_ID)
                    .map(c -> c.getModInfo().getVersion().toString()).orElse(version);
        } catch (Throwable ignored) {
            // 版本号取不到不影响判断
        }
        if (locatorTarget == null) {
            return "simulated " + version + " 已安装，但 aerolocator:locator 未注册（API 可能已变化）";
        }
        return "simulated " + version + " 已安装，目标类型 = " + locatorTarget.getKey();
    }

    /**
     * 扫描玩家周围的导航台，打印它当前拿到的目标类型 + 算出来的目标坐标。
     * 这是「放上导航台就指向目标」最直接的现场证据。
     */
    public static java.util.List<String> navReport(net.minecraft.server.level.ServerPlayer player) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        lines.add("== nav table check ==");
        lines.add(describe());
        net.minecraft.server.level.ServerLevel level = player.serverLevel();
        net.minecraft.core.BlockPos origin = player.blockPosition();
        int found = 0;
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
                origin.offset(-24, -12, -24), origin.offset(24, 12, 24))) {
            if (!(level.getBlockEntity(pos) instanceof
                    dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity table)) {
                continue;
            }
            found++;
            ItemStack held;
            try {
                held = table.getHeldItem();
            } catch (Throwable t) {
                lines.add("  table @ " + pos.toShortString() + " 读取物品失败（API 变化）：" + t.getClass().getSimpleName());
                continue;
            }
            String type = "none";
            String resolved = "null";
            if (!held.isEmpty()) {
                NavigationTarget target = NavigationTarget.ofStack(held);
                if (target != null) {
                    type = String.valueOf(SimRegistries.NAVIGATION_TARGET.getKey(target));
                    try {
                        Object vec = target.getTarget(table, held);
                        resolved = String.valueOf(vec);
                    } catch (Throwable t) {
                        resolved = "error: " + t;
                    }
                }
            }
            lines.add("  table @ " + pos.toShortString() + " held=" + held.getHoverName().getString()
                    + " targetType=" + type + " -> " + resolved);
        }
        if (found == 0) {
            lines.add("  附近 24 格内没有找到导航台（先 /give @s simulated:navigation_table 放一个）");
        }
        return lines;
    }
}
