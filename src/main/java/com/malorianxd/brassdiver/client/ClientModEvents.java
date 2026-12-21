package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.client.model.BrassDiverModel;
import com.malorianxd.brassdiver.client.model.CorruptedBrassDiverModel;
import com.malorianxd.brassdiver.client.model.SpringLoadedOldManModel;
import com.malorianxd.brassdiver.client.renderer.BrassDiverRenderer;
import com.malorianxd.brassdiver.client.renderer.CorruptedBrassDiverRenderer;
import com.malorianxd.brassdiver.client.renderer.HarpoonRenderer;
import com.malorianxd.brassdiver.client.renderer.PlayerHarpoonRenderer;
import com.malorianxd.brassdiver.client.renderer.SpringLoadedOldManRenderer;
import com.malorianxd.brassdiver.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BRASS_DIVER.get(), BrassDiverRenderer::new);
        event.registerEntityRenderer(ModEntities.BROKEN_SPEAR.get(), CorruptedBrassDiverRenderer::new);
        event.registerEntityRenderer(ModEntities.SPRING_LOADED_OLD_MAN.get(), SpringLoadedOldManRenderer::new);
        event.registerEntityRenderer(ModEntities.HARPOON.get(), HarpoonRenderer::new);
        event.registerEntityRenderer(ModEntities.PLAYER_HARPOON.get(), PlayerHarpoonRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(BrassDiverModel.LAYER_LOCATION, BrassDiverModel::createBodyLayer);
        event.registerLayerDefinition(CorruptedBrassDiverModel.LAYER_LOCATION,
                CorruptedBrassDiverModel::createBodyLayer);
        event.registerLayerDefinition(SpringLoadedOldManModel.LAYER_LOCATION,
                SpringLoadedOldManModel::createBodyLayer);
    }

    private ClientModEvents() {
    }
}
