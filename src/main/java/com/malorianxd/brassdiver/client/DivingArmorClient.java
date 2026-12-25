package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.client.model.DivingArmorModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

/** Physical-client-only armor model provider. */
public final class DivingArmorClient {
    private static HumanoidModel<LivingEntity> inner;
    private static HumanoidModel<LivingEntity> outer;
    private static HumanoidModel<LivingEntity> boots;

    private DivingArmorClient() {
    }

    public static void initialize(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            @NotNull
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                                                            EquipmentSlot slot,
                                                            HumanoidModel<?> original) {
                if (slot == EquipmentSlot.LEGS) {
                    return inner();
                }
                if (slot == EquipmentSlot.FEET) {
                    return boots();
                }
                return outer();
            }
        });
    }

    private static HumanoidModel<LivingEntity> inner() {
        if (inner == null) {
            inner = new HumanoidModel<>(Minecraft.getInstance().getEntityModels()
                    .bakeLayer(DivingArmorModel.INNER_LAYER));
        }
        return inner;
    }

    private static HumanoidModel<LivingEntity> outer() {
        if (outer == null) {
            outer = new HumanoidModel<>(Minecraft.getInstance().getEntityModels()
                    .bakeLayer(DivingArmorModel.OUTER_LAYER));
        }
        return outer;
    }

    private static HumanoidModel<LivingEntity> boots() {
        if (boots == null) {
            boots = new HumanoidModel<>(Minecraft.getInstance().getEntityModels()
                    .bakeLayer(DivingArmorModel.BOOTS_LAYER));
        }
        return boots;
    }
}
