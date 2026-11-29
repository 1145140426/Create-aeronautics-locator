package com.example.aerolocator;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端 UI 的延迟加载桥：{@link LocatorItem#use} 在服务端也会执行，
 * 所以这里用「单独一个类 + 只在客户端分支调用」的方式，保证专用服务器不会加载客户端类。
 */
public final class ClientBridge {

    private ClientBridge() {
    }

    public static void openLocatorUi(InteractionHand hand, ItemStack stack) {
        com.example.aerolocator.client.ClientLocatorUi.open(hand, stack);
    }
}
