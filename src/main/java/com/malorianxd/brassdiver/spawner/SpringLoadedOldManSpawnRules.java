package com.malorianxd.brassdiver.spawner;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Shared, server-side placement rules for the spring-loaded old man. */
public final class SpringLoadedOldManSpawnRules {
    public static final double MIN_SPAWN_DISTANCE = 45.0D;
    public static final double MAX_SPAWN_DISTANCE = 65.0D;
    public static final double MIN_OBSERVE_DISTANCE = 30.0D;
    public static final double MAX_OBSERVE_DISTANCE = 45.0D;
    public static final double WIDTH = 1.2D;
    public static final double STANDING_HEIGHT = 6.5D;
    public static final double FOLDED_HEIGHT = 2.5D;
    public static final int REQUIRED_CLEARANCE_BLOCKS = 7;
    public static final int MAX_BLOCK_LIGHT = 3;
    public static final double VIEW_CONE_DEGREES = 100.0D;
    public static final double VIEW_DOT_LIMIT = Math.cos(Math.toRadians(VIEW_CONE_DEGREES));
    private static final int SPAWN_ATTEMPTS = 96;
    private static final int OBSERVE_ATTEMPTS = 72;

    private SpringLoadedOldManSpawnRules() {
    }

    /** Finds a dark, blind surface column in the 45–65 block annulus. */
    @Nullable
    public static BlockPos findBlindSpawn(ServerLevel level, Player player, RandomSource random) {
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = randomRange(random, MIN_SPAWN_DISTANCE, MAX_SPAWN_DISTANCE);
            BlockPos candidate = surfaceColumn(level, player, angle, distance);
            if (candidate != null && isValidBlindSpawn(level, player, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean isValidBlindSpawn(ServerLevel level, Player player, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        double distance = horizontalDistance(player, center);
        return distance >= MIN_SPAWN_DISTANCE && distance <= MAX_SPAWN_DISTANCE
                && isOutsideView(player, center)
                && !hasDirectLineOfSight(level, player, pos)
                && level.getBrightness(LightLayer.BLOCK, pos) <= MAX_BLOCK_LIGHT
                && hasClearance(level, pos, STANDING_HEIGHT);
    }

    /**
     * Observation is deliberately different from the initial blind spawn: the
     * old man may relocate to a visible 30–45 block landmark after arriving.
     */
    @Nullable
    public static BlockPos findObservationPosition(ServerLevel level, Player player, RandomSource random) {
        for (int attempt = 0; attempt < OBSERVE_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = randomRange(random, MIN_OBSERVE_DISTANCE, MAX_OBSERVE_DISTANCE);
            BlockPos candidate = surfaceColumn(level, player, angle, distance);
            if (candidate != null && isValidObservationPosition(level, player, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    public static boolean isValidObservationPosition(ServerLevel level, Player player, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        double distance = horizontalDistance(player, center);
        return distance >= MIN_OBSERVE_DISTANCE && distance <= MAX_OBSERVE_DISTANCE
                && hasDirectLineOfSight(level, player, pos)
                && isObservationLandmark(level, player, pos)
                && hasClearance(level, pos, STANDING_HEIGHT);
    }

    /** A raised silhouette or a real light boundary makes the observation readable. */
    public static boolean isObservationLandmark(ServerLevel level, Player player, BlockPos pos) {
        if (pos.getY() >= player.getBlockY() + 2) {
            return true;
        }
        int candidateLight = level.getBrightness(LightLayer.BLOCK, pos);
        int playerLight = level.getBrightness(LightLayer.BLOCK, player.blockPosition());
        return Math.abs(candidateLight - playerLight) >= 4
                || candidateLight <= MAX_BLOCK_LIGHT && playerLight >= 8;
    }

    /**
     * Returns a silent closer position, or null when every candidate would be
     * visible or unsafe. The caller keeps the old position when this fails.
     */
    @Nullable
    public static BlockPos findCloserBlindPosition(ServerLevel level, Player player,
                                                    Vec3 current, RandomSource random) {
        double currentDistance = horizontalDistance(player, current);
        if (currentDistance <= 16.0D) {
            return null;
        }
        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = Math.atan2(current.z - player.getZ(), current.x - player.getX())
                    + (random.nextDouble() - 0.5D) * 0.8D;
            double step = randomRange(random, 5.0D, 10.0D);
            double distance = Math.max(0.0D, currentDistance - step);
            BlockPos candidate = surfaceColumn(level, player, angle, distance);
            if (candidate == null) {
                continue;
            }
            double actualStep = currentDistance - horizontalDistance(player, Vec3.atCenterOf(candidate));
            // Heightmap/column rounding may move a candidate by a fraction;
            // never accept a token one-block "closer" teleport near 16 blocks.
            if (actualStep < 4.5D || actualStep > 10.5D) {
                continue;
            }
            if (isOutsideView(player, Vec3.atCenterOf(candidate))
                    && !hasDirectLineOfSight(level, player, candidate)
                    && hasClearance(level, candidate, STANDING_HEIGHT)) {
                return candidate;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos surfaceColumn(ServerLevel level, Player player, double angle, double distance) {
        int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
        BlockPos column = new BlockPos(x, 0, z);
        if (!level.hasChunkAt(column) || !level.getWorldBorder().isWithinBounds(column)) {
            return null;
        }
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
        return level.getWorldBorder().isWithinBounds(pos) ? pos : null;
    }

    private static double randomRange(RandomSource random, double min, double max) {
        return min + random.nextDouble() * (max - min);
    }

    private static double horizontalDistance(Player player, Vec3 pos) {
        double dx = pos.x - player.getX();
        double dz = pos.z - player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** True only when the angle from the player's look vector is over 100 degrees. */
    public static boolean isOutsideView(Player player, Vec3 target) {
        Vec3 direction = target.subtract(player.getEyePosition());
        if (direction.lengthSqr() < 1.0E-8D) {
            return false;
        }
        return player.getViewVector(1.0F).dot(direction.normalize()) < VIEW_DOT_LIMIT;
    }

    /** A clip from the player's eyes to the old man's upper torso/visor. */
    public static boolean hasDirectLineOfSight(ServerLevel level, Player player, BlockPos pos) {
        Vec3 target = new Vec3(pos.getX() + 0.5D, pos.getY() + 5.6D, pos.getZ() + 0.5D);
        return hasDirectLineOfSight(level, player, target);
    }

    public static boolean hasDirectLineOfSight(ServerLevel level, Player player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        if (eye.distanceToSqr(target) < 1.0E-8D) {
            return true;
        }
        HitResult hit = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS
                || hit.getLocation().distanceToSqr(target) < 0.25D;
    }

    /** Seven empty blocks plus a real standing AABB, not just a heightmap check. */
    public static boolean hasClearance(ServerLevel level, BlockPos pos, double height) {
        if (pos.getY() <= level.getMinBuildHeight()
                || pos.getY() + REQUIRED_CLEARANCE_BLOCKS > level.getMaxBuildHeight()
                || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        BlockPos groundPos = pos.below();
        BlockState ground = level.getBlockState(groundPos);
        if (!ground.isFaceSturdy(level, groundPos, Direction.UP) || !ground.getFluidState().isEmpty()) {
            return false;
        }
        for (int i = 0; i < REQUIRED_CLEARANCE_BLOCKS; i++) {
            BlockPos clearancePos = pos.above(i);
            BlockState state = level.getBlockState(clearancePos);
            if (!state.isAir() || !state.getFluidState().isEmpty()) {
                return false;
            }
        }
        double halfWidth = WIDTH * 0.5D;
        AABB box = new AABB(
                pos.getX() + 0.5D - halfWidth, pos.getY(), pos.getZ() + 0.5D - halfWidth,
                pos.getX() + 0.5D + halfWidth, pos.getY() + height, pos.getZ() + 0.5D + halfWidth
        );
        return level.noCollision(box) && !level.containsAnyLiquid(box);
    }

    public static boolean isOverworld(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD);
    }
}
