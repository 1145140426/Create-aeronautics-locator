package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import javax.annotation.Nullable;

/**
 * 戴着机械动力工程师护目镜看向「放着本模组定位器的导航台」时，在快捷栏上方显示红字提示：
 * <ul>
 *   <li>定位器绑定的维度与当前维度不同 → 「不能使用其他纬度的定位器」；</li>
 *   <li>定位器只有名字没有坐标 → 「这个定位器没有具体定位坐标！」。</li>
 * </ul>
 * 进入正确维度后提示自动消失，导航台也会恢复正常指向。
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID, value = Dist.CLIENT)
public final class LocatorGoggleHud {

    private static final double REACH = 6.0;

    private LocatorGoggleHud() {
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        if (!GoggleHints.wearingGoggles(player) || !GoggleHints.simulatedLoaded()) {
            return;
        }
        String hint = lookupHint(player, minecraft);
        if (hint == null) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        Component text = Component.literal(hint).withStyle(ChatFormatting.RED);
        int x = (graphics.guiWidth() - minecraft.font.width(text)) / 2;
        int y = graphics.guiHeight() - 46;
        graphics.drawString(minecraft.font, text, x, y, 0xFFFF5555, true);
    }

    @Nullable
    private static String lookupHint(Player player, Minecraft minecraft) {
        HitResult hit = player.pick(REACH, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || minecraft.level == null) {
            return null;
        }
        BlockEntity blockEntity = minecraft.level.getBlockEntity(blockHit.getBlockPos());
        if (blockEntity == null) {
            return null;
        }
        // NavTableHints 引用航空学的类，必须放在 simulatedLoaded() 判断之后调用
        return NavTableHints.hintFor(blockEntity);
    }
}
