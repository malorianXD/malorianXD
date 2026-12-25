package com.malorianxd.brassdiver.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Shared statistics for the four-piece brass diving suit. */
public final class DivingArmorMaterial implements ArmorMaterial {
    public static final DivingArmorMaterial INSTANCE = new DivingArmorMaterial();
    private static final int DURABILITY_MULTIPLIER = 28;

    private DivingArmorMaterial() {
    }

    @Override
    public int getDurabilityForSlot(EquipmentSlot slot) {
        int base = switch (slot) {
            case FEET -> 13;
            case LEGS -> 15;
            case CHEST -> 16;
            case HEAD -> 11;
            default -> 0;
        };
        return base * DURABILITY_MULTIPLIER;
    }

    @Override
    public int getDefenseForSlot(EquipmentSlot slot) {
        return switch (slot) {
            case FEET -> 3;
            case LEGS -> 6;
            case CHEST -> 8;
            case HEAD -> 3;
            default -> 0;
        };
    }

    @Override
    public int getEnchantmentValue() {
        return 12;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_IRON;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Items.COPPER_INGOT);
    }

    @Override
    public String getName() {
        return "brassdiver:diving_suit";
    }

    @Override
    public float getToughness() {
        return 2.0F;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.1F;
    }
}
