package com.example.aerolocator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * 定位器的数据层：两态（未激活 / 已激活）+ 坐标 + 名字。
 *
 * <ul>
 *   <li><b>未激活</b>：没有 {@code lodestone_tracker}、也没有自定义名，可堆叠 64，
 *       指针恒指向正上方（暗红）。</li>
 *   <li><b>已激活</b>：有坐标或名字（任意一个即算激活），不可堆叠，指针指向目标（亮红）；
 *       只有名字没有坐标时指针乱指；只有坐标没有名字叫「临时定位器」。</li>
 * </ul>
 *
 * 每个激活的物品还带一个随机 UUID，保证两枚即便坐标名字都相同的定位器也不会被合并。
 */
public final class LocatorData {
    public static final String KEY_NAME = "LocatorName";
    public static final String KEY_DIMENSION = "LocatorDimension";
    public static final String KEY_SOURCE = "LocatorSource";
    public static final String KEY_UID = "LocatorUid";
    public static final String KEY_COLOR = "LocatorColor";
    public static final int MAX_NAME_LENGTH = 64;

    private LocatorData() {
    }

    /** 「临时定位器」的翻译键（只给坐标、没给名字时使用）。 */
    public static Component temporaryName() {
        return Component.translatable("item.aerolocator.locator.temporary")
                .withStyle(Style.EMPTY.withItalic(false));
    }

    /** 一枚未激活的定位器。 */
    public static ItemStack inactive() {
        return new ItemStack(Aerolocator.LOCATOR.get());
    }

    /** 是否已激活：有坐标或有名字。 */
    public static boolean isActive(ItemStack stack) {
        return target(stack).isPresent() || rawName(stack) != null;
    }

    /** 造一枚**已激活**的定位器（地图 / 路径点 / 命令都走这里）。 */
    public static ItemStack create(ResourceKey<Level> dimension, BlockPos pos, @Nullable String name) {
        return create(dimension, pos, name, "COMMAND");
    }

    public static ItemStack create(ResourceKey<Level> dimension, BlockPos pos, @Nullable String name, String source) {
        return activate(new ItemStack(Aerolocator.LOCATOR.get()), dimension, pos, name, source);
    }

    /** 把物品就地激活（数量会归一到 1），返回同一个 stack。 */
    public static ItemStack activate(ItemStack stack, ResourceKey<Level> dimension, @Nullable BlockPos pos,
                                     @Nullable String name, String source) {
        stack.setCount(1);
        String trimmed = trim(name);
        CompoundTag data = new CompoundTag();
        data.putString(KEY_NAME, trimmed == null ? "" : trimmed);
        data.putString(KEY_DIMENSION, dimension.location().toString());
        data.putString(KEY_SOURCE, source);
        data.putUUID(KEY_UID, UUID.randomUUID());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));

        if (pos != null) {
            stack.set(DataComponents.LODESTONE_TRACKER,
                    new LodestoneTracker(Optional.of(GlobalPos.of(dimension, pos.immutable())), false));
        } else {
            stack.remove(DataComponents.LODESTONE_TRACKER);
        }
        stack.set(DataComponents.CUSTOM_NAME, trimmed == null ? temporaryName() : literal(trimmed));

        SimulatedIntegrationBridge.decorate(stack);
        return stack;
    }

    /** 只给名字、不给坐标（此时指针乱指）。 */
    public static ItemStack activateNameOnly(ItemStack stack, String name, ResourceKey<Level> dimension) {
        String trimmed = trim(name);
        if (trimmed == null) {
            return stack;
        }
        stack.setCount(1);
        CompoundTag data = new CompoundTag();
        data.putString(KEY_NAME, trimmed);
        data.putString(KEY_DIMENSION, dimension.location().toString());
        data.putString(KEY_SOURCE, "UI");
        data.putUUID(KEY_UID, UUID.randomUUID());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        stack.remove(DataComponents.LODESTONE_TRACKER);
        stack.set(DataComponents.CUSTOM_NAME, literal(trimmed));
        SimulatedIntegrationBridge.decorate(stack);
        return stack;
    }

    /** 回到未激活状态（清空坐标、名字与自建数据）。 */
    public static void clear(ItemStack stack) {
        stack.remove(DataComponents.LODESTONE_TRACKER);
        stack.remove(DataComponents.CUSTOM_NAME);
        stack.remove(DataComponents.CUSTOM_DATA);
        SimulatedIntegrationBridge.clear(stack);
        if (stack.getCount() > 64) {
            stack.setCount(64);
        }
    }

    public static Optional<GlobalPos> target(ItemStack stack) {
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        return tracker == null ? Optional.empty() : tracker.target();
    }

    @Nullable
    public static String rawName(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        String name = data.copyTag().getString(KEY_NAME);
        return name.isEmpty() ? null : name;
    }

    /** 路径点颜色（ARGB 的 RGB 部分）；没有记录过就是 null。 */
    @Nullable
    public static Integer color(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        CompoundTag tag = data.copyTag();
        return tag.contains(KEY_COLOR) ? tag.getInt(KEY_COLOR) : null;
    }

    /** 目标维度（若已绑定坐标）。 */
    @Nullable
    public static ResourceKey<Level> targetDimension(ItemStack stack) {
        return target(stack).map(GlobalPos::dimension).orElse(null);
    }

    public static String source(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString(KEY_SOURCE);
    }

    public static boolean isSameDimension(GlobalPos target, ResourceKey<Level> dimension) {
        return target.dimension().equals(dimension);
    }

    public static Component dimensionName(ResourceKey<Level> dimension) {
        ResourceLocation id = dimension.location();
        return Component.translatable("dimension." + id.getNamespace() + "." + id.getPath());
    }

    public static double distance(GlobalPos target, double x, double y, double z) {
        BlockPos pos = target.pos();
        double dx = pos.getX() + 0.5 - x;
        double dy = pos.getY() + 0.5 - y;
        double dz = pos.getZ() + 0.5 - z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static Component literal(String text) {
        return Component.literal(text).withStyle(Style.EMPTY.withItalic(false));
    }

    @Nullable
    private static String trim(@Nullable String name) {
        if (name == null) {
            return null;
        }
        String s = name.trim();
        if (s.isEmpty()) {
            return null;
        }
        return s.length() > MAX_NAME_LENGTH ? s.substring(0, MAX_NAME_LENGTH) : s;
    }
}
