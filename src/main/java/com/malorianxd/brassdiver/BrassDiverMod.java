package com.malorianxd.brassdiver;

import com.malorianxd.brassdiver.network.ModNetwork;
import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModItems;
import com.malorianxd.brassdiver.registry.ModMenus;
import com.malorianxd.brassdiver.registry.ModSounds;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(BrassDiverMod.MOD_ID)
public final class BrassDiverMod {
    public static final String MOD_ID = "brassdiver";
    public static final CreativeModeTab CREATIVE_TAB = new CreativeModeTab(MOD_ID) {
        @Override
        public ItemStack makeIcon() {
            return new ItemStack(ModItems.BROKEN_SPOOL.get());
        }
    };

    public BrassDiverMod() {
        ModLoadingContext.get().registerConfig(
                ModConfig.Type.COMMON, BrassDiverCommonConfig.SPEC, "brassdiver-common.toml");
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModMenus.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModNetwork.register();
        // Deliberately no SpawnPlacements or biome modifier: the server-side
        // Director Spawner is the only automatic source of Brass Divers.
    }
}
