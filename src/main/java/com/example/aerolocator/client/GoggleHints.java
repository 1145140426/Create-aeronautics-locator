package com.example.aerolocator.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * 工程师护目镜提示的判定（只含不依赖航空学的部分）。
 *
 * <p>真正的导航台判定放在 {@link NavTableHints}，只有在装了机械动力：航空学时才会被加载，
 * 这样没装该模组的整合包也不会 NoClassDefFoundError。
 */
public final class GoggleHints {
    public static final String GOGGLES_ITEM = "create:goggles";

    private GoggleHints() {
    }

    /** 是否戴着机械动力的工程师护目镜。 */
    public static boolean wearingGoggles(Player player) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.isEmpty()) {
            return false;
        }
        return BuiltInRegistries.ITEM.getKey(helmet.getItem()).toString().equals(GOGGLES_ITEM);
    }

    public static boolean simulatedLoaded() {
        return ModList.get() != null && ModList.get().isLoaded("simulated");
    }
}
