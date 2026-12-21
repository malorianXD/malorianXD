package com.malorianxd.brassdiver.registry;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.BrassDiverEntity;
import com.malorianxd.brassdiver.entity.CorruptedBrassDiverEntity;
import com.malorianxd.brassdiver.entity.HarpoonEntity;
import com.malorianxd.brassdiver.entity.PlayerHarpoonEntity;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final float BRASS_DIVER_WIDTH = 1.35F;
    public static final float BRASS_DIVER_HEIGHT = 3.85F;
    public static final float SPRING_LOADED_OLD_MAN_WIDTH = 1.2F;
    public static final float SPRING_LOADED_OLD_MAN_HEIGHT = 6.5F;

    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BrassDiverMod.MOD_ID);

    public static final RegistryObject<EntityType<BrassDiverEntity>> BRASS_DIVER =
            ENTITIES.register("brass_diver", () -> EntityType.Builder
                    .of(BrassDiverEntity::new, MobCategory.MONSTER)
                    .sized(BRASS_DIVER_WIDTH, BRASS_DIVER_HEIGHT)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(new ResourceLocation(BrassDiverMod.MOD_ID, "brass_diver").toString()));

    public static final RegistryObject<EntityType<CorruptedBrassDiverEntity>> BROKEN_SPEAR =
            ENTITIES.register("broken_spear", () -> EntityType.Builder
                    .of(CorruptedBrassDiverEntity::new, MobCategory.MONSTER)
                    .sized(BRASS_DIVER_WIDTH, BRASS_DIVER_HEIGHT)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(new ResourceLocation(BrassDiverMod.MOD_ID, "broken_spear").toString()));

    public static final RegistryObject<EntityType<SpringLoadedOldManEntity>> SPRING_LOADED_OLD_MAN =
            ENTITIES.register("spring_loaded_old_man", () -> EntityType.Builder
                    .of(SpringLoadedOldManEntity::new, MobCategory.MONSTER)
                    .sized(SPRING_LOADED_OLD_MAN_WIDTH, SPRING_LOADED_OLD_MAN_HEIGHT)
                    .clientTrackingRange(12)
                    .updateInterval(1)
                    .build(new ResourceLocation(BrassDiverMod.MOD_ID, "spring_loaded_old_man").toString()));

    public static final RegistryObject<EntityType<HarpoonEntity>> HARPOON =
            ENTITIES.register("harpoon", () -> EntityType.Builder
                    .of((EntityType.EntityFactory<HarpoonEntity>) HarpoonEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(new ResourceLocation(BrassDiverMod.MOD_ID, "harpoon").toString()));

    public static final RegistryObject<EntityType<PlayerHarpoonEntity>> PLAYER_HARPOON =
            ENTITIES.register("player_harpoon", () -> EntityType.Builder
                    .of((EntityType.EntityFactory<PlayerHarpoonEntity>) PlayerHarpoonEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(new ResourceLocation(BrassDiverMod.MOD_ID, "player_harpoon").toString()));

    private ModEntities() {
    }
}
