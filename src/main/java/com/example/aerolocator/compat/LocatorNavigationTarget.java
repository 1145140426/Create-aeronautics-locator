package com.example.aerolocator.compat;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.LocatorData;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 「放上导航台就指向目标」的那一半实现。
 *
 * <p>机械动力：航空学（{@code simulated}）的导航台是这样解析物品的：
 * {@code NavigationTarget.ofStack(stack)} 直接取 {@code simulated:target} 组件
 * （{@code SimDataComponents.TARGET}），组件值就是注册表
 * {@code SimRegistries.NAVIGATION_TARGET} 里的一个 {@link NavigationTarget} 实例。
 * 它自带的 {@code simulated:compass} 只支持「绑定到子结构/飞船的磁石」或「世界出生点」，
 * 并不支持任意坐标，所以我们**注册自己的目标类型** {@code aerolocator:locator}：
 * 从物品的 {@code minecraft:lodestone_tracker}（坐标 + 维度）里读目标，跨维度时视为无目标。
 */
public class LocatorNavigationTarget implements NavigationTarget {

    @Override
    public Vec3 getTarget(NavTableBlockEntity table, ItemStack stack) {
        GlobalPos target = LocatorData.target(stack).orElse(null);
        Level level = table == null ? null : table.getLevel();
        if (target == null || level == null) {
            return null;
        }
        if (!target.dimension().equals(level.dimension())) {
            // 目标在另一个维度：导航台没有可指向的方向
            return null;
        }
        return Vec3.atCenterOf(target.pos());
    }

    /** 0 = 不设距离上限（与模拟官方的指南针 / 地图目标一致）。 */
    @Override
    public float getMaxRange() {
        return 0.0F;
    }

    @Override
    public String toString() {
        return "aerolocator:locator";
    }
}
