package com.malorianxd.brassdiver.entity;

import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModSounds;
import com.malorianxd.brassdiver.spawner.SpringLoadedOldManDirector;
import com.malorianxd.brassdiver.spawner.SpringLoadedOldManSpawnRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.UUID;

/** A unique, director-owned mechanical night stalker. */
public class SpringLoadedOldManEntity extends Monster {
    public static final float WIDTH = 1.2F;
    public static final float STANDING_HEIGHT = 6.5F;
    public static final float FOLDED_HEIGHT = 2.5F;
    public static final float WINDUP_HEIGHT = 5.0F;
    public static final float TRAVERSAL_STEP_HEIGHT = 1.0F;
    public static final float MAX_HEALTH = 100.0F;
    public static final float ARMOR = 4.0F;
    public static final float KNOCKBACK_RESISTANCE = 0.5F;
    public static final float CLAW_DAMAGE = 9.0F;
    public static final float DASH_DAMAGE = 14.0F;
    public static final int RELEASE_TICKS = 30;
    public static final int WINDUP_TICKS = 30;
    public static final int STUN_TICKS = 50;
    public static final int DASH_TICKS = 20;
    public static final int DASH_COOLDOWN_TICKS = 240;
    public static final int TARGET_LOSS_TICKS = 1_200;
    private static final int TARGET_SCAN_TICKS = 20;
    private static final double TARGET_SCAN_RANGE = 100.0D;
    private static final double BASE_SPEED = 0.32D;
    private static final double DIRECT_FOLDED_RANGE = 24.0D;
    private static final double[] FOLDED_DESTINATION_OFFSETS = {
            0.0D, 0.25D, -0.25D, 0.5D, -0.5D, 0.75D, -0.75D, 1.0D, -1.0D
    };
    private static final double DASH_SPEED = 0.75D;
    private static final double DASH_DISTANCE = 15.0D;
    private static final int LEAP_TICKS = 34;
    private static final double LEAP_DISTANCE = 7.0D;
    private static final double LEAP_ARC_HEIGHT = 4.5D;
    private static final double MAX_LEAP_STEP = 0.75D;
    private static final int LEAP_BLOCKED_STUN_TICKS = 8;
    private static final float DEG_TO_RAD = (float) Math.PI / 180.0F;

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE_TICK =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_TENSION =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_FOLD =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CROUCH =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_VISOR_FLASH =
            SynchedEntityData.defineId(SpringLoadedOldManEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID targetUUID;
    private boolean directorManaged;
    private boolean observationRelocationPending;
    private int unseenTicks;
    private int lostTicks;
    private int dashCooldown;
    private int leapCooldown;
    private int clawCooldown;
    private int ambientCooldown = 80;
    private int scrapeCooldown;
    private double dashRemaining;
    private Vec3 dashDirection = Vec3.ZERO;
    private Vec3 leapStart = Vec3.ZERO;
    private Vec3 leapDirection = Vec3.ZERO;
    private double leapForward;
    private double leapEndY;
    private int leapBlockedTicks;
    private boolean dashHit;
    private boolean leapStruck;
    private double stepDistance;
    private double lastX;
    private double lastZ;
    private boolean foldLatch;
    private int foldCheckCooldown;
    private float foldOld;
    private float crouchOld;

    public SpringLoadedOldManEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        // Forge uses this value in Entity.move, MoveControl and WalkNodeEvaluator.
        // A one-block vault still requires the raised collision box to fit.
        this.maxUpStep = TRAVERSAL_STEP_HEIGHT;
        this.lastX = this.getX();
        this.lastZ = this.getZ();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, BASE_SPEED)
                .add(Attributes.ATTACK_DAMAGE, CLAW_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 100.0D)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_STATE, State.OBSERVE.id);
        this.entityData.define(DATA_STATE_TICK, 0);
        this.entityData.define(DATA_TENSION, 0.0F);
        this.entityData.define(DATA_FOLD, 0.0F);
        this.entityData.define(DATA_CROUCH, 0.0F);
        this.entityData.define(DATA_VISOR_FLASH, false);
    }

    @Override
    protected void registerGoals() {
        // All aggression and movement are explicit states below. In particular,
        // no NearestAttackableTargetGoal is installed during STATE_OBSERVE.
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(WIDTH, this.getCollisionHeight());
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return dimensions.height * 0.86F;
    }

    private float getCollisionHeight() {
        float folded = Mth.lerp(this.getFold(), STANDING_HEIGHT, FOLDED_HEIGHT);
        return Mth.lerp(this.getCrouch(), folded, Math.min(folded, WINDUP_HEIGHT));
    }

    @Override
    public void tick() {
        this.foldOld = this.getFold();
        this.crouchOld = this.getCrouch();
        super.tick();
        if (this.level.isClientSide || !(this.level instanceof ServerLevel level)) {
            return;
        }
        int stateAtStart = this.getState().id;
        this.tickServer(level);
        if (this.getState().id == stateAtStart) {
            this.entityData.set(DATA_STATE_TICK, this.getStateTick() + 1);
        }
        this.updateStepSound();
        this.lastX = this.getX();
        this.lastZ = this.getZ();
    }

    private void tickServer(ServerLevel level) {
        // Game mode can change while the old man is already hunting. Drop an
        // ignored target immediately instead of letting a dash or claw finish.
        if (this.disengageIgnoredTarget(level)) {
            this.updatePosture(level, null);
            return;
        }
        if (this.dashCooldown > 0) {
            this.dashCooldown--;
        }
        if (this.leapCooldown > 0) {
            this.leapCooldown--;
        }
        if (this.clawCooldown > 0) {
            this.clawCooldown--;
        }
        if (this.ambientCooldown > 0) {
            this.ambientCooldown--;
        }
        if (this.scrapeCooldown > 0) {
            this.scrapeCooldown--;
        }
        if (this.foldCheckCooldown > 0) {
            this.foldCheckCooldown--;
        }

        Player player = this.resolveTarget();
        State state = this.getState();
        if (state != State.WAITING && player == null && this.targetUUID == null) {
            // An ignored creative/spectator target must not leave a combat state
            // spinning forever. Empty observation instead retries acquisition.
            if (state != State.OBSERVE) {
                this.beginObservation(null);
                state = State.OBSERVE;
            }
            if (this.tickCount % TARGET_SCAN_TICKS == 0) {
                player = this.findNearestValidPlayer(level, TARGET_SCAN_RANGE);
                if (player != null) {
                    this.beginObservation(player);
                }
            }
        }
        if (state == State.WAITING) {
            this.tickWaiting(level, player);
            this.updatePosture(level, player);
            return;
        }
        // The loss timer belongs to a previously acquired UUID. With no UUID
        // there is no stale target to wait for, so keep scanning instead of
        // entering a director wait that could never acquire anybody.
        if (this.targetUUID != null && this.tickTargetLoss(level, player)) {
            this.updatePosture(level, player);
            return;
        }
        if (state == State.OBSERVE) {
            this.tickObserve(level, player);
        } else if (state == State.RELEASING) {
            this.tickRelease(player);
        } else if (state == State.HUNT) {
            this.tickHunt(level, player);
        } else if (state == State.WINDUP) {
            this.tickWindup(player);
        } else if (state == State.DASH) {
            this.tickDash(level, player);
        } else if (state == State.LEAP) {
            this.tickLeap(level, player);
        } else if (state == State.STUNNED) {
            this.tickStunned(player);
        }
        this.updatePosture(level, player);
        this.tickAmbient(level);
    }

    private void tickObserve(ServerLevel level, @Nullable Player player) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.superSetTarget(null);
        if (player == null) {
            return;
        }
        this.facePlayer(player);
        if (this.observationRelocationPending && this.getStateTick() % 40 == 0) {
            BlockPos observation = SpringLoadedOldManSpawnRules.findObservationPosition(
                    level, player, level.random);
            if (observation != null) {
                this.setPos(observation.getX() + 0.5D, observation.getY(), observation.getZ() + 0.5D);
                this.observationRelocationPending = false;
                this.unseenTicks = 0;
                this.facePlayer(player);
            }
        }

        boolean outside = SpringLoadedOldManSpawnRules.isOutsideView(player, this.position())
                || !SpringLoadedOldManSpawnRules.hasDirectLineOfSight(level, player, this.getEyePosition());
        if (outside) {
            this.unseenTicks++;
        } else {
            this.unseenTicks = 0;
        }
        if (this.unseenTicks > 200) {
            BlockPos closer = SpringLoadedOldManSpawnRules.findCloserBlindPosition(
                    level, player, this.position(), level.random);
            if (closer != null) {
                // Deliberately no sound, particles, or director notification.
                this.setPos(closer.getX() + 0.5D, closer.getY(), closer.getZ() + 0.5D);
                this.setDeltaMovement(Vec3.ZERO);
            }
            this.unseenTicks = 0;
        }

        boolean eyeContact = this.isDirectEyeContact(level, player);
        float tension = this.getTension() + (1.0F + (eyeContact ? 25.0F : 0.0F)) / 20.0F;
        if (this.distanceTo(player) <= 16.0D) {
            tension = 100.0F;
        }
        this.setTension(tension);
        if (this.getTension() >= 100.0F) {
            this.beginRelease();
        }
    }

    private void tickRelease(@Nullable Player player) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        this.superSetTarget(null);
        this.entityData.set(DATA_VISOR_FLASH, true);
        if (player != null) {
            this.facePlayer(player);
        }
        if (this.getStateTick() >= RELEASE_TICKS) {
            this.beginHunt(player);
        }
    }

    private void tickHunt(ServerLevel level, @Nullable Player player) {
        if (player == null) {
            return;
        }
        this.superSetTarget(player);
        this.getLookControl().setLookAt(player, 35.0F, 35.0F);
        double distance = this.distanceTo(player);
        double vertical = player.getY() - this.getY();
        double horizontal = Math.sqrt(Math.max(0.0D, this.distanceToSqr(player) - vertical * vertical));

        if (vertical >= 3.0D && vertical <= 7.0D && horizontal <= LEAP_DISTANCE
                && this.leapCooldown <= 0 && this.hasLineOfSight(player)) {
            this.beginLeap(player);
            return;
        }
        if (distance >= 10.0D && distance <= 22.0D && this.dashCooldown <= 0
                && this.hasLineOfSight(player)) {
            this.beginWindup(player);
            return;
        }
        if (distance <= 2.8D && Math.abs(vertical) <= 3.0D && this.clawCooldown <= 0) {
            this.clawCooldown = 20;
            this.swing(InteractionHand.MAIN_HAND);
            this.doHurtTarget(player);
            return;
        }
        double speed = this.getFold() > 0.5F ? 0.6D : 1.0D;
        Vec3 foldedDestination = this.foldLatch ? this.findFoldedDirectDestination(player) : null;
        if (foldedDestination != null) {
            // Wide mobs otherwise get centered on path nodes and routed around
            // a two-block opening even when their actual box fits between its
            // columns. Use the closest validated destination beside the player
            // rather than requiring the player to stand at a perfect alignment.
            this.getNavigation().stop();
            this.getMoveControl().setWantedPosition(
                    foldedDestination.x, foldedDestination.y, foldedDestination.z, speed);
        } else if (this.tickCount % 10 == 0 || this.getNavigation().isDone()) {
            this.getNavigation().moveTo(player, speed);
        }
        if (this.getFold() > 0.5F && this.scrapeCooldown <= 0) {
            this.scrapeCooldown = 18;
            this.playOldManSound(ModSounds.OLD_MAN_SCRAPE.get(), 1.4F, 0.62F);
            this.spawnCrawlParticles(level);
        }
    }

    private void tickWindup(@Nullable Player player) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (player != null) {
            this.facePlayer(player);
        }
        if (this.getStateTick() >= WINDUP_TICKS) {
            this.startDash(player);
        }
    }

    private void tickDash(ServerLevel level, @Nullable Player player) {
        this.getNavigation().stop();
        if (isValidPlayerTarget(player) && !this.dashHit && this.distanceTo(player) <= 1.8D) {
            this.dashHit = true;
            if (player.hurt(DamageSource.mobAttack(this), DASH_DAMAGE)) {
                Vec3 knockback = this.dashDirection.scale(1.8D).add(0.0D, 0.65D, 0.0D);
                player.setDeltaMovement(player.getDeltaMovement().add(knockback));
                player.hurtMarked = true;
            }
            this.finishDash();
            return;
        }
        double stepLength = Math.min(DASH_SPEED, this.dashRemaining);
        Vec3 requested = this.dashDirection.scale(stepLength);
        double oldX = this.getX();
        double oldZ = this.getZ();
        this.horizontalCollision = false;
        this.move(MoverType.SELF, requested);
        double actual = Math.sqrt((this.getX() - oldX) * (this.getX() - oldX)
                + (this.getZ() - oldZ) * (this.getZ() - oldZ));
        this.dashRemaining -= stepLength;
        this.setDeltaMovement(Vec3.ZERO);
        if (this.horizontalCollision || actual < stepLength * 0.35D) {
            this.beginStun();
        } else if (this.dashRemaining <= 0.001D) {
            this.finishDash();
        }
    }

    private void tickLeap(ServerLevel level, @Nullable Player player) {
        this.getNavigation().stop();
        int tick = this.getStateTick();
        float progress = Mth.clamp((float) tick / LEAP_TICKS, 0.0F, 1.0F);
        double forward = this.leapForward * progress;
        double landingRise = this.leapEndY - this.leapStart.y;
        double height = landingRise * progress + Math.sin(progress * Math.PI) * LEAP_ARC_HEIGHT;
        Vec3 desired = this.leapStart.add(this.leapDirection.scale(forward)).add(0.0D, height, 0.0D);
        // A blocked horizontal axis must not create an ever-growing catch-up
        // teleport on the next tick. Vertical motion continues so a low ledge
        // can be cleared instead of instantly turning every vault into a stun.
        Vec3 step = limitLength(desired.subtract(this.position()), MAX_LEAP_STEP);
        this.verticalCollision = false;
        this.move(MoverType.SELF, new Vec3(0.0D, step.y, 0.0D));
        boolean hitCeiling = this.verticalCollision && step.y > 0.0D;
        double oldX = this.getX();
        double oldZ = this.getZ();
        this.horizontalCollision = false;
        this.move(MoverType.SELF, new Vec3(step.x, 0.0D, step.z));
        double actual = Math.sqrt((this.getX() - oldX) * (this.getX() - oldX)
                + (this.getZ() - oldZ) * (this.getZ() - oldZ));
        this.setDeltaMovement(Vec3.ZERO);
        if (!this.leapStruck && progress >= 0.42F && progress <= 0.62F && player != null
                && this.distanceTo(player) <= 3.0D) {
            this.leapStruck = true;
            this.swing(InteractionHand.MAIN_HAND);
            this.doHurtTarget(player);
        }
        if (hitCeiling) {
            this.beginStun();
            return;
        }
        if (this.horizontalCollision) {
            this.leapBlockedTicks++;
        } else if (actual > 1.0E-4D || step.horizontalDistanceSqr() < 1.0E-8D) {
            this.leapBlockedTicks = 0;
        }
        if (this.leapBlockedTicks >= LEAP_BLOCKED_STUN_TICKS) {
            this.beginStun();
        } else if (tick >= LEAP_TICKS) {
            this.setNoGravity(false);
            this.beginHunt(player);
        }
    }

    private void tickStunned(@Nullable Player player) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.getStateTick() >= STUN_TICKS) {
            this.setNoGravity(false);
            this.beginHunt(player);
        }
    }

    private void tickWaiting(ServerLevel level, @Nullable Player player) {
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
        // Director-owned waiting is ended only by its persisted relocation
        // deadline. A manual summon may resume if its player comes back.
        if (!this.directorManaged && player != null && this.distanceTo(player) <= 100.0D) {
            this.beginObservation(player);
        }
    }

    /** Returns true when the director took ownership of a waiting relocation. */
    private boolean tickTargetLoss(ServerLevel level, @Nullable Player player) {
        boolean lost = player == null || this.distanceTo(player) > 100.0D;
        if (lost) {
            this.lostTicks++;
        } else {
            this.lostTicks = 0;
        }
        if (this.lostTicks >= TARGET_LOSS_TICKS) {
            if (this.directorManaged) {
                SpringLoadedOldManDirector.get(level).beginWaiting(this, level);
            } else {
                this.enterDirectorWaiting();
            }
            return true;
        }
        return false;
    }

    private void updatePosture(ServerLevel level, @Nullable Player player) {
        if (this.foldCheckCooldown <= 0 && (this.getState() == State.HUNT || this.foldLatch)) {
            this.foldCheckCooldown = 8;
            boolean obstacle = player != null && this.hasFoldableOverhead(player);
            if (obstacle) {
                this.foldLatch = true;
            } else if (this.foldLatch && this.canStandHere(player)) {
                this.foldLatch = false;
            }
        }
        float foldTarget = this.foldLatch ? 1.0F : 0.0F;
        float crouchTarget = this.getState() == State.WINDUP ? 1.0F
                : this.getState() == State.RELEASING ? 0.35F : 0.0F;
        float newFold = moveTowards(this.getFold(), foldTarget, 0.08F);
        float newCrouch = moveTowards(this.getCrouch(), crouchTarget, 0.10F);
        if (newFold != this.getFold()) {
            this.entityData.set(DATA_FOLD, newFold);
            this.refreshDimensions();
        }
        if (newCrouch != this.getCrouch()) {
            this.entityData.set(DATA_CROUCH, newCrouch);
            this.refreshDimensions();
        }
    }

    private boolean hasFoldableOverhead(Player player) {
        Vec3 direction = player.position().subtract(this.position());
        direction = new Vec3(direction.x, 0.0D, direction.z);
        if (direction.lengthSqr() < 1.0E-8D) {
            return false;
        }
        direction = direction.normalize();
        // A raised entrance collides with a folded box at the old feet Y even
        // when the same box fits after a one-block vault. Test both levels.
        return this.hasFoldableOverhead(direction, 0.0D)
                || this.hasFoldableOverhead(direction, TRAVERSAL_STEP_HEIGHT);
    }

    private boolean hasFoldableOverhead(Vec3 direction, double baseOffset) {
        double baseY = this.getY() + baseOffset;
        Vec3 forward = direction.scale(1.4D);
        AABB standing = this.makeVerticalBox(baseY, STANDING_HEIGHT).expandTowards(forward);
        AABB folded = this.makeVerticalBox(baseY, FOLDED_HEIGHT).expandTowards(forward);
        if (this.level.noCollision(standing) || !this.level.noCollision(folded)) {
            return false;
        }
        BlockPos min = new BlockPos(Math.floor(standing.minX), Math.floor(baseY + FOLDED_HEIGHT),
                Math.floor(standing.minZ));
        BlockPos max = new BlockPos(Math.floor(standing.maxX), Math.floor(baseY + STANDING_HEIGHT),
                Math.floor(standing.maxZ));
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = this.level.getBlockState(pos);
            if (!state.isAir() && isFoldObstacleHeight(pos.getY() - baseY)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Vec3 findFoldedDirectDestination(Player player) {
        if (!this.onGround) {
            return null;
        }
        double dx = player.getX() - this.getX();
        double dy = player.getY() - this.getY();
        double dz = player.getZ() - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-8D || horizontal > DIRECT_FOLDED_RANGE + 1.0D
                || Math.abs(dy) > TRAVERSAL_STEP_HEIGHT + 0.001D) {
            return null;
        }
        double perpendicularX = -dz / horizontal;
        double perpendicularZ = dx / horizontal;
        for (double offset : FOLDED_DESTINATION_OFFSETS) {
            Vec3 candidate = player.position().add(
                    perpendicularX * offset, 0.0D, perpendicularZ * offset);
            if (this.canWalkFoldedRoute(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean canWalkFoldedRoute(Vec3 target) {
        double dx = target.x - this.getX();
        double dy = target.y - this.getY();
        double dz = target.z - this.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 1.0E-8D || horizontal > DIRECT_FOLDED_RANGE
                || Math.abs(dy) > TRAVERSAL_STEP_HEIGHT + 0.001D) {
            return false;
        }
        double lowY = Math.min(this.getY(), target.y);
        double highY = Math.max(this.getY(), target.y);
        int steps = Math.max(1, Mth.ceil(horizontal / 0.35D));
        for (int i = 0; i <= steps; i++) {
            double progress = (double) i / (double) steps;
            double x = this.getX() + dx * progress;
            double z = this.getZ() + dz * progress;
            boolean clear = this.hasFoldedFloorAt(x, lowY, z);
            if (!clear && highY != lowY) {
                clear = this.hasFoldedFloorAt(x, highY, z);
            }
            if (!clear) {
                return false;
            }
        }
        return true;
    }

    private boolean hasFoldedFloorAt(double x, double baseY, double z) {
        AABB folded = new AABB(x - WIDTH * 0.5D, baseY, z - WIDTH * 0.5D,
                x + WIDTH * 0.5D, baseY + FOLDED_HEIGHT, z + WIDTH * 0.5D);
        if (!this.level.noCollision(folded)) {
            return false;
        }
        int floorY = (int) Math.floor(baseY - 0.05D);
        BlockPos min = new BlockPos((int) Math.floor(folded.minX), floorY,
                (int) Math.floor(folded.minZ));
        BlockPos max = new BlockPos((int) Math.floor(folded.maxX - 1.0E-4D), floorY,
                (int) Math.floor(folded.maxZ - 1.0E-4D));
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = this.level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(this.level, pos);
            if (!shape.isEmpty()
                    && Math.abs(pos.getY() + shape.max(Direction.Axis.Y) - baseY) <= 0.06D) {
                return true;
            }
        }
        return false;
    }

    private boolean canStandHere(@Nullable Player player) {
        AABB tall = this.makeVerticalBox(this.getY(), STANDING_HEIGHT);
        if (player != null) {
            // Do not stand up on the threshold while the route ahead is low.
            tall = tall.expandTowards(this.horizontalDirection(player).scale(1.4D));
        }
        return this.onGround && this.level.noCollision(tall);
    }

    private AABB makeVerticalBox(double baseY, double height) {
        return new AABB(this.getX() - WIDTH * 0.5D, baseY, this.getZ() - WIDTH * 0.5D,
                this.getX() + WIDTH * 0.5D, baseY + height, this.getZ() + WIDTH * 0.5D);
    }

    public static boolean isFoldObstacleHeight(double height) {
        return height >= 2.5D && height <= 6.5D;
    }

    private static Vec3 limitLength(Vec3 vector, double maxLength) {
        double lengthSqr = vector.lengthSqr();
        if (lengthSqr <= maxLength * maxLength || lengthSqr < 1.0E-12D) {
            return vector;
        }
        return vector.scale(maxLength / Math.sqrt(lengthSqr));
    }

    private static float moveTowards(float current, float target, float amount) {
        if (current < target) {
            return Math.min(target, current + amount);
        }
        return Math.max(target, current - amount);
    }

    private boolean tickAmbient(ServerLevel level) {
        if (this.getState() != State.OBSERVE || this.ambientCooldown > 0) {
            return false;
        }
        this.ambientCooldown = 100 + level.random.nextInt(61);
        // Volume 2 gives a useful 25-block observation radius without making
        // the initial blind spawn a global sound event.
        this.playOldManSound(ModSounds.OLD_MAN_AMBIENT.get(), 2.0F, 0.58F);
        return true;
    }

    private void updateStepSound() {
        if (this.level.isClientSide || this.getState() == State.WAITING) {
            return;
        }
        double dx = this.getX() - this.lastX;
        double dz = this.getZ() - this.lastZ;
        double moved = Math.sqrt(dx * dx + dz * dz);
        if (moved > 8.0D) {
            this.stepDistance = 0.0D;
            return;
        }
        this.stepDistance += moved;
        double stride = this.getFold() > 0.5F ? 1.25D : 2.0D;
        if (this.stepDistance >= stride) {
            this.stepDistance = 0.0D;
            this.playOldManSound(ModSounds.OLD_MAN_STEP.get(), this.getFold() > 0.5F ? 0.8F : 1.5F, 0.52F);
        }
    }

    private void spawnCrawlParticles(ServerLevel level) {
        for (int i = 0; i < 5; i++) {
            double x = this.getX() + (level.random.nextDouble() - 0.5D) * 1.2D;
            double y = this.getY() + 0.15D + level.random.nextDouble() * 0.5D;
            double z = this.getZ() + (level.random.nextDouble() - 0.5D) * 1.2D;
            level.sendParticles(i == 0 ? ParticleTypes.LAVA : ParticleTypes.CRIT,
                    x, y, z, 1, 0.0D, 0.08D, 0.0D, 0.02D);
        }
    }

    private boolean isDirectEyeContact(ServerLevel level, Player player) {
        Vec3 direction = this.getEyePosition().subtract(player.getEyePosition());
        if (direction.lengthSqr() < 1.0E-8D) {
            return false;
        }
        double dot = player.getViewVector(1.0F).dot(direction.normalize());
        return dot > Math.cos(15.0D * DEG_TO_RAD)
                && SpringLoadedOldManSpawnRules.hasDirectLineOfSight(level, player, this.getEyePosition());
    }

    private void facePlayer(Player player) {
        double dx = player.getX() - this.getX();
        double dz = player.getZ() - this.getZ();
        if (dx * dx + dz * dz < 1.0E-8D) {
            return;
        }
        float yaw = (float) (Mth.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        this.setYRot(yaw);
        this.yHeadRot = yaw;
        this.yBodyRot = yaw;
        double vertical = player.getEyePosition().y - this.getEyePosition().y;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        this.setXRot((float) (-Mth.atan2(vertical, horizontal) * 180.0D / Math.PI));
    }

    /** Creative and spectator players are observers, never valid prey. */
    public static boolean isValidPlayerTarget(@Nullable Player player) {
        return player != null && player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    /**
     * Clears a target that became creative/spectator after being acquired.
     * Offline and dead targets still use the normal persisted target-loss path.
     */
    private boolean disengageIgnoredTarget(ServerLevel level) {
        boolean cleared = false;
        if (this.getTarget() instanceof Player current && !isValidPlayerTarget(current)) {
            this.superSetTarget(null);
            cleared = true;
        }
        if (this.targetUUID == null) {
            if (cleared && this.getState() != State.WAITING) {
                this.beginObservation(null);
            }
            return cleared;
        }
        for (Player player : level.players()) {
            if (!player.getUUID().equals(this.targetUUID)
                    || (!player.isCreative() && !player.isSpectator())) {
                continue;
            }
            this.superSetTarget(null);
            this.targetUUID = null;
            this.lostTicks = 0;
            this.setTension(0.0F);
            this.entityData.set(DATA_VISOR_FLASH, false);
            if (this.getState() == State.WAITING) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
            } else {
                this.beginObservation(null);
            }
            return true;
        }
        return cleared;
    }

    @Nullable
    private Player resolveTarget() {
        if (this.targetUUID == null || !(this.level instanceof ServerLevel level)) {
            return null;
        }
        for (Player player : level.players()) {
            if (player.getUUID().equals(this.targetUUID) && isValidPlayerTarget(player)) {
                return player;
            }
        }
        return null;
    }

    @Nullable
    private Player findNearestValidPlayer(ServerLevel level, double range) {
        Player nearest = null;
        double nearestDistance = range * range;
        for (Player player : level.players()) {
            if (!isValidPlayerTarget(player)) {
                continue;
            }
            double distance = this.distanceToSqr(player);
            if (distance <= nearestDistance) {
                nearest = player;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    public void beginObservation(@Nullable Player player) {
        if (!isValidPlayerTarget(player)) {
            player = null;
        }
        this.targetUUID = player == null ? null : player.getUUID();
        this.setState(State.OBSERVE);
        this.setTension(0.0F);
        this.entityData.set(DATA_VISOR_FLASH, false);
        this.observationRelocationPending = player != null;
        this.unseenTicks = 0;
        this.lostTicks = 0;
        this.foldLatch = false;
        this.dashRemaining = 0.0D;
        this.setNoGravity(false);
        this.setInvisible(false);
        this.setSilent(false);
        this.getNavigation().stop();
        this.superSetTarget(null);
        if (player != null) {
            this.facePlayer(player);
        }
    }

    public void beginRelease() {
        if (this.getState() == State.RELEASING) {
            return;
        }
        this.setState(State.RELEASING);
        this.entityData.set(DATA_VISOR_FLASH, true);
        this.getNavigation().stop();
        this.superSetTarget(null);
        this.playOldManSound(ModSounds.OLD_MAN_RATCHET.get(), 1.8F, 0.55F);
        this.playOldManSound(ModSounds.OLD_MAN_SPRING_RELEASE.get(), 2.0F, 0.48F);
    }

    public void beginHunt(@Nullable Player player) {
        if (player != null && !isValidPlayerTarget(player)) {
            this.beginObservation(null);
            return;
        }
        if (player == null) {
            if (this.targetUUID == null) {
                this.beginObservation(null);
            } else {
                // Keep the UUID while the target is temporarily unavailable;
                // the common target-loss path owns the subsequent waiting state.
                this.setState(State.HUNT);
                this.superSetTarget(null);
            }
            return;
        }
        this.targetUUID = player.getUUID();
        this.setState(State.HUNT);
        this.entityData.set(DATA_VISOR_FLASH, false);
        this.setInvisible(false);
        this.setSilent(false);
        this.lostTicks = 0;
        this.superSetTarget(player);
    }

    private void beginWindup(Player player) {
        if (!isValidPlayerTarget(player)) {
            this.beginObservation(null);
            return;
        }
        this.targetUUID = player.getUUID();
        this.setState(State.WINDUP);
        this.dashCooldown = DASH_COOLDOWN_TICKS;
        this.dashDirection = horizontalDirection(player);
        this.getNavigation().stop();
        this.playOldManSound(ModSounds.OLD_MAN_RATCHET.get(), 1.8F, 0.48F);
    }

    private void startDash(@Nullable Player player) {
        if (player != null && !isValidPlayerTarget(player)) {
            this.beginObservation(null);
            return;
        }
        if (player == null) {
            this.beginHunt(null);
            return;
        }
        this.dashDirection = horizontalDirection(player);
        this.dashRemaining = DASH_DISTANCE;
        this.dashHit = false;
        this.setState(State.DASH);
        this.setNoGravity(true);
        this.playOldManSound(ModSounds.OLD_MAN_SPRING_RELEASE.get(), 2.2F, 0.42F);
    }

    private void finishDash() {
        this.dashRemaining = 0.0D;
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.beginHunt(this.resolveTarget());
    }

    private void beginLeap(Player player) {
        if (!isValidPlayerTarget(player)) {
            this.beginObservation(null);
            return;
        }
        Vec3 offset = player.position().subtract(this.position());
        double horizontal = Math.sqrt(offset.x * offset.x + offset.z * offset.z);
        this.leapStart = this.position();
        this.leapDirection = horizontalDirection(player);
        this.leapForward = Math.min(LEAP_DISTANCE, horizontal);
        this.leapEndY = player.getY();
        this.leapBlockedTicks = 0;
        this.leapStruck = false;
        this.leapCooldown = 100;
        this.setState(State.LEAP);
        this.setNoGravity(true);
        this.playOldManSound(ModSounds.OLD_MAN_SPRING_RELEASE.get(), 1.5F, 0.60F);
    }

    public void beginStun() {
        this.setState(State.STUNNED);
        this.dashRemaining = 0.0D;
        this.setNoGravity(false);
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        this.superSetTarget(null);
        this.playOldManSound(ModSounds.OLD_MAN_SCRAPE.get(), 2.0F, 0.38F);
        if (this.level instanceof ServerLevel level) {
            this.spawnCrawlParticles(level);
        }
    }

    public void enterDirectorWaiting() {
        this.setState(State.WAITING);
        this.getNavigation().stop();
        this.superSetTarget(null);
        this.setDeltaMovement(Vec3.ZERO);
        this.setInvisible(true);
        this.setSilent(true);
        this.entityData.set(DATA_VISOR_FLASH, false);
    }

    public void relocateTo(BlockPos pos, Player player) {
        this.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        this.setDeltaMovement(Vec3.ZERO);
        this.lastX = this.getX();
        this.lastZ = this.getZ();
        this.beginObservation(player);
    }

    private Vec3 horizontalDirection(Player player) {
        Vec3 direction = player.position().subtract(this.position());
        direction = new Vec3(direction.x, 0.0D, direction.z);
        if (direction.lengthSqr() < 1.0E-8D) {
            direction = new Vec3(this.getViewVector(1.0F).x, 0.0D, this.getViewVector(1.0F).z);
        }
        return direction.lengthSqr() < 1.0E-8D ? new Vec3(0.0D, 0.0D, 1.0D) : direction.normalize();
    }

    private void superSetTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        State state = this.getState();
        if (target instanceof Player player && !isValidPlayerTarget(player)) {
            if (player.getUUID().equals(this.targetUUID)) {
                this.targetUUID = null;
            }
            super.setTarget(null);
        } else if (state == State.OBSERVE || state == State.RELEASING || state == State.WAITING
                || state == State.STUNNED || !(target instanceof Player)) {
            super.setTarget(null);
        } else {
            super.setTarget(target);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (target instanceof Player player && !isValidPlayerTarget(player)) {
            return false;
        }
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity living) {
            Vec3 direction = living.position().subtract(this.position()).normalize();
            living.setDeltaMovement(living.getDeltaMovement().add(direction.x * 0.45D, 0.18D, direction.z * 0.45D));
            living.hurtMarked = true;
        }
        return hurt;
    }

    public static float modifyIncomingDamage(State state, float amount) {
        // Chosen spec option: the stunned opening is a damage multiplier.
        return state == State.STUNNED ? amount * 1.5F : amount;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, modifyIncomingDamage(this.getState(), amount));
    }

    @Override
    public void die(DamageSource source) {
        if (this.level instanceof ServerLevel level && SpringLoadedOldManSpawnRules.isOverworld(level)) {
            SpringLoadedOldManDirector.get(level).onEntityGone(this);
        }
        this.setNoGravity(false);
        super.die(source);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.level instanceof ServerLevel level && SpringLoadedOldManSpawnRules.isOverworld(level)
                && (reason == Entity.RemovalReason.KILLED || reason == Entity.RemovalReason.DISCARDED
                || reason == Entity.RemovalReason.CHANGED_DIMENSION)) {
            // UNLOADED_TO_CHUNK and UNLOADED_WITH_PLAYER deliberately retain
            // the director UUID so an unloaded unique mob cannot be duplicated.
            SpringLoadedOldManDirector.get(level).onEntityGone(this);
        }
        super.remove(reason);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.OLD_MAN_AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return this.getState() == State.OBSERVE ? 120 : 1_200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.OLD_MAN_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.OLD_MAN_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return this.getState() == State.OBSERVE ? 2.0F : 1.2F;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }

    private void playOldManSound(SoundEvent sound, float volume, float pitch) {
        if (!this.level.isClientSide) {
            this.level.playSound(null, this.blockPosition(), sound, SoundSource.HOSTILE, volume, pitch);
        }
    }

    private void setState(State state) {
        this.entityData.set(DATA_STATE, state.id);
        this.entityData.set(DATA_STATE_TICK, 0);
    }

    public State getState() {
        return State.byId(this.entityData.get(DATA_STATE));
    }

    public int getStateTick() {
        return this.entityData.get(DATA_STATE_TICK);
    }

    public float getStateProgress(float partialTick) {
        int duration = switch (this.getState()) {
            case RELEASING -> RELEASE_TICKS;
            case WINDUP -> WINDUP_TICKS;
            case DASH -> DASH_TICKS;
            case STUNNED -> STUN_TICKS;
            case LEAP -> LEAP_TICKS;
            default -> 1;
        };
        return Mth.clamp((this.getStateTick() + partialTick) / duration, 0.0F, 1.0F);
    }

    public float getTension() {
        return this.entityData.get(DATA_TENSION);
    }

    public void setTension(float tension) {
        this.entityData.set(DATA_TENSION, Mth.clamp(tension, 0.0F, 100.0F));
    }

    public float getFold() {
        return this.entityData.get(DATA_FOLD);
    }

    public float getFold(float partialTick) {
        return Mth.lerp(partialTick, this.foldOld, this.getFold());
    }

    public float getCrouch() {
        return this.entityData.get(DATA_CROUCH);
    }

    public float getCrouch(float partialTick) {
        return Mth.lerp(partialTick, this.crouchOld, this.getCrouch());
    }

    public boolean isVisorFlashing() {
        return this.entityData.get(DATA_VISOR_FLASH);
    }

    public float getVisorAlpha(float ageInTicks) {
        if (this.getState() == State.WAITING) {
            return 0.0F;
        }
        if (this.isVisorFlashing()) {
            return 0.75F + 0.25F * Mth.sin(ageInTicks * 1.7F);
        }
        return this.getState() == State.STUNNED ? 0.28F : 0.82F;
    }

    public String getAnimationName() {
        if (this.getState() == State.OBSERVE || this.getState() == State.WAITING) {
            return "idle_observe";
        }
        if (this.getState() == State.STUNNED) {
            return "stunned";
        }
        if (this.getState() == State.WINDUP || this.getState() == State.RELEASING) {
            return "windup_charge";
        }
        if (this.getState() == State.DASH) {
            return "dash_strike";
        }
        if (this.getState() == State.LEAP) {
            return "leap_strike";
        }
        if (this.getFold() > 0.5F) {
            return "crawl_folded";
        }
        double speed = this.getDeltaMovement().horizontalDistanceSqr();
        return speed > 0.04D ? "sprint_tall" : "walk_tall";
    }

    @Nullable
    public UUID getTargetUUID() {
        return this.targetUUID;
    }

    public boolean isDirectorManaged() {
        return this.directorManaged;
    }

    public void setDirectorManaged(boolean directorManaged) {
        this.directorManaged = directorManaged;
    }

    public int getDashCooldown() {
        return this.dashCooldown;
    }

    public int getLostTicks() {
        return this.lostTicks;
    }

    public int getUnseenTicks() {
        return this.unseenTicks;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("OldManState", this.getState().id);
        tag.putInt("OldManStateTick", this.getStateTick());
        tag.putFloat("OldManTension", this.getTension());
        tag.putFloat("OldManFold", this.getFold());
        tag.putFloat("OldManCrouch", this.getCrouch());
        tag.putBoolean("OldManVisorFlash", this.isVisorFlashing());
        tag.putBoolean("DirectorManaged", this.directorManaged);
        tag.putBoolean("ObservationRelocationPending", this.observationRelocationPending);
        tag.putInt("UnseenTicks", this.unseenTicks);
        tag.putInt("LostTicks", this.lostTicks);
        tag.putInt("DashCooldown", this.dashCooldown);
        tag.putInt("LeapCooldown", this.leapCooldown);
        tag.putInt("ClawCooldown", this.clawCooldown);
        tag.putDouble("DashRemaining", this.dashRemaining);
        tag.putDouble("DashX", this.dashDirection.x);
        tag.putDouble("DashZ", this.dashDirection.z);
        tag.putDouble("LeapX", this.leapStart.x);
        tag.putDouble("LeapY", this.leapStart.y);
        tag.putDouble("LeapZ", this.leapStart.z);
        tag.putDouble("LeapDirX", this.leapDirection.x);
        tag.putDouble("LeapDirZ", this.leapDirection.z);
        tag.putDouble("LeapForward", this.leapForward);
        tag.putDouble("LeapEndY", this.leapEndY);
        tag.putInt("LeapBlockedTicks", this.leapBlockedTicks);
        tag.putBoolean("FoldLatch", this.foldLatch);
        if (this.targetUUID != null) {
            tag.putUUID("OldManTargetUUID", this.targetUUID);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_STATE, State.byId(tag.getInt("OldManState")).id);
        this.entityData.set(DATA_STATE_TICK, tag.getInt("OldManStateTick"));
        this.entityData.set(DATA_TENSION, Mth.clamp(tag.getFloat("OldManTension"), 0.0F, 100.0F));
        this.entityData.set(DATA_FOLD, Mth.clamp(tag.getFloat("OldManFold"), 0.0F, 1.0F));
        this.entityData.set(DATA_CROUCH, Mth.clamp(tag.getFloat("OldManCrouch"), 0.0F, 1.0F));
        this.entityData.set(DATA_VISOR_FLASH, tag.getBoolean("OldManVisorFlash"));
        this.directorManaged = tag.getBoolean("DirectorManaged");
        this.observationRelocationPending = tag.getBoolean("ObservationRelocationPending");
        this.unseenTicks = tag.getInt("UnseenTicks");
        this.lostTicks = tag.getInt("LostTicks");
        this.dashCooldown = tag.getInt("DashCooldown");
        this.leapCooldown = tag.getInt("LeapCooldown");
        this.clawCooldown = tag.getInt("ClawCooldown");
        this.dashRemaining = tag.getDouble("DashRemaining");
        this.dashDirection = new Vec3(tag.getDouble("DashX"), 0.0D, tag.getDouble("DashZ"));
        this.leapStart = new Vec3(tag.getDouble("LeapX"), tag.getDouble("LeapY"), tag.getDouble("LeapZ"));
        this.leapDirection = new Vec3(tag.getDouble("LeapDirX"), 0.0D, tag.getDouble("LeapDirZ"));
        this.leapForward = tag.contains("LeapForward") ? tag.getDouble("LeapForward") : LEAP_DISTANCE;
        this.leapEndY = tag.contains("LeapEndY") ? tag.getDouble("LeapEndY") : this.leapStart.y;
        this.leapBlockedTicks = tag.getInt("LeapBlockedTicks");
        this.foldLatch = tag.getBoolean("FoldLatch");
        this.targetUUID = tag.hasUUID("OldManTargetUUID") ? tag.getUUID("OldManTargetUUID") : null;
        this.refreshDimensions();
    }

    public enum State {
        OBSERVE(0),
        HUNT(1),
        RELEASING(2),
        WINDUP(3),
        DASH(4),
        LEAP(5),
        STUNNED(6),
        WAITING(7);

        private final int id;

        State(int id) {
            this.id = id;
        }

        public static State byId(int id) {
            for (State state : values()) {
                if (state.id == id) {
                    return state;
                }
            }
            return OBSERVE;
        }
    }
}
