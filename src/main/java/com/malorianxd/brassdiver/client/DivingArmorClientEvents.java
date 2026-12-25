package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.client.model.DivingArmorModel;
import com.malorianxd.brassdiver.registry.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** All client-only armor registration is isolated from dedicated servers. */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DivingArmorClientEvents {
    private DivingArmorClientEvents() {
    }

    @SubscribeEvent
    public static void registerLayers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DivingArmorModel.INNER_LAYER,
                DivingArmorModel::createInnerLayer);
        event.registerLayerDefinition(DivingArmorModel.OUTER_LAYER,
                DivingArmorModel::createOuterLayer);
        event.registerLayerDefinition(DivingArmorModel.BOOTS_LAYER,
                DivingArmorModel::createBootsLayer);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        DivingClientKeys.register(event);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModMenus.DIVING_TANKS.get(),
                DivingTankScreen::new));
    }

    @Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, value = Dist.CLIENT,
            bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void clientTick(TickEvent.ClientTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                DivingClientKeys.tick();
            }
        }

        @SubscribeEvent
        public static void inventoryInit(ScreenEvent.Init.Post event) {
            DivingInventoryButton.inventoryButton(event);
        }

        @SubscribeEvent
        public static void inventoryRender(ScreenEvent.Render.Pre event) {
            DivingInventoryButton.positionButton(event.getScreen());
        }
    }
}
