package com.malorianxd.brassdiver.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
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
        // Vanilla decreases air later in this same tick. Compensate that decrease,
        // then undo any no-decrease case after the tick; this neither drains nor
        // refills the vanilla bubble bar while charged.
        if (DivingArmorData.consumeAir(chest, 1) > 0) {
            int previousAir = player.getAirSupply();
            TANK_AIR_TICKS.put(player.getUUID(), previousAir);
            // Adding one at -20 would make vanilla decrease back to -20 and drown.
            // Start at -18 or higher so compensation cannot cross that threshold.
            player.setAirSupply(Math.max(previousAir + 1, -18));
        }
    }

    /** Runs after vanilla so the temporary air compensation never reaches the HUD. */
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
        // LivingTickEvent runs before Entity.baseTick refreshes isEyeInFluid.
        // Reproduce its current-world fluid-height check instead of using the
        // cached, one-tick-old flag, including the surface and boat exceptions.
        double fluidY = player.getEyeY() - 0.11111111F;
        if (player.getVehicle() instanceof Boat boat && !boat.isUnderWater()
                && boat.getBoundingBox().maxY >= fluidY && boat.getBoundingBox().minY <= fluidY) {
            return false;
        }
        BlockPos fluidPos = new BlockPos(player.getX(), fluidY, player.getZ());
        FluidState fluid = player.level.getFluidState(fluidPos);
        boolean submerged = fluid.is(FluidTags.WATER)
                && fluidPos.getY() + fluid.getHeight(player.level, fluidPos) > fluidY;
        if (!submerged || player.canBreatheUnderwater() || player.getAbilities().invulnerable
                || MobEffectUtil.hasWaterBreathing(player)) {
            return false;
        }
        BlockPos eye = new BlockPos(player.getX(), player.getEyeY(), player.getZ());
        return !player.level.getBlockState(eye).is(Blocks.BUBBLE_COLUMN);
    }

    public static void clearPlayer(ServerPlayer player) {
        TANK_AIR_TICKS.remove(player.getUUID());
        DivingSpotlight.clear(player);
    }
}
