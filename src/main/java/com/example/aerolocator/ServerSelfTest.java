package com.example.aerolocator;

import com.example.aerolocator.compat.SimulatedIntegration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 无头自检：专用服务器启动后，如果 game dir 里有 {@code aerolocator-selftest.flag}，
 * 就把「定位物品 → 导航台识别 → 目标坐标」整条链路真跑一遍，打印 PASS/FAIL 后关服。
 *
 * <p>这条路径不需要显卡、不需要探针，是 CI 里验证跨模组对接最实在的办法。
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID)
public final class ServerSelfTest {
    private static final String FLAG = "aerolocator-selftest.flag";

    private ServerSelfTest() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        Path flag = server.getServerDirectory().resolve(FLAG);
        if (!Files.exists(flag)) {
            return;
        }
        List<String> failures = new ArrayList<>();
        int passed = 0;
        try {
            ServerLevel level = server.overworld();
            BlockPos origin = level.getSharedSpawnPos();
            BlockPos target = origin.offset(37, 3, -21);

            // 1) 物品本体：坐标 / 维度 / 名字 / 组件
            ItemStack stack = LocatorData.create(level.dimension(), target, "测试点", "SELFTEST");
            passed += check(failures, "item.target", LocatorData.target(stack)
                    .map(gp -> gp.pos().equals(target) && gp.dimension().equals(level.dimension())).orElse(false));
            passed += check(failures, "item.name", "测试点".equals(stack.getHoverName().getString()));
            passed += check(failures, "item.stack_size", stack.getMaxStackSize() == 1);
            ItemStack temp = LocatorData.create(level.dimension(), target, null, "SELFTEST");
            passed += check(failures, "item.temporary_name", !temp.getHoverName().getString().isBlank());
            passed += check(failures, "item.registry", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                    .equals(Aerolocator.MOD_ID + ":locator"));

            // 1.5) 两态：未激活 / 激活 / 只有名字 / 清空
            ItemStack inactive = LocatorData.inactive();
            passed += check(failures, "state.inactive", !LocatorData.isActive(inactive)
                    && inactive.getMaxStackSize() == 64 && LocatorData.target(inactive).isEmpty());
            ItemStack activated = LocatorData.activate(new ItemStack(Aerolocator.LOCATOR.get()),
                    level.dimension(), target, "激活点", "SELFTEST");
            passed += check(failures, "state.activated", LocatorData.isActive(activated)
                    && activated.getMaxStackSize() == 1
                    && LocatorData.target(activated).map(gp -> gp.pos().equals(target)).orElse(false));
            ItemStack nameOnly = LocatorData.activateNameOnly(LocatorData.inactive(), "只有名字", level.dimension());
            passed += check(failures, "state.name_only", LocatorData.isActive(nameOnly)
                    && LocatorData.target(nameOnly).isEmpty()
                    && "只有名字".equals(nameOnly.getHoverName().getString()));
            ItemStack cleared = activated.copy();
            LocatorData.clear(cleared);
            passed += check(failures, "state.cleared", !LocatorData.isActive(cleared)
                    && cleared.getMaxStackSize() == 64
                    && LocatorData.target(cleared).isEmpty());

            // 1.6) 附魔光效：激活后带 lodestone_tracker 也不能发光（原版 CompassItem 会发光）
            passed += check(failures, "glint.activated_no_foil", !activated.hasFoil());
            passed += check(failures, "glint.inactive_no_foil", !inactive.hasFoil());
            passed += check(failures, "glint.name_only_no_foil", !nameOnly.hasFoil());

            // 1.6) 固定安装（导航台）用的绝对方位：画面上方 = 正北
            float absoluteEast = LocatorAngles.absolute(0.5, 0.5, 10.5, 0.5);
            passed += check(failures, "angle.absolute_east", Math.abs(absoluteEast - 0.25F) < 0.01F);
            float absoluteNorth = LocatorAngles.absolute(0.5, 0.5, 0.5, -10.0);
            passed += check(failures, "angle.absolute_north", Math.abs(absoluteNorth) < 0.01F);

            // 2) 机械动力：航空学导航台是否认这个物品
            if (SimulatedIntegration.isAvailable()) {
                ResourceLocation navTableId = ResourceLocation.fromNamespaceAndPath("simulated", "navigation_table");
                passed += check(failures, "simulated.nav_table_block_exists",
                        BuiltInRegistries.BLOCK.containsKey(navTableId));
                Block block = BuiltInRegistries.BLOCK.get(navTableId);
                BlockPos tablePos = origin.offset(2, 0, 0);
                level.setBlockAndUpdate(tablePos, block.defaultBlockState());
                if (level.getBlockEntity(tablePos) instanceof
                        dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity table) {
                    table.setHeldItem(stack);
                    passed += check(failures, "navtable.held_item", !table.getHeldItem().isEmpty());
                    Object navTarget = table.getNavTableItem();
                    passed += check(failures, "navtable.target_type_is_ours",
                            navTarget instanceof com.example.aerolocator.compat.LocatorNavigationTarget);
                    if (navTarget instanceof
                            dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget nt) {
                        Object vec = nt.getTarget(table, stack);
                        passed += check(failures, "navtable.resolved_target",
                                vec instanceof net.minecraft.world.phys.Vec3 v && v.equals(net.minecraft.world.phys.Vec3.atCenterOf(target)));
                        Aerolocator.LOGGER.info("[selftest] nav table resolved target = {}", vec);
                    }
                    // 跨维度：把物品改成下界坐标，导航台应该认为没有目标，且六个方向都没有红石信号
                    ItemStack crossDim = LocatorData.create(net.minecraft.world.level.Level.NETHER, target, "跨维度", "SELFTEST");
                    table.setHeldItem(crossDim);
                    if (table.getNavTableItem() instanceof
                            dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget nt) {
                        passed += check(failures, "navtable.cross_dimension_no_target",
                                nt.getTarget(table, crossDim) == null);
                    }
                    int crossStrength = 0;
                    for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                        crossStrength += Math.abs(table.getRedstoneStrength(direction));
                    }
                    passed += check(failures, "navtable.cross_dimension_no_redstone", crossStrength == 0);

                    // 只有名字（没有坐标）的定位器：导航台也不该有任何方向的红石输出
                    table.setHeldItem(nameOnly.copy());
                    int nameOnlyStrength = 0;
                    for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                        nameOnlyStrength += Math.abs(table.getRedstoneStrength(direction));
                    }
                    passed += check(failures, "navtable.name_only_no_redstone", nameOnlyStrength == 0);
                    if (table.getNavTableItem() instanceof
                            dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget nt) {
                        passed += check(failures, "navtable.name_only_no_target",
                                nt.getTarget(table, nameOnly.copy()) == null);
                    }
                    table.setHeldItem(ItemStack.EMPTY);
                } else {
                    failures.add("navtable.block_entity_missing");
                }
            } else {
                Aerolocator.LOGGER.warn("[selftest] simulated 不在场，跳过导航台链路");
            }
        } catch (Throwable t) {
            failures.add("exception: " + t);
            Aerolocator.LOGGER.error("[selftest] 自检崩溃", t);
        }

        Aerolocator.LOGGER.info("[selftest] RESULT passed={} failed={} {}", passed, failures.size(), failures);
        System.out.println("[selftest] RESULT passed=" + passed + " failed=" + failures.size() + " " + failures);
        try {
            Files.writeString(flag.getParent().resolve("aerolocator-selftest.result.txt"),
                    "passed=" + passed + "\nfailed=" + failures.size() + "\n" + failures + "\n");
        } catch (Throwable ignored) {
            // ignore
        }
        server.halt(false);
        System.exit(0);
    }

    private static int check(List<String> failures, String name, boolean ok) {
        if (ok) {
            Aerolocator.LOGGER.info("[selftest] PASS {}", name);
            System.out.println("[selftest] PASS " + name);
            return 1;
        }
        failures.add(name);
        Aerolocator.LOGGER.error("[selftest] FAIL {}", name);
        System.out.println("[selftest] FAIL " + name);
        return 0;
    }

}
