package com.example.aerolocator;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * 定位器物品本体。
 *
 * <p>继承 {@link CompassItem}：它就是「一枚磁石指南针」，原版/其它模组都会按指南针语义看它，
 * 我们只是把 {@code lodestone_tracker} 写成任意坐标。
 *
 * <p>两种状态（详见 {@link LocatorData}）：
 * <ul>
 *   <li>未激活：堆叠 64，指针暗红且恒指向上；</li>
 *   <li>已激活：堆叠 1，指针亮红并指向目标；只有名字没坐标时乱指。</li>
 * </ul>
 *
 * <p>右键：不按 Shift 打开坐标/名字编辑 UI；按住 Shift 直接清空回未激活状态。
 */
public class LocatorItem extends CompassItem {
    /**
     * 提示文字配色，直接取自机械动力的调色板
     * {@code net.createmod.catnip.lang.FontHelper$Palette.STANDARD_CREATE}：
     * <pre>
     *   new Palette(styleFromColor(0xC9974C), styleFromColor(0xF1DD79))
     *   → primary = #C9974C（暗金，正文/行为行）
     *   → highlight = #F1DD79（浅金，关键词高亮）
     * </pre>
     * 条件行用机械动力惯用的灰，Shift 提示用更暗的灰。
     */
    private static final Style DESC_STYLE = Style.EMPTY.withColor(0xC9974C);
    private static final Style KEY_STYLE = Style.EMPTY.withColor(0xF1DD79);
    private static final Style CONDITION_STYLE = Style.EMPTY.withColor(0xA8A8A8);
    private static final Style HINT_STYLE = Style.EMPTY.withColor(0x808080);

    public LocatorItem(Item.Properties properties) {
        super(properties);
    }

    /** 未激活可堆叠 64，激活后不可堆叠（NeoForge 的按物品实例决定堆叠上限）。 */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        return LocatorData.isActive(stack) ? 1 : 64;
    }

    /**
     * 关掉「附魔光效」。
     *
     * <p>原版 {@link CompassItem#isFoil} 只要物品带 {@code minecraft:lodestone_tracker} 就返回 true
     * （磁石指南针因此自带光效）。我们的定位器激活后必然带这个组件，于是激活态会一直闪附魔光 ——
     * 这里只保留**真正被附魔**时的光效，其余情况一律不发光。
     */
    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.isEnchanted();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (!LocatorData.isActive(stack)) {
                return InteractionResultHolder.pass(stack);
            }
            if (!level.isClientSide) {
                LocatorData.clear(stack);
                player.displayClientMessage(Component.translatable("message.aerolocator.cleared"), true);
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                    serverPlayer.inventoryMenu.broadcastChanges();
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        if (level.isClientSide) {
            ClientBridge.openLocatorUi(hand, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        Optional<GlobalPos> target = LocatorData.target(stack);
        boolean active = LocatorData.isActive(stack);
        boolean shift = isClient() && com.example.aerolocator.client.TooltipClientInfo.holdingShift();

        // 状态提示永远显示（未激活 / 无效 / 跨维度），这是玩家最需要的信息
        if (target.isEmpty()) {
            if (active) {
                tooltip.add(Component.translatable("tooltip.aerolocator.name_only").withStyle(ChatFormatting.DARK_RED));
            } else {
                tooltip.add(Component.translatable("tooltip.aerolocator.inactive_hint").withStyle(ChatFormatting.GRAY));
            }
        } else {
            GlobalPos globalPos = target.get();
            boolean otherDimension = isClient()
                    && com.example.aerolocator.client.TooltipClientInfo.differsFromCurrentDimension(globalPos.dimension());
            tooltip.add(Component.translatable("tooltip.aerolocator.target",
                            globalPos.pos().getX(), globalPos.pos().getY(), globalPos.pos().getZ())
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.aerolocator.dimension",
                            LocatorData.dimensionName(globalPos.dimension()))
                    .withStyle(ChatFormatting.DARK_GRAY));
            if (otherDimension) {
                tooltip.add(Component.translatable("tooltip.aerolocator.cross_dimension")
                        .withStyle(ChatFormatting.DARK_RED));
            }
        }

        // 机械动力风格的「按住 Shift 查看概要」
        if (!shift) {
            tooltip.add(Component.translatable("aerolocator.tooltip.hold_summary",
                            Component.literal("[Shift]").withStyle(KEY_STYLE))
                    .withStyle(HINT_STYLE));
            return;
        }

        tooltip.add(Component.empty());
        // 概要：只有「导航台」是亮黄，其余暗黄
        tooltip.add(Component.translatable("aerolocator.tooltip.summary",
                        Component.translatable("aerolocator.tooltip.summary.navtable").withStyle(KEY_STYLE))
                .withStyle(DESC_STYLE));
        tooltip.add(Component.empty());

        // 右键时 → 打开编辑界面（"编辑" 亮黄）
        tooltip.add(Component.translatable("aerolocator.tooltip.condition.right_click").withStyle(CONDITION_STYLE));
        tooltip.add(behaviour("aerolocator.tooltip.behaviour.right_click", "aerolocator.tooltip.behaviour.right_click.edit"));

        // 按住 Shift+右键时 → 清空已保存的坐标或名字（"清空" 亮黄）
        tooltip.add(Component.translatable("aerolocator.tooltip.condition.shift_right_click").withStyle(CONDITION_STYLE));
        tooltip.add(behaviour("aerolocator.tooltip.behaviour.shift_right_click",
                "aerolocator.tooltip.behaviour.shift_right_click.clear"));
    }

    /** 仅客户端才去碰客户端类（专用服务器加载本类时也能安全通过）。 */
    private static boolean isClient() {
        return net.neoforged.fml.loading.FMLEnvironment.dist.isClient();
    }

    /** 机械动力风格的行为行：前置两个空格缩进，整行暗黄，关键词亮黄。 */
    private static Component behaviour(String lineKey, String highlightKey) {
        return Component.literal("  ")
                .append(Component.translatable(lineKey,
                        Component.translatable(highlightKey).withStyle(KEY_STYLE))
                        .withStyle(DESC_STYLE));
    }
}
