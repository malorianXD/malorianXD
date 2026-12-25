package com.malorianxd.brassdiver.menu;

import com.malorianxd.brassdiver.util.DivingArmorData;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A two-slot view directly backed by the equipped chestplate's NBT. */
public final class DivingTankContainer implements Container {
    private final ItemStack chest;

    public DivingTankContainer(ItemStack chest) {
        this.chest = chest;
    }

    @Override
    public int getContainerSize() {
        return DivingArmorData.TANK_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            if (!this.getItem(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return DivingArmorData.getTank(this.chest, slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack stack = this.getItem(slot);
        if (stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = stack.copy();
        removed.setCount(Math.min(count, stack.getCount()));
        this.setItem(slot, ItemStack.EMPTY);
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = this.getItem(slot);
        DivingArmorData.setTank(this.chest, slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        DivingArmorData.setTank(this.chest, slot, stack);
        this.setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        // Writes are immediate in the chest stack; vanilla container sync
        // reads the NBT-backed stacks on its next broadcast.
    }

    @Override
    public boolean stillValid(Player player) {
        return DivingArmorData.isChest(this.chest);
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < this.getContainerSize(); slot++) {
            DivingArmorData.setTank(this.chest, slot, ItemStack.EMPTY);
        }
    }
}
