package com.malorianxd.brassdiver;

import com.malorianxd.brassdiver.entity.BrassDiverEntity;
import com.malorianxd.brassdiver.entity.CorruptedBrassDiverEntity;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.malorianxd.brassdiver.registry.ModEntities;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ModCommonEvents {
    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.BRASS_DIVER.get(), BrassDiverEntity.createAttributes().build());
        event.put(ModEntities.BROKEN_SPEAR.get(), CorruptedBrassDiverEntity.createAttributes().build());
        event.put(ModEntities.SPRING_LOADED_OLD_MAN.get(), SpringLoadedOldManEntity.createAttributes().build());
    }

    private ModCommonEvents() {
    }
}
