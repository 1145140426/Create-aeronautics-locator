package com.example.aerolocator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 客户端 → 服务端的两条通道：
 * <ol>
 *   <li>{@link CreateLocatorPayload}：地图/路径点「获取定位」。
 *       生存模式要消耗一枚**未激活**定位器，创造模式直接给；</li>
 *   <li>{@link EditLocatorPayload}：手上定位器的编辑 UI（写入名字/坐标 或 清空）。
 *       服务端只认手持槽位里真的是本模组物品的情况。</li>
 * </ol>
 */
@EventBusSubscriber(modid = Aerolocator.MOD_ID)
public final class Net {

    private Net() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(CreateLocatorPayload.TYPE, CreateLocatorPayload.STREAM_CODEC, Net::handleCreate);
        registrar.playToServer(EditLocatorPayload.TYPE, EditLocatorPayload.STREAM_CODEC, Net::handleEdit);
    }

    // ------------------------------------------------------------------ 获取定位（地图 / 路径点）

    private static void handleCreate(CreateLocatorPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, payload.dimension());
            if (player.server.getLevel(dimension) == null) {
                dimension = player.level().dimension();
            }

            if (!player.isCreative()) {
                int slot = findInactiveSlot(player);
                if (slot < 0) {
                    player.displayClientMessage(Component.translatable("message.aerolocator.need_inactive"), false);
                    return;
                }
                player.getInventory().getItem(slot).shrink(1);
                player.getInventory().setChanged();
            }

            ItemStack activated = LocatorData.create(dimension, payload.pos(), payload.name(),
                    payload.name() == null ? "MAP" : "WAYPOINT");
            if (!player.getInventory().add(activated)) {
                player.drop(activated, false);
            }
            player.inventoryMenu.broadcastChanges();
            player.displayClientMessage(Component.translatable("message.aerolocator.received",
                    activated.getHoverName()), true);
        });
    }

    /** 在背包里找第一枚未激活的定位器，返回槽位下标（找不到返回 -1）。 */
    public static int findInactiveSlot(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof LocatorItem && !LocatorData.isActive(stack)) {
                return i;
            }
        }
        return -1;
    }

    // ------------------------------------------------------------------ 编辑 UI

    private static void handleEdit(EditLocatorPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            InteractionHand hand = payload.hand() == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof LocatorItem)) {
                return;
            }
            if (payload.action() == EditLocatorPayload.ACTION_CLEAR) {
                LocatorData.clear(stack);
                player.inventoryMenu.broadcastChanges();
                player.displayClientMessage(Component.translatable("message.aerolocator.cleared"), true);
                return;
            }

            String name = payload.name().isBlank() ? null : payload.name();
            if (payload.hasCoords()) {
                ResourceKey<Level> dimension = player.level().dimension();
                if (!payload.dimension().isEmpty()) {
                    ResourceLocation id = ResourceLocation.tryParse(payload.dimension());
                    if (id != null) {
                        ResourceKey<Level> candidate = ResourceKey.create(Registries.DIMENSION, id);
                        if (player.server.getLevel(candidate) != null) {
                            dimension = candidate;
                        }
                    }
                }
                LocatorData.activate(stack, dimension,
                        new BlockPos(payload.x(), (int) Math.floor(player.getY()), payload.z()), name, "UI");
                player.inventoryMenu.broadcastChanges();
                player.displayClientMessage(Component.translatable("message.aerolocator.applied"), true);
            } else if (name != null) {
                LocatorData.activateNameOnly(stack, name, player.level().dimension());
                player.inventoryMenu.broadcastChanges();
                player.displayClientMessage(Component.translatable("message.aerolocator.applied_name"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.aerolocator.nothing"), false);
            }
        });
    }

    // ------------------------------------------------------------------ payloads

    /** 地图 / 路径点「获取定位」。 */
    public record CreateLocatorPayload(ResourceLocation dimension, BlockPos pos, String name)
            implements CustomPacketPayload {

        public static final CustomPacketPayload.Type<CreateLocatorPayload> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "create_locator"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CreateLocatorPayload> STREAM_CODEC =
                new StreamCodec<>() {
                    @Override
                    public CreateLocatorPayload decode(RegistryFriendlyByteBuf buf) {
                        ResourceLocation dimension = ResourceLocation.tryParse(buf.readUtf());
                        int x = buf.readVarInt();
                        int y = buf.readVarInt();
                        int z = buf.readVarInt();
                        String name = buf.readUtf();
                        return new CreateLocatorPayload(
                                dimension == null ? Level.OVERWORLD.location() : dimension,
                                new BlockPos(x, y, z),
                                name.isEmpty() ? null : name);
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buf, CreateLocatorPayload payload) {
                        buf.writeUtf(payload.dimension().toString());
                        buf.writeVarInt(payload.pos().getX());
                        buf.writeVarInt(payload.pos().getY());
                        buf.writeVarInt(payload.pos().getZ());
                        buf.writeUtf(payload.name() == null ? "" : payload.name());
                    }
                };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** 编辑 UI：action 0 = 保存名字/坐标，1 = 清空回未激活。 */
    public record EditLocatorPayload(int hand, int action, String name, boolean hasCoords, int x, int z, String dimension)
            implements CustomPacketPayload {

        public static final int ACTION_APPLY = 0;
        public static final int ACTION_CLEAR = 1;

        public static final CustomPacketPayload.Type<EditLocatorPayload> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Aerolocator.MOD_ID, "edit_locator"));

        public static final StreamCodec<RegistryFriendlyByteBuf, EditLocatorPayload> STREAM_CODEC =
                new StreamCodec<>() {
                    @Override
                    public EditLocatorPayload decode(RegistryFriendlyByteBuf buf) {
                        int hand = buf.readVarInt();
                        int action = buf.readVarInt();
                        String name = buf.readUtf();
                        boolean hasCoords = buf.readBoolean();
                        int x = buf.readVarInt();
                        int z = buf.readVarInt();
                        String dimension = buf.readUtf();
                        return new EditLocatorPayload(hand, action, name, hasCoords, x, z, dimension);
                    }

                    @Override
                    public void encode(RegistryFriendlyByteBuf buf, EditLocatorPayload payload) {
                        buf.writeVarInt(payload.hand());
                        buf.writeVarInt(payload.action());
                        buf.writeUtf(payload.name());
                        buf.writeBoolean(payload.hasCoords());
                        buf.writeVarInt(payload.x());
                        buf.writeVarInt(payload.z());
                        buf.writeUtf(payload.dimension());
                    }
                };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
