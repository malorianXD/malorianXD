package com.malorianxd.brassdiver.spawner;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.malorianxd.brassdiver.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Persistent Overworld director for the unique spring-loaded old man.
 *
 * <p>The UUID is an ownership record, not a loaded-entity cache. A chunk
 * unload therefore cannot make the director spawn a replacement. Only an
 * explicit death/discard/dimension removal releases the record and starts a
 * new grace period.</p>
 */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SpringLoadedOldManDirector extends SavedData {
    public static final String DATA_NAME = BrassDiverMod.MOD_ID + "_spring_loaded_old_man";
    public static final int GRACE_TICKS = 48_000;
    public static final int BASE_CHANCE_PERCENT = 35;
    public static final int MAX_CHANCE_PERCENT = 75;
    public static final int CHANCE_STEP_PERCENT = 10;
    public static final int NIGHT_WINDOW_START = 13_500;
    public static final int NIGHT_WINDOW_END = 18_000;
    public static final int WAITING_MIN_TICKS = 3 * 60 * 20;
    public static final int WAITING_MAX_TICKS = 5 * 60 * 20;
    private static final int DAY_TICKS = 24_000;
    private static final int RETRY_RELOCATION_TICKS = 100;

    private long realTicks;
    private long graceUntilTick = -1L;
    private int chancePercent = BASE_CHANCE_PERCENT;
    @Nullable
    private UUID activeEntityUUID;
    private long lastRollDay = Long.MIN_VALUE;
    private long scheduledDay = Long.MIN_VALUE;
    private int scheduledTime = -1;
    private boolean rollResolved;
    private int pendingSleepBonus;
    private long sleepHandledDay = Long.MIN_VALUE;
    private boolean waiting;
    private long relocationAtTick = -1L;
    @Nullable
    private UUID waitingTargetUUID;

    public SpringLoadedOldManDirector() {
    }

    private SpringLoadedOldManDirector(CompoundTag tag) {
        this.realTicks = tag.getLong("RealTicks");
        this.graceUntilTick = tag.contains("GraceUntilTick") ? tag.getLong("GraceUntilTick") : -1L;
        this.chancePercent = clampChance(tag.contains("ChancePercent")
                ? tag.getInt("ChancePercent") : BASE_CHANCE_PERCENT);
        this.activeEntityUUID = tag.hasUUID("ActiveEntityUUID") ? tag.getUUID("ActiveEntityUUID") : null;
        this.lastRollDay = tag.contains("LastRollDay") ? tag.getLong("LastRollDay") : Long.MIN_VALUE;
        this.scheduledDay = tag.contains("ScheduledDay") ? tag.getLong("ScheduledDay") : Long.MIN_VALUE;
        this.scheduledTime = tag.getInt("ScheduledTime");
        this.rollResolved = tag.getBoolean("RollResolved");
        this.pendingSleepBonus = Math.max(0, tag.getInt("PendingSleepBonus"));
        this.sleepHandledDay = tag.contains("SleepHandledDay") ? tag.getLong("SleepHandledDay") : Long.MIN_VALUE;
        this.waiting = tag.getBoolean("Waiting");
        this.relocationAtTick = tag.contains("RelocationAtTick") ? tag.getLong("RelocationAtTick") : -1L;
        this.waitingTargetUUID = tag.hasUUID("WaitingTargetUUID") ? tag.getUUID("WaitingTargetUUID") : null;
    }

    public static SpringLoadedOldManDirector fromNbt(CompoundTag tag) {
        return new SpringLoadedOldManDirector(tag);
    }

    public static SpringLoadedOldManDirector get(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            throw new IllegalStateException("Director requires a server level");
        }
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                SpringLoadedOldManDirector::fromNbt,
                SpringLoadedOldManDirector::new,
                DATA_NAME
        );
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("RealTicks", this.realTicks);
        tag.putLong("GraceUntilTick", this.graceUntilTick);
        tag.putInt("ChancePercent", this.chancePercent);
        if (this.activeEntityUUID != null) {
            tag.putUUID("ActiveEntityUUID", this.activeEntityUUID);
        }
        tag.putLong("LastRollDay", this.lastRollDay);
        tag.putLong("ScheduledDay", this.scheduledDay);
        tag.putInt("ScheduledTime", this.scheduledTime);
        tag.putBoolean("RollResolved", this.rollResolved);
        tag.putInt("PendingSleepBonus", this.pendingSleepBonus);
        tag.putLong("SleepHandledDay", this.sleepHandledDay);
        tag.putBoolean("Waiting", this.waiting);
        tag.putLong("RelocationAtTick", this.relocationAtTick);
        if (this.waitingTargetUUID != null) {
            tag.putUUID("WaitingTargetUUID", this.waitingTargetUUID);
        }
        return tag;
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && SpringLoadedOldManSpawnRules.isOverworld(level)) {
            get(level).initialize();
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER
                || !(event.level instanceof ServerLevel level)
                || !SpringLoadedOldManSpawnRules.isOverworld(level)) {
            return;
        }
        get(level).tick(level);
    }

    /** Claims only after Forge has accepted the entity join; duplicates are cancelled. */
    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof SpringLoadedOldManEntity entity)
                || !(event.getLevel() instanceof ServerLevel level)
                || !SpringLoadedOldManSpawnRules.isOverworld(level)) {
            return;
        }
        SpringLoadedOldManDirector director = get(level);
        director.initialize();
        if (director.activeEntityUUID != null && !director.activeEntityUUID.equals(entity.getUUID())) {
            event.setCanceled(true);
            return;
        }
        if (director.activeEntityUUID == null) {
            director.activeEntityUUID = entity.getUUID();
            director.clearWaiting();
            director.setDirty();
        }
        entity.setDirectorManaged(true);
        if (entity.getTargetUUID() == null) {
            Player nearest = findNearestValidPlayer(level, entity, 65.0D);
            if (nearest != null) {
                entity.beginObservation(nearest);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerSleep(PlayerSleepInBedEvent event) {
        if (event.getResultStatus() != null || !(event.getEntity().level instanceof ServerLevel level)
                || !SpringLoadedOldManSpawnRules.isOverworld(level)) {
            return;
        }
        get(level).onSleep(level);
    }

    private void initialize() {
        if (this.graceUntilTick < 0L) {
            this.graceUntilTick = this.realTicks + GRACE_TICKS;
            this.setDirty();
        }
    }

    /** Advances real server ticks, never the sleeping/skippable day clock. */
    public void tick(ServerLevel level) {
        this.initialize();
        this.realTicks++;
        // SavedData is written during normal world saves, not synchronously here.
        // Keeping the counter dirty makes a restart retain the exact real-tick gate.
        this.setDirty();

        if (this.activeEntityUUID != null) {
            SpringLoadedOldManEntity entity = this.findLoadedEntity(level);
            if (entity != null) {
                Entity.RemovalReason reason = entity.getRemovalReason();
                if (entity.isDeadOrDying() || reason == Entity.RemovalReason.KILLED
                        || reason == Entity.RemovalReason.DISCARDED
                        || reason == Entity.RemovalReason.CHANGED_DIMENSION) {
                    this.onEntityGone(entity);
                    return;
                }
            }
            if (entity != null && this.waiting && this.realTicks >= this.relocationAtTick) {
                this.relocateWaitingEntity(level, entity);
            }
            return;
        }
        if (this.realTicks < this.graceUntilTick) {
            return;
        }

        long day = Math.floorDiv(level.getDayTime(), DAY_TICKS);
        int time = (int) Math.floorMod(level.getDayTime(), DAY_TICKS);
        this.resolveAbandonedSchedule(day);
        if (this.scheduledDay != day) {
            if (time < NIGHT_WINDOW_START || time > NIGHT_WINDOW_END) {
                return;
            }
            this.scheduledDay = day;
            this.scheduledTime = NIGHT_WINDOW_START
                    + level.random.nextInt(NIGHT_WINDOW_END - NIGHT_WINDOW_START + 1);
            this.rollResolved = false;
            if (this.pendingSleepBonus > 0) {
                this.chancePercent = clampChance(this.chancePercent + this.pendingSleepBonus);
                this.pendingSleepBonus = 0;
            }
            this.setDirty();
        }
        if (!this.rollResolved && time >= this.scheduledTime) {
            this.resolveNightRoll(level, day);
        }
    }

    private void resolveAbandonedSchedule(long currentDay) {
        if (this.scheduledDay != Long.MIN_VALUE && this.scheduledDay < currentDay && !this.rollResolved) {
            // A time skip without a sleep event must not leave a permanent
            // unresolved schedule. It counts as a failed nightly check.
            this.chancePercent = clampChance(this.chancePercent + CHANCE_STEP_PERCENT);
            this.lastRollDay = this.scheduledDay;
            this.rollResolved = true;
            this.setDirty();
        }
    }

    private void resolveNightRoll(ServerLevel level, long day) {
        this.rollResolved = true;
        this.lastRollDay = day;
        boolean success = level.random.nextInt(100) < this.chancePercent;
        if (success) {
            // The roll, rather than subsequent terrain luck, owns the reset.
            this.chancePercent = BASE_CHANCE_PERCENT;
            this.trySpawn(level, level.random);
        } else {
            this.chancePercent = clampChance(this.chancePercent + CHANCE_STEP_PERCENT);
        }
        this.setDirty();
    }

    private void onSleep(ServerLevel level) {
        this.initialize();
        if (this.activeEntityUUID != null || this.realTicks < this.graceUntilTick) {
            return;
        }
        long day = Math.floorDiv(level.getDayTime(), DAY_TICKS);
        if (this.scheduledDay != day || this.sleepHandledDay == day) {
            return;
        }
        // Sleeping skips an unresolved check and grants exactly one bonus for
        // the next night. If the roll already failed, the two specified +10
        // effects can stack, still capped at 75%. Additional players/events
        // cannot stack the sleep bonus again that night.
        if (!this.rollResolved) {
            this.rollResolved = true;
            this.lastRollDay = day;
        }
        this.sleepHandledDay = day;
        this.pendingSleepBonus = Math.min(CHANCE_STEP_PERCENT,
                MAX_CHANCE_PERCENT - this.chancePercent);
        this.setDirty();
    }

    /** Selects a real Overworld player and attempts one director-owned spawn. */
    public boolean trySpawn(ServerLevel level, net.minecraft.util.RandomSource random) {
        if (this.activeEntityUUID != null || this.realTicks < this.graceUntilTick
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (SpringLoadedOldManEntity.isValidPlayerTarget(player)) {
                candidates.add(player);
            }
        }
        if (candidates.isEmpty()) {
            return false;
        }
        return this.trySpawnForPlayer(level, candidates.get(random.nextInt(candidates.size())), random);
    }

    public boolean trySpawnForPlayer(ServerLevel level, Player player, net.minecraft.util.RandomSource random) {
        if (this.activeEntityUUID != null || this.realTicks < this.graceUntilTick
                || !SpringLoadedOldManEntity.isValidPlayerTarget(player)
                || level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        BlockPos pos = SpringLoadedOldManSpawnRules.findBlindSpawn(level, player, random);
        if (pos == null) {
            return false;
        }
        SpringLoadedOldManEntity entity = new SpringLoadedOldManEntity(ModEntities.SPRING_LOADED_OLD_MAN.get(), level);
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        entity.setYRot(level.random.nextFloat() * 360.0F);
        entity.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
        entity.setDirectorManaged(true);
        if (!level.addFreshEntity(entity)) {
            this.abandonFailedClaim(entity.getUUID());
            return false;
        }
        if (this.activeEntityUUID == null) {
            this.activeEntityUUID = entity.getUUID();
            this.setDirty();
        }
        if (!this.activeEntityUUID.equals(entity.getUUID())) {
            entity.discard();
            return false;
        }
        entity.beginObservation(player);
        return true;
    }

    private void abandonFailedClaim(UUID uuid) {
        if (uuid.equals(this.activeEntityUUID)) {
            this.activeEntityUUID = null;
            this.clearWaiting();
            this.setDirty();
        }
    }

    /** Explicit death/removal starts grace; chunk unload never calls this path. */
    public void onEntityGone(SpringLoadedOldManEntity entity) {
        if (!entity.getUUID().equals(this.activeEntityUUID)) {
            return;
        }
        this.activeEntityUUID = null;
        this.clearWaiting();
        this.graceUntilTick = this.realTicks + GRACE_TICKS;
        this.scheduledDay = Long.MIN_VALUE;
        this.scheduledTime = -1;
        this.rollResolved = false;
        this.setDirty();
        entity.setDirectorManaged(false);
    }

    /** Keeps ownership and all night timers while the target is lost. */
    public void beginWaiting(SpringLoadedOldManEntity entity, ServerLevel level) {
        if (!entity.getUUID().equals(this.activeEntityUUID)) {
            return;
        }
        this.waiting = true;
        this.waitingTargetUUID = entity.getTargetUUID();
        int delay = WAITING_MIN_TICKS + level.random.nextInt(WAITING_MAX_TICKS - WAITING_MIN_TICKS + 1);
        this.relocationAtTick = this.realTicks + delay;
        this.setDirty();
        entity.enterDirectorWaiting();
    }

    private void relocateWaitingEntity(ServerLevel level, SpringLoadedOldManEntity entity) {
        ServerPlayer target = this.findPlayer(level, this.waitingTargetUUID);
        if (target == null) {
            // Old saves and creative disengagement can produce a wait with no
            // usable UUID. Prefer the saved target, but do not wait forever
            // when another eligible player is already nearby.
            target = findNearestValidPlayer(level, entity, SpringLoadedOldManSpawnRules.MAX_SPAWN_DISTANCE);
        }
        BlockPos pos = target == null ? null
                : SpringLoadedOldManSpawnRules.findBlindSpawn(level, target, level.random);
        if (target == null || pos == null) {
            this.relocationAtTick = this.realTicks + RETRY_RELOCATION_TICKS;
            this.setDirty();
            return;
        }
        entity.relocateTo(pos, target);
        this.clearWaiting();
        this.setDirty();
    }

    private void clearWaiting() {
        this.waiting = false;
        this.relocationAtTick = -1L;
        this.waitingTargetUUID = null;
    }

    @Nullable
    private SpringLoadedOldManEntity findLoadedEntity(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (server == null || this.activeEntityUUID == null) {
            return null;
        }
        for (ServerLevel other : server.getAllLevels()) {
            for (Entity entity : other.getAllEntities()) {
                if (entity.getUUID().equals(this.activeEntityUUID)
                        && entity instanceof SpringLoadedOldManEntity oldMan) {
                    return oldMan;
                }
            }
        }
        return null;
    }

    @Nullable
    private static ServerPlayer findNearestValidPlayer(ServerLevel level, SpringLoadedOldManEntity entity,
                                                        double range) {
        ServerPlayer nearest = null;
        double nearestDistance = range * range;
        for (ServerPlayer player : level.players()) {
            if (!SpringLoadedOldManEntity.isValidPlayerTarget(player)) {
                continue;
            }
            double distance = entity.distanceToSqr(player);
            if (distance <= nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    @Nullable
    private static ServerPlayer findPlayer(ServerLevel level, @Nullable UUID uuid) {
        if (uuid == null) {
            return null;
        }
        for (ServerPlayer player : level.players()) {
            if (player.getUUID().equals(uuid) && SpringLoadedOldManEntity.isValidPlayerTarget(player)) {
                return player;
            }
        }
        return null;
    }

    public static int chanceAfterFailure(int current) {
        return clampChance(current + CHANCE_STEP_PERCENT);
    }

    public static int chanceAfterSuccess() {
        return BASE_CHANCE_PERCENT;
    }

    private static int clampChance(int chance) {
        return Math.max(BASE_CHANCE_PERCENT, Math.min(MAX_CHANCE_PERCENT, chance));
    }

    @Nullable
    public UUID getActiveEntityUUID() {
        return this.activeEntityUUID;
    }

    public boolean hasActiveEntity() {
        return this.activeEntityUUID != null;
    }

    public int getChancePercent() {
        return this.chancePercent;
    }

    public long getRealTicks() {
        return this.realTicks;
    }

    public long getGraceUntilTick() {
        return this.graceUntilTick;
    }

    public long getLastRollDay() {
        return this.lastRollDay;
    }

    public long getScheduledDay() {
        return this.scheduledDay;
    }

    public int getScheduledTime() {
        return this.scheduledTime;
    }

    public boolean isRollResolved() {
        return this.rollResolved;
    }

    public int getPendingSleepBonus() {
        return this.pendingSleepBonus;
    }

    public boolean isWaiting() {
        return this.waiting;
    }

    public long getRelocationAtTick() {
        return this.relocationAtTick;
    }
}
