package com.example.aerolocator.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * 物品提示里需要客户端信息的判断（Shift 状态、当前维度）。
 *
 * <p>只有 {@code FMLEnvironment.dist.isClient()} 为真时才会调用到本类，
 * 这样专用服务器加载 {@code LocatorItem} 时不会去解析客户端类。
 */
public final class TooltipClientInfo {

    private TooltipClientInfo() {
    }

    /** 玩家是否按住 Shift。 */
    public static boolean holdingShift() {
        return Screen.hasShiftDown();
    }

    /** 给定维度是否与玩家当前所处维度不同（本地没有世界时返回 false）。 */
    public static boolean differsFromCurrentDimension(ResourceKey<Level> dimension) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && !dimension.equals(minecraft.level.dimension());
    }
}
