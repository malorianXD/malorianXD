package com.malorianxd.brassdiver.util;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Server-owned dynamic light beam for the diving helmet. */
public final class DivingSpotlight {
    public static final double RANGE = 12.0D;
    private static final Map<UUID, LightTrack> TRACKS = new HashMap<>();

    private DivingSpotlight() {
    }

    public static boolean toggle(ServerPlayer player) {
        ItemStack helmet = DivingArmorData.equippedHelmet(player);
        if (helmet == null) {
            clear(player);
            return false;
        }
        boolean enabled = !DivingArmorData.isSpotlightEnabled(helmet);
        DivingArmorData.setSpotlightEnabled(helmet, enabled);
        player.getInventory().setChanged();
        if (enabled) {
            update(player, true);
        } else {
            clear(player);
        }
        return true;
    }

    public static void update(ServerPlayer player) {
        update(player, false);
    }

    private static void update(ServerPlayer player, boolean force) {
        ItemStack helmet = DivingArmorData.equippedHelmet(player);
        if (helmet == null || !DivingArmorData.isSpotlightEnabled(helmet)
                || !player.isAlive() || player.isSpectator() || !(player.level instanceof ServerLevel)) {
            clear(player);
            return;
        }
        ServerLevel level = (ServerLevel) player.level;
        LightTrack track = TRACKS.get(player.getUUID());
        if (track != null && track.level != level) {
            clear(player);
            track = null;
        }
        if (!force && track != null && player.tickCount % 3 != 0) {
            return;
        }
        if (track == null) {
            track = new LightTrack(level);
            TRACKS.put(player.getUUID(), track);
        }
        Map<BlockPos, Integer> desired = computeBeam(level, player.getEyePosition(),
                player.getViewVector(1.0F), player);
        removeMissing(track, desired);
        for (Map.Entry<BlockPos, Integer> entry : desired.entrySet()) {
            place(track, entry.getKey(), entry.getValue());
        }
    }

    /** Returns only positions before the first solid collision, at most six. */
    public static Map<BlockPos, Integer> computeBeam(ServerLevel level, Vec3 eye, Vec3 look,
                                                      ServerPlayer player) {
        Map<BlockPos, Integer> result = new LinkedHashMap<>();
        Vec3 direction = look.lengthSqr() < 1.0E-8D ? new Vec3(0.0D, 0.0D, 1.0D) : look.normalize();
        Vec3 end = eye.add(direction.scale(RANGE));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double distance = hit.getType() == HitResult.Type.MISS
                ? RANGE : Math.max(0.0D, eye.distanceTo(hit.getLocation()) - 0.20D);
        for (double sample = 1.5D; sample <= distance; sample += 2.0D) {
            Vec3 point = eye.add(direction.scale(sample));
            BlockPos pos = new BlockPos(point.x, point.y, point.z);
            int light = Math.max(8, 15 - (int) Math.round(sample * 7.0D / RANGE));
            result.putIfAbsent(pos, light);
        }
        return result;
    }

    private static void removeMissing(LightTrack track, Map<BlockPos, Integer> desired) {
        Iterator<Map.Entry<BlockPos, LightState>> iterator = track.lights.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, LightState> entry = iterator.next();
            if (!desired.containsKey(entry.getKey())) {
                restore(track.level, entry.getKey(), entry.getValue());
                iterator.remove();
            }
        }
    }

    private static void place(LightTrack track, BlockPos pos, int lightLevel) {
        BlockState current = track.level.getBlockState(pos);
        LightState previous = track.lights.get(pos);
        boolean ownLight = previous != null && matches(current, previous);
        if (previous != null && !ownLight) {
            // Something else replaced our light; never overwrite that edit or
            // restore an obsolete block over it during cleanup.
            track.lights.remove(pos);
            previous = null;
        }
        BlockState original = previous == null ? current : previous.original;
        boolean water = original.getFluidState().is(net.minecraft.tags.FluidTags.WATER);
        if (!ownLight && !current.isAir() && !current.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
            return;
        }
        BlockState replacement = Blocks.LIGHT.defaultBlockState()
                .setValue(LightBlock.LEVEL, lightLevel)
                .setValue(LightBlock.WATERLOGGED, water);
        if (!current.equals(replacement)) {
            track.level.setBlock(pos, replacement, 3);
        }
        track.lights.put(pos, new LightState(original, lightLevel, water));
    }

    public static void clear(ServerPlayer player) {
        LightTrack track = TRACKS.remove(player.getUUID());
        if (track == null) {
            return;
        }
        for (Map.Entry<BlockPos, LightState> entry : track.lights.entrySet()) {
            restore(track.level, entry.getKey(), entry.getValue());
        }
        track.lights.clear();
    }

    public static void clearAll() {
        for (LightTrack track : TRACKS.values()) {
            for (Map.Entry<BlockPos, LightState> entry : track.lights.entrySet()) {
                restore(track.level, entry.getKey(), entry.getValue());
            }
            track.lights.clear();
        }
        TRACKS.clear();
    }

    @Nullable
    public static BlockPos getTrackedPosition(ServerPlayer player) {
        LightTrack track = TRACKS.get(player.getUUID());
        if (track == null || track.lights.isEmpty()) {
            return null;
        }
        return track.lights.keySet().iterator().next();
    }

    private static void restore(ServerLevel level, BlockPos pos, LightState state) {
        BlockState current = level.getBlockState(pos);
        if (matches(current, state)) {
            level.setBlock(pos, state.original, 3);
        }
    }

    private static boolean matches(BlockState state, LightState expected) {
        return state.is(Blocks.LIGHT)
                && state.getValue(LightBlock.LEVEL) == expected.level
                && state.getValue(LightBlock.WATERLOGGED) == expected.waterlogged;
    }

    private static final class LightTrack {
        private final ServerLevel level;
        private final Map<BlockPos, LightState> lights = new LinkedHashMap<>();

        private LightTrack(ServerLevel level) {
            this.level = level;
        }
    }

    private static final class LightState {
        private final BlockState original;
        private final int level;
        private final boolean waterlogged;

        private LightState(BlockState original, int level, boolean waterlogged) {
            this.original = original;
            this.level = level;
            this.waterlogged = waterlogged;
        }
    }
}
