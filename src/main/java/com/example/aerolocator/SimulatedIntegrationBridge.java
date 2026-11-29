package com.example.aerolocator;

import com.example.aerolocator.compat.SimulatedIntegration;
import net.minecraft.world.item.ItemStack;

/**
 * 让 {@link LocatorData} 在没装「机械动力：航空学」时也能安全调用对接层。
 *
 * <p>{@link SimulatedIntegration} 本身引用了对方模组的类，所以这里先判 {@code ModList}，
 * 再决定是否碰它 —— JVM 延迟解析，没装航空学时那个类不会被加载。
 */
final class SimulatedIntegrationBridge {

    private SimulatedIntegrationBridge() {
    }

    static boolean available() {
        return SimulatedIntegration.isAvailable();
    }

    static void decorate(ItemStack stack) {
        if (SimulatedIntegration.isAvailable()) {
            SimulatedIntegration.decorate(stack);
        }
    }

    static void clear(ItemStack stack) {
        if (SimulatedIntegration.isAvailable()) {
            SimulatedIntegration.clear(stack);
        }
    }
}
