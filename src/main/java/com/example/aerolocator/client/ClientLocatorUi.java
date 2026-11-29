package com.example.aerolocator.client;

import com.example.aerolocator.LocatorData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** 打开「定位器编辑」界面（客户端）。 */
public final class ClientLocatorUi {

    private ClientLocatorUi() {
    }

    public static void open(InteractionHand hand, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        String name = LocatorData.rawName(stack);
        Optional<GlobalPos> target = LocatorData.target(stack);
        String x = target.map(pos -> String.valueOf(pos.pos().getX())).orElse("");
        String z = target.map(pos -> String.valueOf(pos.pos().getZ())).orElse("");
        minecraft.setScreen(new LocatorEditScreen(hand, name == null ? "" : name, x, z,
                target.map(pos -> pos.dimension().location()).orElse(null),
                LocatorData.color(stack)));
    }
}
