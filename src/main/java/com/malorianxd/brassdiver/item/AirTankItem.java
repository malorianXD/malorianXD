package com.malorianxd.brassdiver.item;

import com.malorianxd.brassdiver.util.DivingArmorData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** A single-use-capacity breathing tank; charge is stored on each ItemStack. */
public class AirTankItem extends Item {
    public AirTankItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack tank = player.getItemInHand(hand);
        InteractionHand otherHand = hand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack water = player.getItemInHand(otherHand);
        if (hand != InteractionHand.MAIN_HAND || !water.is(Items.WATER_BUCKET)
                || DivingArmorData.getAir(tank) >= DivingArmorData.TANK_CAPACITY_TICKS) {
            return InteractionResultHolder.pass(tank);
        }
        if (!level.isClientSide) {
            DivingArmorData.setAir(tank, DivingArmorData.TANK_CAPACITY_TICKS);
            if (!player.getAbilities().instabuild) {
                player.setItemInHand(otherHand, new ItemStack(Items.BUCKET));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL,
                    SoundSource.PLAYERS, 0.8F, 1.4F);
        }
        return InteractionResultHolder.sidedSuccess(tank, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        int seconds = DivingArmorData.getAirSeconds(stack);
        tooltip.add(Component.translatable("item.brassdiver.air_tank.charge",
                seconds, DivingArmorData.TANK_CAPACITY_TICKS / 20)
                .withStyle(seconds > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
        tooltip.add(Component.translatable("item.brassdiver.air_tank.refill_hint")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.brassdiver.air_tank.usage")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * DivingArmorData.getAir(stack)
                / DivingArmorData.TANK_CAPACITY_TICKS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return DivingArmorData.getAir(stack) > 0 ? 0x55DDE0 : 0x703A32;
    }
}
