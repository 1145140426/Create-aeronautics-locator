package com.example.aerolocator.client;

import com.example.aerolocator.LocatorAngles;
import com.example.aerolocator.LocatorData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 指针角度属性（{@code aerolocator:angle}）。
 *
 * <p><b>直接复用原版 {@link CompassItemPropertyFunction}</b>：把「目标坐标」通过它的
 * {@code CompassTarget} 回调喂进去，于是转向方向、角速度、摆动、以及**展示框里**
 * （原版会用 {@code stack.getEntityRepresentation()} 拿到展示框实体）的表现，
 * 全都和原版指南针逐字节一致，不再自己推导角度。
 *
 * <p>唯一需要自己处理的场景：物品待在**方块实体**里（导航台），此时
 * {@code getEntityRepresentation()} 为 null，原版会返回 0（指针冻住）。
 * 这里改成给「绝对方位」（画面正上方 = 正北），所以固定安装时指针也会真实指向目标方位。
 *
 * <p>未激活 → 0（模型对未激活不使用角度覆盖，画面上是恒指上方的暗红帧）；
 * 只有名字没坐标 / 跨维度 → 乱摆。
 */
public class LocatorAngle implements ClampedItemPropertyFunction {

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
            // 方块实体（导航台）里没有可参考的实体，用绝对方位：北 = 画面上方。
            // 导航台把物品是从另一侧（水平镜像）展示的，实测南北正常、东西相反，
            // 所以这里对东西做一次镜像：f -> (1 - f) mod 1。
            Player player = Minecraft.getInstance().player;
            double originX = player == null ? 0.0 : player.getX();
            double originZ = player == null ? 0.0 : player.getZ();
            float bearing = LocatorAngles.absolute(originX, originZ,
                    globalPos.pos().getX() + 0.5, globalPos.pos().getZ() + 0.5);
            return (1.0F - bearing) % 1.0F;
        }
        return this.vanilla.unclampedCall(stack, level, entity, seed);
    }
}
