package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.network.ModNetwork;
import com.malorianxd.brassdiver.util.DivingArmorData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;

/** Inventory-screen shortcut for the server-authoritative tank menu. */
public final class DivingInventoryButton {
    private static final int BUTTON_WIDTH = 88;
    private static final int BUTTON_HEIGHT = 20;

    private DivingInventoryButton() {
    }

    public static void inventoryButton(ScreenEvent.Init.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen screen)
                || minecraft.player == null
                || DivingArmorData.equippedChest(minecraft.player) == null) {
            return;
        }
        event.addListener(new Button(screen.width - 112, 8, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("button.brassdiver.tanks"),
                button -> ModNetwork.sendToServer(new ModNetwork.OpenTankMenuPacket())));
    }
}
