package com.example.aerolocator.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.Locale;
import java.util.Set;

/**
 * 工程师护目镜提示的判定（只含不依赖航空学的部分）。
 *
 * <p>真正的导航台判定放在 {@link NavTableHints}，只有在装了机械动力：航空学时才会被加载，
 * 这样没装该模组的整合包也不会 NoClassDefFoundError。
 *
 * <p><b>跨版本兼容</b>：护目镜的物品 id 在未来/过去版本里可能变化（例如注册名调整或加了别名），
 * 所以这里用「候选 id 集合 + 描述文本包含 goggle」三重判定，任一命中即认为戴着护目镜。
 */
public final class GoggleHints {

    /** 已知可能出现的护目镜物品 id（create:goggles 是 6.x 的实际值，其余为兼容兜底）。 */
    private static final Set<String> GOGGLES_IDS = Set.of(
            "create:goggles",
            "create:engineers_goggles",
            "create:engineer_goggles",
            "create:goggle_helmet"
    );

    private GoggleHints() {
    }

    /** 是否戴着机械动力的工程师护目镜。 */
    public static boolean wearingGoggles(Player player) {
        if (player == null) {
            return false;
        }
        ItemStack helmet;
        try {
            helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        } catch (Throwable t) {
            return false;
        }
        if (helmet == null || helmet.isEmpty()) {
            return false;
        }
        try {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(helmet.getItem());
            if (id != null && GOGGLES_IDS.contains(id.toString())) {
                return true;
            }
            // 兜底：某些版本把护目镜做成「名字里带 Goggles」的头盔
            String description = helmet.getDescriptionId().toLowerCase(Locale.ROOT);
            return description.contains("goggle");
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean simulatedLoaded() {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded("simulated");
    }
}
