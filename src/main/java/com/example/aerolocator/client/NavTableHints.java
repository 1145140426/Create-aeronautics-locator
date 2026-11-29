package com.example.aerolocator.client;

import com.example.aerolocator.LocatorData;
import com.example.aerolocator.LocatorItem;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 导航台相关的护目镜提示文案判定。
 *
 * <p><b>本类引用了机械动力：航空学的类</b>，只有在 {@link GoggleHints#simulatedLoaded()}
 * 为真时才允许调用（JVM 延迟解析，未安装时本类不会被加载）。
 */
public final class NavTableHints {

    private NavTableHints() {
    }

    /**
     * @return 需要显示的红色提示文案；null 表示不需要提示
     */
    @Nullable
    public static String hintFor(@Nullable BlockEntity blockEntity) {
        if (!(blockEntity instanceof NavTableBlockEntity table)) {
            return null;
        }
        ItemStack held = table.getHeldItem();
        if (held.isEmpty() || !(held.getItem() instanceof LocatorItem)) {
            return null;
        }
        Optional<GlobalPos> target = LocatorData.target(held);
        Level level = table.getLevel();

        if (target.isEmpty()) {
            // 只有名字（或干脆未激活）的定位器放到导航台上
            return "这个定位器没有具体定位坐标！";
        }
        if (level != null && !target.get().dimension().equals(level.dimension())) {
            return "不能使用其他纬度的定位器";
        }
        return null;
    }
}
