package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.LocatorData;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * 客户端初始化：
 * <ul>
 *   <li>{@code aerolocator:angle} —— 指南针指针角度（激活后指向目标）；</li>
 *   <li>{@code aerolocator:active} —— 0/1，用来在「未激活（暗红指针恒指上）」与
 *       「激活（亮红指针随目标转动）」两套模型之间切换。</li>
 * </ul>
 *
 * <p><b>Xaero 是可选依赖</b>：这里只用 {@link ModList} 判断装没装，
 * 不引用任何 Xaero 类；没装时所有联动（地图右键菜单、路径点界面按钮）自动缺席，
 * 而右键编辑界面、指针、导航台对接等功能全部照常可用。
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID, value = Dist.CLIENT)
public final class AerolocatorClient {

    private AerolocatorClient() {
    }

    private static boolean xaeroLoaded() {
        ModList modList = ModList.get();
        return modList != null && (modList.isLoaded("xaeroworldmap") || modList.isLoaded("xaerominimap"));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(
                    Aerolocator.LOCATOR.get(),
                    ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "angle"),
                    new LocatorAngle());
            ItemProperties.register(
                    Aerolocator.LOCATOR.get(),
                    ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "active"),
                    (stack, level, entity, seed) -> LocatorData.isActive(stack) ? 1.0F : 0.0F);
        });

        boolean xaero = xaeroLoaded();
        Aerolocator.LOGGER.info("[{}] 客户端初始化完成，Xaero 世界地图 = {}",
                Aerolocator.MOD_ID, xaero ? "已安装" : "未安装（仅基础功能）");

        if (xaero) {
            // 预加载两个注入目标类（不初始化）：让 Mixin 立刻织入，
            // debug.log 里就会出现 "Mixing GuiMapMixin / GuiWaypointsMixin ... into ..."，
            // 这样不打开地图也能确认联动生效。
            for (String target : new String[]{"xaero.map.gui.GuiMap", "xaero.common.gui.GuiWaypoints"}) {
                try {
                    Class.forName(target, false, AerolocatorClient.class.getClassLoader());
                } catch (Throwable t) {
                    Aerolocator.LOGGER.warn("[{}] 预加载 Xaero 目标类失败：{} ({})",
                            Aerolocator.MOD_ID, target, t.toString());
                }
            }
            Aerolocator.LOGGER.info("[{}] Xaero 联动已启用（地图右键菜单 / 路径点界面按钮）", Aerolocator.MOD_ID);
        }
    }
}
