package com.malorianxd.brassdiver.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server tick logic for sinking and finite tank-powered breathing. */
public final class DivingArmorService {
    public static final double SINK_PER_PIECE = 0.010D;
    public static final double MAX_SINK_SPEED = 0.32D;
    /** Total units used per submerged tick while sprinting (four times calm). */
    public static final int SPRINT_AIR_PER_TICK = 4;
    /** Reserve units removed per final damage point; every hit costs at least one second. */
    public static final int DAMAGE_AIR_PER_POINT = 20;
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
        if (chest == null || DivingArmorData.getTotalAir(chest) <= 0) {
            return;
        }
        if (!needsTankAir(player)) {
            // Exertion is an action cost, not a calm land-based timer. It still
            // consumes reserve above water, without touching vanilla's bubble bar.
            if (player.isSprinting()) {
                DivingArmorData.consumeAir(chest, SPRINT_AIR_PER_TICK);
            }
            return;
        }
        // Vanilla decreases air later in this same tick. Compensate that decrease,
        // then undo any no-decrease case after the tick; this neither drains nor
        // refills the vanilla bubble bar while charged.
        int requestedAir = airCostForTick(player);
        if (DivingArmorData.consumeAir(chest, requestedAir) > 0) {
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

    public static int airCostForTick(Player player) {
        return player.isSprinting() ? SPRINT_AIR_PER_TICK : 1;
    }

    /**
     * Applies the reserve cost of a real, final damage event. Periodic breathing
     * remains underwater-only; an impact can damage the suit reserve anywhere.
     */
    public static int consumeDamageAir(ServerPlayer player, float damage) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()
                || !Float.isFinite(damage) || damage <= 0.0F) {
            return 0;
        }
        ItemStack chest = DivingArmorData.equippedChest(player);
        if (chest == null) {
            return 0;
        }
        return DivingArmorData.consumeAir(chest, damageAirCost(damage));
    }

    public static int damageAirCost(float damage) {
        if (!Float.isFinite(damage) || damage <= 0.0F) {
            return 0;
        }
        long scaled = (long) Math.ceil(damage * DAMAGE_AIR_PER_POINT);
        int maximum = DivingArmorData.TANK_CAPACITY_TICKS * DivingArmorData.TANK_SLOTS;
        return (int) Math.max(DAMAGE_AIR_PER_POINT, Math.min(maximum, scaled));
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
