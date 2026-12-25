package com.malorianxd.brassdiver.util;

import com.malorianxd.brassdiver.item.AirTankItem;
import com.malorianxd.brassdiver.item.DivingArmorItem;
import com.malorianxd.brassdiver.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** NBT layout and server-side operations shared by armor, tanks and the HUD. */
public final class DivingArmorData {
    /** Twelve minutes at the calm one-unit-per-tick underwater rate. */
    public static final int TANK_CAPACITY_TICKS = 14400;
    public static final int TANK_SLOTS = 2;
    public static final String AIR_TAG = "Air";
    public static final String TANKS_TAG = "DivingTanks";
    public static final String SPOTLIGHT_TAG = "SpotlightEnabled";

    private DivingArmorData() {
    }

    public static boolean isArmorPiece(ItemStack stack) {
        return stack.getItem() instanceof DivingArmorItem;
    }

    public static boolean isChest(ItemStack stack) {
        return stack.is(ModItems.DIVING_CHESTPLATE.get());
    }

    public static boolean isHelmet(ItemStack stack) {
        return stack.is(ModItems.DIVING_HELMET.get());
    }

    @Nullable
    public static ItemStack equippedChest(Player player) {
        ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
        return isChest(stack) ? stack : null;
    }

    @Nullable
    public static ItemStack equippedHelmet(Player player) {
        ItemStack stack = player.getItemBySlot(EquipmentSlot.HEAD);
        return isHelmet(stack) ? stack : null;
    }

    public static int countEquippedPieces(Player player) {
        int count = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (isArmorPiece(player.getItemBySlot(slot))) {
                count++;
            }
        }
        return count;
    }

    public static int getAir(ItemStack tank) {
        if (!(tank.getItem() instanceof AirTankItem) || !tank.hasTag()) {
            return 0;
        }
        return Math.max(0, Math.min(TANK_CAPACITY_TICKS,
                tank.getOrCreateTag().getInt(AIR_TAG)));
    }

    public static void setAir(ItemStack tank, int air) {
        if (!(tank.getItem() instanceof AirTankItem)) {
            return;
        }
        tank.getOrCreateTag().putInt(AIR_TAG,
                Math.max(0, Math.min(TANK_CAPACITY_TICKS, air)));
    }

    public static int getAirSeconds(ItemStack tank) {
        return (getAir(tank) + 19) / 20;
    }

    public static ItemStack getTank(ItemStack chest, int slot) {
        if (!isChest(chest) || slot < 0 || slot >= TANK_SLOTS || !chest.hasTag()) {
            return ItemStack.EMPTY;
        }
        CompoundTag tag = chest.getOrCreateTag();
        if (!tag.contains(TANKS_TAG, Tag.TAG_LIST)) {
            return ItemStack.EMPTY;
        }
        ListTag tanks = tag.getList(TANKS_TAG, Tag.TAG_COMPOUND);
        if (slot >= tanks.size()) {
            return ItemStack.EMPTY;
        }
        CompoundTag saved = tanks.getCompound(slot);
        return saved.contains("id", Tag.TAG_STRING) ? ItemStack.of(saved) : ItemStack.EMPTY;
    }

    public static void setTank(ItemStack chest, int slot, ItemStack tank) {
        if (!isChest(chest) || slot < 0 || slot >= TANK_SLOTS) {
            return;
        }
        if (!tank.isEmpty() && !(tank.getItem() instanceof AirTankItem)) {
            return;
        }
        CompoundTag tag = chest.getOrCreateTag();
        ListTag tanks = tag.contains(TANKS_TAG, Tag.TAG_LIST)
                ? tag.getList(TANKS_TAG, Tag.TAG_COMPOUND) : new ListTag();
        while (tanks.size() < TANK_SLOTS) {
            tanks.add(new CompoundTag());
        }
        tanks.set(slot, tank.isEmpty() ? new CompoundTag() : tank.save(new CompoundTag()));
        boolean empty = true;
        for (int i = 0; i < TANK_SLOTS; i++) {
            if (tanks.getCompound(i).contains("id", Tag.TAG_STRING)) {
                empty = false;
                break;
            }
        }
        if (empty) {
            tag.remove(TANKS_TAG);
        } else {
            tag.put(TANKS_TAG, tanks);
        }
    }

    public static int getTotalAir(ItemStack chest) {
        int total = 0;
        for (int slot = 0; slot < TANK_SLOTS; slot++) {
            total += getAir(getTank(chest, slot));
        }
        return total;
    }

    /** Consumes from slot 0 first, then slot 1, and returns the amount consumed. */
    public static int consumeAir(ItemStack chest, int requested) {
        int remaining = Math.max(0, requested);
        int consumed = 0;
        for (int slot = 0; slot < TANK_SLOTS && remaining > 0; slot++) {
            ItemStack tank = getTank(chest, slot);
            int available = getAir(tank);
            if (available <= 0) {
                continue;
            }
            int used = Math.min(available, remaining);
            setAir(tank, available - used);
            setTank(chest, slot, tank);
            remaining -= used;
            consumed += used;
        }
        return consumed;
    }

    public static boolean isSpotlightEnabled(ItemStack helmet) {
        return isHelmet(helmet) && helmet.hasTag()
                && helmet.getOrCreateTag().getBoolean(SPOTLIGHT_TAG);
    }

    public static void setSpotlightEnabled(ItemStack helmet, boolean enabled) {
        if (isHelmet(helmet)) {
            helmet.getOrCreateTag().putBoolean(SPOTLIGHT_TAG, enabled);
        }
    }
}
