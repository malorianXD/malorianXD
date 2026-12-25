package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Remappable helmet spotlight binding; the server validates every request. */
public final class DivingClientKeys {
    public static final String CATEGORY = "key.categories.brassdiver";
    public static KeyMapping spotlight;

    private DivingClientKeys() {
    }

    public static void register(RegisterKeyMappingsEvent event) {
        spotlight = new KeyMapping("key.brassdiver.spotlight", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_G, CATEGORY);
        event.register(spotlight);
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (spotlight == null || minecraft.player == null || minecraft.screen != null) {
            return;
        }
        while (spotlight.consumeClick()) {
            ModNetwork.sendToServer(new ModNetwork.ToggleSpotlightPacket());
        }
    }
}
