package com.example.aerolocator.mixin;

import com.example.aerolocator.client.xaero.GetLocatorOption;
import com.example.aerolocator.client.xaero.XaeroIntegration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.GuiMap;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.mods.gui.Waypoint;
import xaero.map.mods.gui.WaypointReader;

import javax.annotation.Nullable;
import java.util.ArrayList;

/**
 * 把「获取定位（路径点名）」加进**路径点自己的右键子菜单**。
 *
 * <p>注入点与 XaeroPlus 一致：{@code WaypointReader#getRightClickOptions(Waypoint, IRightClickableElement)}
 * 的 {@code RETURN}。所以鼠标停在一个已知路径点上右键时，弹出的就是这个路径点的子菜单，
 * 里面多出一行用**该路径点名字**命名的「获取定位（名字）」，拿到的定位物品也就叫这个名字。
 */
@Mixin(WaypointReader.class)
public abstract class WaypointReaderMixin {

    @Inject(
            method = "getRightClickOptions(Lxaero/map/mods/gui/Waypoint;Lxaero/map/gui/IRightClickableElement;)Ljava/util/ArrayList;",
            at = @At("RETURN"), require = 0)
    private void aerolocator$addWaypointLocatorOption(Waypoint waypoint, IRightClickableElement parent,
                                                     CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        try {
            ArrayList<RightClickOption> options = cir.getReturnValue();
            if (options == null || waypoint == null) {
                return;
            }
            String name = waypoint.getName();
            if (name == null || name.isBlank()) {
                return;
            }
            ResourceKey<Level> dimension = dimensionOf(parent);
            if (dimension == null) {
                return;
            }
            options.add(new GetLocatorOption(options.size(), parent, dimension.location(),
                    new net.minecraft.core.BlockPos(waypoint.getX(), waypoint.getY(), waypoint.getZ()), name));
        } catch (Throwable ignored) {
            // 绝不打断 Xaero 的菜单构建
        }
    }

    @Nullable
    private static ResourceKey<Level> dimensionOf(@Nullable IRightClickableElement parent) {
        Minecraft minecraft = Minecraft.getInstance();
        if (parent instanceof GuiMap map) {
            ResourceKey<Level> dimension = XaeroIntegration.currentMapDimension(map);
            if (dimension != null) {
                return dimension;
            }
        }
        return minecraft.level == null ? null : minecraft.level.dimension();
    }

}
