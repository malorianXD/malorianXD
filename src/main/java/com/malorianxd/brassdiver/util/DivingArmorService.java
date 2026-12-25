package com.malorianxd.brassdiver.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffectUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server tick logic for sinking and finite tank-powered breathing. */
public final class DivingArmorService {
    public static final double SINK_PER_PIECE = 0.010D;
    public static final double MAX_SINK_SPEED = 0.32D;
    private static final Map<UUID, Integer> TANK_AIR_TICKS = new HashMap<>();

    private DivingArmorService() {
    }

    /** Runs before vanilla's living tick, while drowning can still be prevented. */
    public static void beforeLivingTick(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()
                || player.getAbilities().flying) {
            return;
        }
        applySinking(player);
        ItemStack chest = DivingArmorData.equippedChest(player);
        if (chest == null || DivingArmorData.getTotalAir(chest) <= 0 || !needsTankAir(player)) {
            return;
        }
        // Vanilla decreases air later in this same tick. Add exactly one to
        // the current value, then undo any no-decrease case after the tick;
        // this neither drains nor refills the vanilla bubble bar while charged.
        if (DivingArmorData.consumeAir(chest, 1) > 0) {
            TANK_AIR_TICKS.put(player.getUUID(), player.getAirSupply());
            player.setAirSupply(player.getAirSupply() + 1);
        }
    }

    /** Runs after vanilla so the temporary +1 air value never reaches the HUD. */
    public static void afterPlayerTick(ServerPlayer player) {
        Integer previousAir = TANK_AIR_TICKS.remove(player.getUUID());
        if (previousAir != null && player.getAirSupply() > previousAir) {
            player.setAirSupply(previousAir);
        }
        DivingSpotlight.update(player);
    }

    public static void applySinking(ServerPlayer player) {
        int pieces = DivingArmorData.countEquippedPieces(player);
        if (pieces == 0 || !player.isInWater() || player.isOnGround()) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        double y = nextSinkingY(motion.y, pieces);
        if (y != motion.y) {
            player.setDeltaMovement(motion.x, y, motion.z);
            player.hurtMarked = true;
            player.hasImpulse = true;
        }
    }

    public static double nextSinkingY(double currentY, int equippedPieces) {
        return Math.max(-MAX_SINK_SPEED,
                currentY - SINK_PER_PIECE * Math.max(0, equippedPieces));
    }

    public static boolean needsTankAir(Player player) {
        BlockPos eye = new BlockPos(player.getX(), player.getEyeY(), player.getZ());
        if (!player.level.getFluidState(eye).is(FluidTags.WATER) || player.canBreatheUnderwater()
                || MobEffectUtil.hasWaterBreathing(player)) {
            return false;
        }
        return !player.level.getBlockState(eye).is(Blocks.BUBBLE_COLUMN);
    }

    public static void clearPlayer(ServerPlayer player) {
        TANK_AIR_TICKS.remove(player.getUUID());
        DivingSpotlight.clear(player);
    }
}
