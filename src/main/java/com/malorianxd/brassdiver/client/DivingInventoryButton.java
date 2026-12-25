package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.network.ModNetwork;
import com.malorianxd.brassdiver.util.DivingArmorData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Inventory-screen shortcut for the server-authoritative tank menu. */
public final class DivingInventoryButton {
    private static final int BUTTON_WIDTH = 88;
    private static final int BUTTON_HEIGHT = 20;
    private static final int INVENTORY_WIDTH = 176;
    private static final int INVENTORY_HEIGHT = 166;
    private static final Map<InventoryScreen, Button> BUTTONS = new WeakHashMap<>();

    private DivingInventoryButton() {
    }

    public static void inventoryButton(ScreenEvent.Init.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen screen)
                || minecraft.player == null
                || DivingArmorData.equippedChest(minecraft.player) == null) {
            return;
        }
        Button button = new Button(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("button.brassdiver.tanks"),
                unused -> ModNetwork.sendToServer(new ModNetwork.OpenTankMenuPacket()));
        BUTTONS.put(screen, button);
        positionButton(screen, button);
        event.addListener(button);
    }

    /** Keeps the shortcut beside the inventory when the recipe book shifts it. */
    public static void positionButton(Screen screen) {
        if (screen instanceof InventoryScreen inventory) {
            Button button = BUTTONS.get(inventory);
            if (button != null) {
                positionButton(inventory, button);
            }
        }
    }

    private static void positionButton(InventoryScreen screen, Button button) {
        int guiLeft = screen.getRecipeBookComponent().updateScreenPosition(screen.width, INVENTORY_WIDTH);
        int guiTop = (screen.height - INVENTORY_HEIGHT) / 2;
        // Outside the left edge, vertically beside the player/inventory area,
        // rather than at the opposite top corner of the window.
        int x = Math.max(4, guiLeft - BUTTON_WIDTH - 8);
        int y = Math.max(4, guiTop + 72);
        button.x = x;
        button.y = y;
    }
}
