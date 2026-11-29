package com.example.aerolocator.client.xaero;

import com.example.aerolocator.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import xaero.map.gui.GuiMap;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;

import javax.annotation.Nullable;

/**
 * 塞进 Xaero 右键菜单里的「获取定位」。
 *
 * <p>就是用 Xaero 自己的 {@link RightClickOption}，所以样式、悬停、键盘操作与原生条目完全一致。
 * 显示名走翻译键（{@code getDisplayName()} 内部是 {@code Component.translatable(name, args)}）：
 * 临时定位用 {@code aerolocator.right_click.get_locator}，
 * 路径点用 {@code aerolocator.right_click.get_locator.waypoint} 并把路径点名作为参数。
 */
public class GetLocatorOption extends RightClickOption {
    private final ResourceLocation dimension;
    private final BlockPos pos;
    @Nullable
    private final String waypointName;

    public GetLocatorOption(int index, IRightClickableElement parent,
                            ResourceLocation dimension, BlockPos pos, @Nullable String waypointName) {
        super(waypointName == null
                ? "aerolocator.right_click.get_locator"
                : "aerolocator.right_click.get_locator.waypoint", index, parent);
        this.dimension = dimension;
        this.pos = pos;
        this.waypointName = waypointName;
        if (waypointName != null) {
            setNameFormatArgs(waypointName);
        }
    }

    @Override
    public void onAction(Screen screen) {
        PacketDistributor.sendToServer(new Net.CreateLocatorPayload(this.dimension, this.pos, this.waypointName));
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable("message.aerolocator.requested",
                    this.waypointName == null
                            ? Component.translatable("item.aerolocator.locator.temporary")
                            : Component.literal(this.waypointName)), true);
        }
        if (screen instanceof GuiMap map) {
            map.closeRightClick();
        }
    }
}
