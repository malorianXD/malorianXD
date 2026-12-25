package com.malorianxd.brassdiver.item;

import com.malorianxd.brassdiver.client.DivingArmorClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** A piece of the craftable suit dropped as ingredients by Michael's Spear. */
public class DivingArmorItem extends ArmorItem {
    private final EquipmentSlot armorSlot;

    public DivingArmorItem(EquipmentSlot slot, Properties properties) {
        super(DivingArmorMaterial.INSTANCE, slot, properties);
        this.armorSlot = slot;
    }

    public EquipmentSlot getArmorSlot() {
        return this.armorSlot;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        // Keep the baked humanoid models and all Minecraft client classes out
        // of the dedicated-server class path.
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DivingArmorClient.initialize(consumer));
    }

    @Override
    @Nullable
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return slot == EquipmentSlot.LEGS
                ? "brassdiver:textures/models/armor/diving_suit_layer_2.png"
                : "brassdiver:textures/models/armor/diving_suit_layer_1.png";
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (this.armorSlot == EquipmentSlot.CHEST) {
            tooltip.add(Component.translatable("item.brassdiver.diving_chestplate.tooltip")
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.brassdiver.air_tank.usage")
                    .withStyle(ChatFormatting.GRAY));
        } else if (this.armorSlot == EquipmentSlot.HEAD) {
            tooltip.add(Component.translatable("item.brassdiver.diving_helmet.tooltip")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("item.brassdiver.diving_suit.tooltip")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
