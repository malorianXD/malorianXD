package com.malorianxd.brassdiver.menu;

import com.malorianxd.brassdiver.item.AirTankItem;
import com.malorianxd.brassdiver.registry.ModMenus;
import com.malorianxd.brassdiver.util.DivingArmorData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** Server-authoritative installation/removal UI for the two chest tank slots. */
public class DivingTankMenu extends AbstractContainerMenu {
    public static final int TANK_SLOT_START = 0;
    public static final int PLAYER_SLOT_START = DivingArmorData.TANK_SLOTS;
    public static final int PLAYER_SLOT_END = PLAYER_SLOT_START + 36;

    private final Container tankContainer;
    @Nullable
    private final ItemStack chest;

    /** Client constructor: vanilla synchronizes the two slots from the server. */
    public DivingTankMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, new SimpleContainer(DivingArmorData.TANK_SLOTS), null);
    }

    /** Server constructor: slots write directly to this equipped chest stack. */
    public DivingTankMenu(int containerId, Inventory playerInventory, ItemStack chest) {
        this(containerId, playerInventory, new DivingTankContainer(chest), chest);
    }

    private DivingTankMenu(int containerId, Inventory playerInventory, Container tankContainer,
                           @Nullable ItemStack chest) {
        super(ModMenus.DIVING_TANKS.get(), containerId);
        this.tankContainer = tankContainer;
        this.chest = chest;
        for (int slot = 0; slot < DivingArmorData.TANK_SLOTS; slot++) {
            this.addSlot(new Slot(tankContainer, slot, 80 + slot * 18, 35) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof AirTankItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(playerInventory, column + row * 9 + 9,
                        8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(playerInventory, column, 8 + column * 18, 142));
        }
    }

    public int getTankAir(int slot) {
        return DivingArmorData.getAir(this.tankContainer.getItem(slot));
    }

    public int getTotalAir() {
        return this.getTankAir(0) + this.getTankAir(1);
    }

    @Override
    public boolean stillValid(Player player) {
        // The client uses a synchronized temporary container. The server must
        // keep the exact equipped stack, so swapping armor closes the menu.
        return this.chest == null || (DivingArmorData.isChest(this.chest)
                && player.getItemBySlot(EquipmentSlot.CHEST) == this.chest);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return result;
        }
        ItemStack raw = slot.getItem();
        result = raw.copy();
        if (index < PLAYER_SLOT_START) {
            if (!this.moveItemStackTo(raw, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!this.moveItemStackTo(raw, TANK_SLOT_START, PLAYER_SLOT_START, false)) {
            return ItemStack.EMPTY;
        }
        if (raw.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (raw.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, raw);
        return result;
    }
}
