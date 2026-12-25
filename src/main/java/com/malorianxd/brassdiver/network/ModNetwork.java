package com.malorianxd.brassdiver.network;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.menu.DivingTankMenu;
import com.malorianxd.brassdiver.util.DivingArmorData;
import com.malorianxd.brassdiver.util.DivingSpotlight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** Small, explicitly directional channel for client requests to the server. */
public final class ModNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BrassDiverMod.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static boolean registered;

    private ModNetwork() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;
        CHANNEL.messageBuilder(ToggleSpotlightPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleSpotlightPacket::encode)
                .decoder(ToggleSpotlightPacket::new)
                .consumerMainThread(ToggleSpotlightPacket::handle)
                .add();
        CHANNEL.messageBuilder(OpenTankMenuPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(OpenTankMenuPacket::encode)
                .decoder(OpenTankMenuPacket::new)
                .consumerMainThread(OpenTankMenuPacket::handle)
                .add();
        CHANNEL.messageBuilder(SonarPulsePacket.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SonarPulsePacket::encode)
                .decoder(SonarPulsePacket::new)
                .consumerMainThread(SonarPulsePacket::handle)
                .add();
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static final class ToggleSpotlightPacket {
        public ToggleSpotlightPacket() {
        }

        public ToggleSpotlightPacket(FriendlyByteBuf buffer) {
        }

        public void encode(FriendlyByteBuf buffer) {
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer player = context.getSender();
            if (player != null) {
                DivingSpotlight.toggle(player);
            }
        }
    }

    public static final class OpenTankMenuPacket {
        public OpenTankMenuPacket() {
        }

        public OpenTankMenuPacket(FriendlyByteBuf buffer) {
        }

        public void encode(FriendlyByteBuf buffer) {
        }

        public void handle(Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer player = context.getSender();
            if (player == null || DivingArmorData.equippedChest(player) == null) {
                return;
            }
            NetworkHooks.openScreen(player, new SimpleMenuProvider(
                    (containerId, inventory, unused) -> new DivingTankMenu(
                            containerId, inventory, DivingArmorData.equippedChest(player)),
                    Component.translatable("container.brassdiver.diving_tanks")), buffer -> {
            });
        }
    }
}
