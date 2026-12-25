package com.malorianxd.brassdiver.item;

import com.malorianxd.brassdiver.util.SonarService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Handheld impulse sonar. The server owns every charge and acoustic alert. */
public final class SonarItem extends Item {
    public SonarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SonarService.PingResult checked = SonarService.check(player, stack);
        if (checked != SonarService.PingResult.SUCCESS) {
            if (player instanceof ServerPlayer serverPlayer) {
                sendFailure(serverPlayer, checked);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide) {
            // Prediction only; the server repeats the check and owns the charge.
            player.getCooldowns().addCooldown(this, SonarService.COOLDOWN_TICKS);
            player.swing(hand);
        } else if (player instanceof ServerPlayer serverPlayer) {
            SonarService.PingResult result = SonarService.ping(serverPlayer, stack);
            if (result != SonarService.PingResult.SUCCESS) {
                sendFailure(serverPlayer, result);
                return InteractionResultHolder.fail(stack);
            }
        } else {
            return InteractionResultHolder.pass(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void sendFailure(ServerPlayer player, SonarService.PingResult result) {
        String key = switch (result) {
            case COOLDOWN -> "message.brassdiver.sonar.cooldown";
            case NO_CHEST -> "message.brassdiver.sonar.no_chest";
            case NOT_ENOUGH_AIR -> "message.brassdiver.sonar.not_enough_air";
            case SUCCESS -> "message.brassdiver.sonar.cooldown";
        };
        player.displayClientMessage(Component.translatable(key), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.brassdiver.sonar.tooltip")
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.brassdiver.sonar.cost",
                        SonarService.AIR_COST / 20, SonarService.COOLDOWN_TICKS / 20,
                        (int) SonarService.DETECTION_RADIUS)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.brassdiver.sonar.warning")
                .withStyle(ChatFormatting.RED));
    }
}
