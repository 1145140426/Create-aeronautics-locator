package com.example.aerolocator;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * 航空定位器（Aeronautics Locator）
 *
 * <p>把 Xaero 大地图/路径点上「取到的坐标」做成一件物品，放到机械动力：航空学的导航台上，
 * 导航台就指向那个坐标。物品本身是一枚「磁石指南针语义」的定位器：
 * {@code minecraft:lodestone_tracker} 里存坐标 + 维度，因此指针动画、导航台解析都是原生行为。
 */
@Mod(Aerolocator.MOD_ID)
public class Aerolocator {
    public static final String MOD_ID = "aerolocator";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    /**
     * 唯一物品：定位器。
     *
     * <p>基础栈大小 64（未激活可整组堆叠）；激活后由
     * {@link LocatorItem#getMaxStackSize(net.minecraft.world.item.ItemStack)} 限制为 1，
     * 并且每枚激活物品都带随机 UUID，所以即使坐标名字完全相同也不会被合并。
     */
    public static final DeferredItem<LocatorItem> LOCATOR =
            ITEMS.registerItem("locator", LocatorItem::new, new Item.Properties().stacksTo(64));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register("locators",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.aerolocator"))
                    .icon(() -> LocatorData.create(net.minecraft.world.level.Level.OVERWORLD,
                            net.minecraft.core.BlockPos.ZERO, null, "ICON"))
                    .displayItems((params, output) -> {
                        // 未激活（整组）
                        output.accept(LocatorData.inactive());
                        // 已激活：临时定位 / 只有名字 / 具名示例
                        output.accept(LocatorData.create(net.minecraft.world.level.Level.OVERWORLD,
                                net.minecraft.core.BlockPos.ZERO, null, "CREATIVE"));
                        output.accept(LocatorData.activateNameOnly(LocatorData.inactive(), "未定坐标", net.minecraft.world.level.Level.OVERWORLD));
                        output.accept(LocatorData.create(net.minecraft.world.level.Level.OVERWORLD,
                                net.minecraft.core.BlockPos.ZERO, "示例定位", "CREATIVE"));
                    })
                    .build());

    public Aerolocator(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        CREATIVE_TABS.register(modBus);
        if (com.example.aerolocator.compat.SimulatedIntegration.isAvailable()) {
            com.example.aerolocator.compat.SimulatedIntegration.init(modBus);
        }
        LOGGER.info("[{}] 航空定位器加载完成", MOD_ID);
    }
}
