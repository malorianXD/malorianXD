package com.malorianxd.brassdiver.registry;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.item.AirTankItem;
import com.malorianxd.brassdiver.item.DivingArmorItem;
import com.malorianxd.brassdiver.item.HarpoonGunItem;
import com.malorianxd.brassdiver.item.SonarItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BrassDiverMod.MOD_ID);

    public static final RegistryObject<Item> HARPOON_GUN = ITEMS.register(
            "harpoon_gun",
            () -> new HarpoonGunItem(new Item.Properties()
                    .stacksTo(1)
                    .durability(250)
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> AIR_TANK = ITEMS.register(
            "air_tank",
            () -> new AirTankItem(new Item.Properties()
                    .stacksTo(1)
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> SONAR = ITEMS.register(
            "sonar",
            () -> new SonarItem(new Item.Properties()
                    .stacksTo(1)
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> HELMET_SPOTLIGHT = ITEMS.register(
            "helmet_spotlight",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> DIVING_HELMET = ITEMS.register(
            "diving_helmet",
            () -> new DivingArmorItem(EquipmentSlot.HEAD, new Item.Properties()
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> DIVING_CHESTPLATE = ITEMS.register(
            "diving_chestplate",
            () -> new DivingArmorItem(EquipmentSlot.CHEST, new Item.Properties()
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> DIVING_LEGGINGS = ITEMS.register(
            "diving_leggings",
            () -> new DivingArmorItem(EquipmentSlot.LEGS, new Item.Properties()
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> DIVING_BOOTS = ITEMS.register(
            "diving_boots",
            () -> new DivingArmorItem(EquipmentSlot.FEET, new Item.Properties()
                    .tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> BROKEN_SPEAR_SPAWN_EGG = ITEMS.register(
            "broken_spear_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ModEntities.BROKEN_SPEAR,
                    0x2A3B32,
                    0xC81D1D,
                    new Item.Properties().tab(BrassDiverMod.CREATIVE_TAB)
            )
    );

    public static final RegistryObject<Item> SPRING_LOADED_OLD_MAN_SPAWN_EGG = ITEMS.register(
            "spring_loaded_old_man_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ModEntities.SPRING_LOADED_OLD_MAN,
                    0x202B29,
                    0xE87524,
                    new Item.Properties().tab(BrassDiverMod.CREATIVE_TAB)
            )
    );

    public static final RegistryObject<Item> BROKEN_SPOOL = ITEMS.register(
            "broken_spool",
            () -> new Item(new Item.Properties().tab(BrassDiverMod.CREATIVE_TAB))
    );

    public static final RegistryObject<Item> BRASS_DIVER_SPAWN_EGG = ITEMS.register(
            "brass_diver_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ModEntities.BRASS_DIVER,
                    0x8B5A2B,
                    0x102A2D,
                    new Item.Properties().tab(BrassDiverMod.CREATIVE_TAB)
            )
    );

    private ModItems() {
    }
}
