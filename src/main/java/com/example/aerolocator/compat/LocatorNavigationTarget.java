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
 *
 * <p><b>1.0.0 起为跨版本兼容做了两层防御</b>：
 * <ul>
 *   <li>{@link #getTarget} 内部全部包 try/catch —— 即使对方的方块实体方法在别的版本里改了签名，
 *       也只是「这台导航台没有目标」，不会把服务器线程带崩；</li>
 *   <li>只依赖 {@code BlockEntity#getLevel()} 这类原版稳定方法取世界，不碰对方模组的内部字段。</li>
 * </ul>
 */
public class LocatorNavigationTarget implements NavigationTarget {

    @Override
    public Vec3 getTarget(NavTableBlockEntity table, ItemStack stack) {
        try {
            GlobalPos target = LocatorData.target(stack).orElse(null);
            if (target == null) {
                return null;
            }
            Level level = table == null ? null : table.getLevel();
            if (level == null) {
                return null;
            }
            if (!target.dimension().equals(level.dimension())) {
                // 目标在另一个维度：导航台没有可指向的方向
                return null;
            }
            return Vec3.atCenterOf(target.pos());
        } catch (Throwable t) {
            Aerolocator.LOGGER.debug("[{}] 解析导航台目标时出错（已按“无目标”处理）：{}",
                    Aerolocator.MOD_ID, t.toString());
            return null;
        }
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
