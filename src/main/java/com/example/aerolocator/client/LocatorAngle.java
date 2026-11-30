package com.example.aerolocator.client;

import com.example.aerolocator.LocatorData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 指针角度属性（{@code aerolocator:angle}）。
 *
 * <p><b>手持 / 展示框</b>：直接复用原版 {@link CompassItemPropertyFunction}，
 * 把目标坐标通过它的 {@code CompassTarget} 回调喂进去，转向、摆动、展示框表现都与原版指南针一致。
 *
 * <p><b>导航台</b>：物品被放在方块实体里，此时 {@code getEntityRepresentation()} 为 null，
 * 原版会返回 0。1.1.0 起这里**固定返回「指针朝上」那一帧**（0.5 = 第 16 帧），
 * 因为这个物品被登记进了 Simulated 的物品标签 {@code simulated:rotate_with_nav_arrow}
 * —— 导航台渲染时会**把整个物品绕 Z 轴旋转到目标方位**（就像表盘上的指针），
 * 于是「贴图上指针朝上 + 整体被转动」＝ 指针正确指向目标。
 *
 * <p>这样做的好处：物品的旋转由导航台在**它自己的局部坐标系**里完成，
 * 所以飞船/方块实体整体旋转或移动后依然正确；我们不再自己猜方位、也不用管东西镜像。
 */
public class LocatorAngle implements ClampedItemPropertyFunction {

    /**
     * 导航台上使用的基准角度。
     *
     * <p>模型映射是 {@code 帧号 = (16 + 角度×32) % 32}，所以：
     * <ul>
     *   <li>{@code 0.0} → {@code locator_active_16}（贴图指针朝上）</li>
     *   <li>{@code 0.5} → {@code locator_active_00}（贴图指针朝下）← 1.1.0 误用了这个，导致反向 180°</li>
     * </ul>
     * 1.1.1 起改用 0.0，让贴图指针朝上，再由导航台把它转到目标方位。
     */
    private static final float NEEDLE_BASE = 0.0F;

    /** 原版指南针的角度计算器，目标位置来自我们物品上的 lodestone_tracker。 */
    private final CompassItemPropertyFunction vanilla =
            new CompassItemPropertyFunction((level, stack, entity) -> LocatorData.target(stack).orElse(null));

    @Override
    public float unclampedCall(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
        Optional<GlobalPos> target = LocatorData.target(stack);
        if (target.isEmpty()) {
            return LocatorData.isActive(stack) ? (float) Math.random() : 0.0F;
        }
        if (level == null) {
            return 0.0F;
        }
        GlobalPos globalPos = target.get();
        if (!globalPos.dimension().equals(level.dimension())) {
            return (float) Math.random();
        }

        Entity resolved = entity != null ? entity : stack.getEntityRepresentation();
        if (resolved == null) {
            // 方块实体（导航台）：贴图指针朝上（0.0 → active_16），朝向交给导航台旋转整个物品
            return NEEDLE_BASE;
        }
        return this.vanilla.unclampedCall(stack, level, entity, seed);
    }
}
