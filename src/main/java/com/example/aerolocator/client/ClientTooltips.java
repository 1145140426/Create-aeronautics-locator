package com.example.aerolocator.client;

import com.example.aerolocator.Aerolocator;
import com.example.aerolocator.LocatorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Locale;
import java.util.Optional;

/** 客户端 tooltip 附加行：距离与跨维度警告（服务端 tooltip 不碰客户端类）。 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID, value = Dist.CLIENT)
public final class ClientTooltips {

    private ClientTooltips() {
    }

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof LocatorItem)) {
            return;
        }
        Optional<GlobalPos> target = com.example.aerolocator.LocatorData.target(stack);
        if (target.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null) {
            return;
        }
        GlobalPos globalPos = target.get();
        if (!globalPos.dimension().equals(level.dimension())) {
            event.getToolTip().add(Component.translatable("tooltip.aerolocator.cross_dimension")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        double distance = com.example.aerolocator.LocatorData.distance(
                globalPos, player.getX(), player.getY(), player.getZ());
        event.getToolTip().add(Component.translatable("tooltip.aerolocator.distance",
                String.format(Locale.ROOT, "%.1f", distance)).withStyle(ChatFormatting.GOLD));
    }
}
