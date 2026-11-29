package com.example.aerolocator;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 命令入口：
 * <ul>
 *   <li>{@code /aerolocator give <玩家> <坐标> [名字]} —— 没有 Xaero 时的兜底「获取定位」；</li>
 *   <li>{@code /aerolocator selftest} —— 自检（组件、命名、维度、跨维度判定）；</li>
 *   <li>{@code /aerolocator probe} —— 打印机械动力：航空学软兼容的探测结果。</li>
 * </ul>
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID)
public final class ModCommands {

    private ModCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("aerolocator")
                .then(Commands.literal("give")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(ctx -> give(ctx, null))
                                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                                .executes(ctx -> give(ctx, StringArgumentType.getString(ctx, "name")))))))
                .then(Commands.literal("selftest")
                        .executes(ModCommands::selftest))
                .then(Commands.literal("navcheck")
                        .executes(ModCommands::navcheck))
                .then(Commands.literal("probe")
                        .requires(source -> source.hasPermission(2))
                        .executes(ModCommands::probe))
                .then(Commands.literal("compat")
                        .executes(ModCommands::compat)));
    }

    private static int give(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        Vec3 vec = Vec3Argument.getVec3(ctx, "pos");
        BlockPos pos = BlockPos.containing(vec);
        List<String> given = new ArrayList<>();
        for (ServerPlayer player : EntityArgument.getPlayers(ctx, "targets")) {
            ItemStack stack = LocatorData.create(level.dimension(), pos, name, "COMMAND");
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            player.displayClientMessage(Component.translatable("message.aerolocator.received",
                    stack.getHoverName()), true);
            given.add(player.getGameProfile().getName());
        }
        source.sendSuccess(() -> Component.translatable("commands.aerolocator.give.success",
                given.size(), pos.getX(), pos.getY(), pos.getZ(), level.dimension().location().toString()), true);
        return given.size();
    }

    // ------------------------------------------------------------------ selftest

    private static int selftest(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        Reporter reporter = new Reporter(source);

        ServerLevel level = source.getLevel();
        BlockPos pos = new BlockPos(123, 64, -45);
        ItemStack named = LocatorData.create(level.dimension(), pos, "测试点", "SELFTEST");

        reporter.check("factory.target",
                LocatorData.target(named)
                        .map(gp -> gp.pos().equals(pos) && gp.dimension().equals(level.dimension()))
                        .orElse(false));
        reporter.check("factory.custom_name", "测试点".equals(named.getHoverName().getString()));
        reporter.check("factory.data_name", "测试点".equals(LocatorData.rawName(named)));
        reporter.check("factory.source", "SELFTEST".equals(LocatorData.source(named)));
        reporter.check("factory.lodestone_tracker", named.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER));
        reporter.check("factory.not_tracked", Optional.ofNullable(
                        named.get(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER))
                .map(tracker -> !tracker.tracked()).orElse(false));

        ItemStack temporary = LocatorData.create(level.dimension(), BlockPos.ZERO, null, "SELFTEST");
        reporter.check("factory.temporary_name_non_empty", !temporary.getHoverName().getString().isBlank());
        reporter.check("factory.temporary_raw_name_empty", LocatorData.rawName(temporary) == null);

        GlobalPos target = LocatorData.target(named).orElseThrow();
        reporter.check("dimension.same", LocatorData.isSameDimension(target, level.dimension()));
        reporter.check("dimension.cross", !LocatorData.isSameDimension(target, Level.NETHER));

        double distance = LocatorData.distance(target, 100.5, 64.5, -45.5);
        reporter.check("distance", Math.abs(distance - 23.0) < 0.01);

        reporter.check("component.stack_size_1", named.getMaxStackSize() == 1);

        // 两态：未激活可堆叠 64；激活后 1；只有名字 → 激活但无坐标；清空 → 回到未激活
        ItemStack inactive = LocatorData.inactive();
        reporter.check("state.inactive_not_active", !LocatorData.isActive(inactive));
        reporter.check("state.inactive_stack_64", inactive.getMaxStackSize() == 64);
        reporter.check("state.inactive_no_tracker", LocatorData.target(inactive).isEmpty());

        ItemStack activated = LocatorData.activate(new ItemStack(Aerolocator.LOCATOR.get()),
                level.dimension(), pos, "激活点", "SELFTEST");
        reporter.check("state.activated", LocatorData.isActive(activated));
        reporter.check("state.activated_stack_1", activated.getMaxStackSize() == 1);
        reporter.check("state.activated_target", LocatorData.target(activated)
                .map(gp -> gp.pos().equals(pos)).orElse(false));

        ItemStack nameOnly = LocatorData.activateNameOnly(LocatorData.inactive(), "只有名字", level.dimension());
        reporter.check("state.name_only_active", LocatorData.isActive(nameOnly));
        reporter.check("state.name_only_no_target", LocatorData.target(nameOnly).isEmpty());
        reporter.check("state.name_only_name", "只有名字".equals(nameOnly.getHoverName().getString()));

        ItemStack cleared = activated.copy();
        LocatorData.clear(cleared);
        reporter.check("state.cleared_inactive", !LocatorData.isActive(cleared));
        reporter.check("state.cleared_stack_64", cleared.getMaxStackSize() == 64);
        reporter.check("state.cleared_no_tracker", LocatorData.target(cleared).isEmpty());
        reporter.check("state.cleared_default_name",
                !"激活点".equals(cleared.getHoverName().getString()));

        reporter.check("stack.copy_keeps_state", LocatorData.isActive(named.copy()));

        for (String line : com.example.aerolocator.compat.SimulatedIntegration.describe().lines().toList()) {
            reporter.info(line);
        }

        reporter.summary();
        return reporter.passed;
    }

    private static int probe(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("== aerolocator probe ==").withStyle(ChatFormatting.AQUA), false);
        source.sendSuccess(() -> Component.literal("  " + com.example.aerolocator.compat.SimulatedIntegration.describe()), false);
        Optional<GlobalPos> example = LocatorData.target(
                LocatorData.create(source.getLevel().dimension(), BlockPos.ZERO, null, "PROBE"));
        source.sendSuccess(() -> Component.literal("  sample target = " + example), false);
        return 1;
    }

    /**
     * 真机自检：扫描玩家周围的导航台，打印它拿到的目标类型与算出来的坐标。
     * 这是验证「放上导航台就会指向目标」的最直接证据。
     */
    private static int navcheck(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!com.example.aerolocator.compat.SimulatedIntegration.isAvailable()) {
            player.displayClientMessage(Component.translatable("aerolocator.navcheck.no_simulated")
                    .withStyle(ChatFormatting.RED), false);
            return 0;
        }
        for (String line : com.example.aerolocator.compat.SimulatedIntegration.navReport(player)) {
            player.displayClientMessage(Component.literal(line), false);
        }
        return 1;
    }

    /** 小工具：把每条检查打成 PASS/FAIL，最后给一行汇总。 */
    private static final class Reporter {
        private final CommandSourceStack source;
        private final List<String> failures = new ArrayList<>();
        private int passed;

        private Reporter(CommandSourceStack source) {
            this.source = source;
        }

        private void check(String name, boolean ok) {
            if (ok) {
                passed++;
                Aerolocator.LOGGER.info("[selftest] PASS {}", name);
            } else {
                failures.add(name);
                Aerolocator.LOGGER.error("[selftest] FAIL {}", name);
            }
            source.sendSuccess(() -> Component.translatable(
                            ok ? "aerolocator.selftest.pass" : "aerolocator.selftest.fail", name)
                    .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED), false);
        }

        private void info(String line) {
            source.sendSuccess(() -> Component.literal("  " + line).withStyle(ChatFormatting.GRAY), false);
        }

        private void summary() {
            int failed = failures.size();
            source.sendSuccess(() -> Component.translatable("aerolocator.selftest.summary", passed, failed)
                    .withStyle(failed == 0 ? ChatFormatting.GREEN : ChatFormatting.RED), false);
            Aerolocator.LOGGER.info("[selftest] summary: {} passed, {} failed {}", passed, failed, failures);
        }
    }

    /** 打印兼容性报告：各前置是否安装、版本号、对接层是否真的启用。 */
    private static int compat(CommandContext<CommandSourceStack> ctx) {
        for (String line : com.example.aerolocator.compat.CompatReport.lines()) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
            Aerolocator.LOGGER.info(line);
        }
        return 1;
    }
}