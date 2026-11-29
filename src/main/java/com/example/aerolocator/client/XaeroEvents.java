package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端诊断命令 {@code /aerolocator-xaero-probe}。
 *
 * <p><b>本类不引用任何 Xaero 类</b>；装了 Xaero 才把地图现场的细节交给
 * {@code client.xaero.XaeroCompat} 收集，没装时只报告「未安装」。
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID, value = Dist.CLIENT)
public final class XaeroEvents {

    private XaeroEvents() {
    }

    private static boolean xaeroLoaded() {
        ModList modList = ModList.get();
        return modList != null && (modList.isLoaded("xaeroworldmap") || modList.isLoaded("xaerominimap"));
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("aerolocator-xaero-probe")
                .executes(context -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    Screen screen = minecraft.screen;
                    List<String> lines = new ArrayList<>();
                    lines.add("xaeroLoaded=" + xaeroLoaded()
                            + " screen=" + (screen == null ? "null" : screen.getClass().getName()));

                    if (screen != null
                            && screen.getClass().getName().toLowerCase(java.util.Locale.ROOT).contains("waypoint")) {
                        var button = WaypointLocatorButton.buttonFor(screen);
                        lines.add("路径点界面: button=" + (button == null ? "未挂上" : ("active=" + button.active)));
                        lines.add("  selectedWaypoint=" + LocatorClientTools.selectedWaypoint(screen));
                        lines.add("  canGetLocator=" + LocatorClientTools.canGetLocator());
                    }

                    if (xaeroLoaded() && screen != null) {
                        com.example.aerolocator.client.xaero.XaeroCompat.appendMapDiagnostics(screen, lines);
                    }

                    for (String line : lines) {
                        Aerolocator.LOGGER.info("[xaero-probe] {}", line);
                        if (minecraft.player != null) {
                            minecraft.player.displayClientMessage(Component.literal("[xaero-probe] " + line), false);
                        }
                    }
                    return 1;
                }));
    }
}
