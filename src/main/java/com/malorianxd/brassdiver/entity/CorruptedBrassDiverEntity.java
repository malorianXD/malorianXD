package com.malorianxd.brassdiver.entity;

import com.malorianxd.brassdiver.BrassDiverCommonConfig;
import com.malorianxd.brassdiver.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The rare, overloaded Broken Spear variant.  The ordinary diver owns all
 * targeting and chain collision rules; this class only replaces the impulses,
 * the mid-range pressure attack and the corrupted presentation/effects.
 */
public class CorruptedBrassDiverEntity extends BrassDiverEntity {
    public static final int CHAIN_SHOCK_FIRE_SECONDS = 2;
    public static final double CHAIN_IMPULSE_HORIZONTAL = 1.35D;
    /** Requested lift before the hard ceiling below is applied. */
    public static final double CHAIN_IMPULSE_Y = 0.55D;
    public static final double CHAIN_IMPULSE_Y_CAP = 0.35D;

    public static final double SLAM_MIN_RANGE = 4.5D;
    public static final double SLAM_MAX_RANGE = 9.0D;
    public static final int SLAM_WINDUP_TICKS = 12;
    public static final int SLAM_MAX_DASH_TICKS = 10;
    public static final double SLAM_DASH_SPEED = 1.35D;
    public static final double SLAM_RADIUS = 3.5D;
    public static final float SLAM_DAMAGE = 10.0F;
    public static final double SLAM_LIFT = 0.45D;
    public static final int SLAM_BLINDNESS_TICKS = 60;
    public static final int SLAM_RECOVERY_TICKS = 18;

    private static final EntityDataAccessor<Integer> DATA_SLAM_PHASE =
            SynchedEntityData.defineId(CorruptedBrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SLAM_TICK =
            SynchedEntityData.defineId(CorruptedBrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TWITCH_TICKS =
            SynchedEntityData.defineId(CorruptedBrassDiverEntity.class, EntityDataSerializers.INT);

    @Nullable
    private LivingEntity slamTarget;
    private int dashTicks;
    private int hoseParticleCountdown;
    private int twitchCountdown;
    private int twitchTicks;
    @Nullable
    private BlockPos corruptedLightPos;

    public CorruptedBrassDiverEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.twitchCountdown = 60 + this.random.nextInt(41);
    }

    @Override
    protected double getConfiguredMaxHealth() {
        return BrassDiverCommonConfig.maxHealth(true);
    }

    @Override
    public float getHarpoonDamage() {
        return BrassDiverCommonConfig.harpoonDamage(true);
    }

    @Override
    protected SoundEvent getNoiseSound() {
        return ModSounds.CORRUPTED_AMBIENT.get();
    }

    @Override
    protected SoundEvent getChainHitSound() {
        return ModSounds.CORRUPTED_SLAM.get();
    }

    @Override
    protected SoundEvent getChainStrainSound() {
        return ModSounds.CORRUPTED_AMBIENT.get();
    }

    @Override
    protected SoundEvent getValveSound() {
        return ModSounds.CORRUPTED_AMBIENT.get();
    }

    @Override
    protected SoundEvent getCrushSound() {
        return ModSounds.CORRUPTED_SLAM.get();
    }

    @Override
    protected SoundEvent getHarpoonSound() {
        return ModSounds.CORRUPTED_SLAM.get();
    }

    @Override
    protected SoundEvent getBurstSound() {
        return ModSounds.CORRUPTED_SLAM.get();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return !this.isStalking() && !this.isPostKillDespawning() && this.getTarget() == null
                ? ModSounds.CORRUPTED_AMBIENT.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return !this.isStalking() && !this.isPostKillDespawning() && this.getTarget() == null
                ? 70 + this.random.nextInt(51) : 1200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.CORRUPTED_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.CORRUPTED_DEATH.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.45F + this.random.nextFloat() * 0.10F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // Do not call the base implementation: it would add the ordinary
        // diver's material step and HEAVY_STEP layer to this corrupted profile.
        this.playSound(ModSounds.CORRUPTED_STEP.get(), 1.5F, 0.48F);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SLAM_PHASE, SlamPhase.NONE.id);
        this.entityData.define(DATA_SLAM_TICK, 0);
        this.entityData.define(DATA_TWITCH_TICKS, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            return;
        }
        if (!this.isAlive()) {
            this.clearCorruptedLight();
            return;
        }
        this.tickTwitch();
        this.tickHoseParticles();
        this.updateCorruptedLight();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level.isClientSide) {
            if (this.isStalking() || this.isPostKillDespawning()) {
                this.clearSlamState();
            } else {
                this.tickOverpressureSlam();
            }
        }
    }

    @Override
    protected AttackType chooseAttack(double distance) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return AttackType.NONE;
        }
        LivingEntity target = this.getTarget();
        if (target instanceof Player && this.canTunnelGrab((Player) target)) {
            return AttackType.TUNNEL_GRAB;
        }
        // The old radial burst is not used in this band.  If the slam is still
        // cooling down, the ordinary harpoon remains available as a fallback.
        if (distance >= SLAM_MIN_RANGE && distance <= SLAM_MAX_RANGE) {
            if (this.burstCooldown <= 0) {
                return AttackType.OVERPRESSURE_SLAM;
            }
            if (this.harpoonCooldown <= 0) {
                return AttackType.HARPOON;
            }
            return AttackType.NONE;
        }
        return super.chooseAttack(distance);
    }

    @Override
    protected void playAttackStartSound(AttackType attack) {
        if (attack == AttackType.HARPOON) {
            return;
        }
        if (attack == AttackType.OVERPRESSURE_SLAM) {
            // A strained pressure leak is the windup cue; the impact uses the
            // dedicated corrupted slam event below.
            this.playSound(ModSounds.CORRUPTED_AMBIENT.get(), 0.85F, 1.35F);
            return;
        }
        this.playSound(ModSounds.CORRUPTED_SLAM.get(), 0.65F, 0.72F);
    }

    @Override
    protected void beginAttack(AttackType attack) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        if (attack == AttackType.OVERPRESSURE_SLAM) {
            this.slamTarget = null;
            this.dashTicks = 0;
            this.setSlamPhase(SlamPhase.WINDUP);
            this.setSlamTick(0);
        } else if (this.getSlamPhase() != SlamPhase.NONE) {
            this.clearSlamState();
        }
        super.beginAttack(attack);
        if (attack == AttackType.OVERPRESSURE_SLAM && !this.level.isClientSide) {
            this.spawnWindupFlash();
        }
    }

    @Override
    protected void performAttack(AttackType attack, LivingEntity target) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        if (attack == AttackType.OVERPRESSURE_SLAM) {
            if (!this.level.isClientSide && target != null && target.isAlive()) {
                this.beginSlamDash(target);
            }
            return;
        }
        super.performAttack(attack, target);
    }

    @Override
    protected boolean isAttackComplete(AttackType attack, int attackTick) {
        if (attack == AttackType.OVERPRESSURE_SLAM) {
            return this.getSlamPhase() == SlamPhase.SLAM
                    && this.getSlamTick() >= SLAM_RECOVERY_TICKS;
        }
        return super.isAttackComplete(attack, attackTick);
    }

    @Override
    protected void finishAttack(AttackType attack) {
        if (attack == AttackType.OVERPRESSURE_SLAM) {
            this.slamTarget = null;
        }
        super.finishAttack(attack);
    }

    @Override
    protected void cancelAttack() {
        if (this.getAttackType() == AttackType.OVERPRESSURE_SLAM) {
            this.clearSlamState();
        }
        super.cancelAttack();
    }

    @Override
    protected void applyChainPull(LivingEntity target, Vec3 offset) {
        Vec3 pullVec = new Vec3(offset.x, 0.0D, offset.z);
        if (pullVec.lengthSqr() > 1.0E-8D) {
            pullVec = pullVec.normalize();
        }
        // A snapped winch is a single violent impulse, not the base diver's
        // per-tick lerp.  Include incoming vertical motion so an already
        // launched target cannot bypass the ceiling on the next pull.
        double newDeltaY = target.getDeltaMovement().y + CHAIN_IMPULSE_Y;
        target.setDeltaMovement(
                pullVec.x * CHAIN_IMPULSE_HORIZONTAL,
                Math.min(newDeltaY, CHAIN_IMPULSE_Y_CAP),
                pullVec.z * CHAIN_IMPULSE_HORIZONTAL
        );
        this.syncChainImpulse(target);
    }

    @Override
    protected void onChainAttached(LivingEntity target) {
        this.shockChainTarget(target);
    }

    @Override
    protected void onChainReleased(@Nullable LivingEntity target, boolean playSnap) {
        if (playSnap) {
            this.shockChainTarget(target);
        }
    }

    private void shockChainTarget(@Nullable LivingEntity target) {
        if (target == null || !target.isAlive() || this.level.isClientSide
                || this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        // The discharge is presentation and fire only.  In particular, do not
        // call hurt here: vanilla hurt also applies knockback, which used to
        // turn the chain closure into an unwanted physical explosion.
        target.setSecondsOnFire(CHAIN_SHOCK_FIRE_SECONDS);
        if (this.level instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel) this.level;
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                    22, 0.35D, 0.45D, 0.35D, 0.12D);
        }
        this.level.playSound(null, target.blockPosition(), ModSounds.CORRUPTED_SLAM.get(),
                SoundSource.HOSTILE, 0.85F, 1.10F);
    }

    private void beginSlamDash(LivingEntity target) {
        this.slamTarget = target;
        this.dashTicks = 0;
        this.setSlamTick(0);
        this.setSlamPhase(SlamPhase.DASH);
        this.getNavigation().stop();
        this.playSound(ModSounds.CORRUPTED_SLAM.get(), 0.70F, 0.80F);
    }

    private void tickOverpressureSlam() {
        SlamPhase phase = this.getSlamPhase();
        if (this.getAttackType() == AttackType.NONE && phase != SlamPhase.NONE) {
            // The base attack recovery has finished; do not leave a pose or a
            // target reference alive while the diver returns to idle.
            this.clearSlamState();
            return;
        }
        if (phase == SlamPhase.SLAM) {
            if (this.getSlamTick() < SLAM_RECOVERY_TICKS) {
                this.setSlamTick(this.getSlamTick() + 1);
            }
            return;
        }
        if (phase == SlamPhase.WINDUP) {
            int windupTick = this.getAttackTick();
            if (windupTick > 0 && windupTick % 4 == 0 && windupTick < SLAM_WINDUP_TICKS) {
                this.playSound(ModSounds.CORRUPTED_AMBIENT.get(), 0.45F, 1.50F);
                this.spawnWindupFlash();
            }
            return;
        }
        if (phase != SlamPhase.DASH) {
            return;
        }

        this.breakDashObstacles();
        LivingEntity target = this.slamTarget;
        if (target == null || !target.isAlive()) {
            this.impactSlam();
            return;
        }
        this.dashTicks++;
        Vec3 from = this.position().add(0.0D, this.getBbHeight() * 0.5D, 0.0D);
        Vec3 to = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 offset = to.subtract(from);
        double distance = offset.length();
        if (distance <= 1.0D || this.getBoundingBox().inflate(0.20D).intersects(target.getBoundingBox())) {
            this.impactSlam();
            return;
        }

        Vec3 motion = offset.scale(SLAM_DASH_SPEED / Math.max(distance, 1.0E-6D));
        // Move exactly one dash step, then clear the velocity so the normal
        // living-entity travel pass cannot apply the same dash a second time.
        this.setDeltaMovement(motion);
        this.move(MoverType.SELF, motion);
        this.setDeltaMovement(Vec3.ZERO);
        this.spawnDashParticles();
        if (this.dashTicks >= SLAM_MAX_DASH_TICKS
                || this.getBoundingBox().inflate(0.20D).intersects(target.getBoundingBox())
                || this.distanceTo(target) <= 1.0D) {
            this.impactSlam();
        }
    }

    private void impactSlam() {
        if (this.isStalking() || this.isPostKillDespawning()
                || this.getSlamPhase() == SlamPhase.SLAM) {
            return;
        }
        this.slamTarget = null;
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        this.setSlamTick(0);
        this.setSlamPhase(SlamPhase.SLAM);

        AABB area = this.getBoundingBox().inflate(SLAM_RADIUS, 1.5D, SLAM_RADIUS);
        List<LivingEntity> victims = this.level.getEntitiesOfClass(LivingEntity.class, area, this::canHarm);
        for (LivingEntity victim : victims) {
            Vec3 offset = victim.position().subtract(this.position());
            Vec3 horizontal = new Vec3(offset.x, 0.0D, offset.z);
            if (horizontal.length() > SLAM_RADIUS) {
                continue;
            }
            if (victim.hurt(DamageSource.mobAttack(this), SLAM_DAMAGE)) {
                if (this.isPostKillDespawning()) {
                    return;
                }
                Vec3 away = horizontal.lengthSqr() > 1.0E-8D
                        ? horizontal.normalize().scale(0.32D) : Vec3.ZERO;
                victim.setDeltaMovement(away.x, SLAM_LIFT, away.z);
                this.syncChainImpulse(victim);
                victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SLAM_BLINDNESS_TICKS, 0), this);
            }
        }
        this.spawnSlamParticles();
        this.playSound(ModSounds.CORRUPTED_SLAM.get(), 1.5F, 0.55F);
    }

    private void spawnWindupFlash() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level;
        Vec3 head = this.getEyePosition();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                head.x, head.y, head.z, 12, 0.22D, 0.18D, 0.22D, 0.08D);
        level.sendParticles(ParticleTypes.FLAME,
                head.x, head.y, head.z, 8, 0.18D, 0.15D, 0.18D, 0.025D);
    }

    /** Breaks only obstacles intersecting the current dash box; motion is untouched. */
    private void breakDashObstacles() {
        if (this.getSlamPhase() != SlamPhase.DASH || this.level.isClientSide
                || this.isStalking() || this.isPostKillDespawning()
                || !ForgeEventFactory.getMobGriefingEvent(this.level, this)) {
            return;
        }
        AABB area = this.getBoundingBox().inflate(0.6D, 0.0D, 0.6D);
        BlockPos min = new BlockPos(Mth.floor(area.minX), Mth.floor(area.minY), Mth.floor(area.minZ));
        BlockPos max = new BlockPos(Mth.floor(area.maxX - 1.0E-7D),
                Mth.floor(area.maxY - 1.0E-7D), Mth.floor(area.maxZ - 1.0E-7D));
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = this.level.getBlockState(pos);
            if (!this.canDashBreak(state)) {
                continue;
            }
            this.level.destroyBlock(pos, true);
            this.level.playSound(null, pos, state.getSoundType().getBreakSound(),
                    SoundSource.HOSTILE, 1.35F, 0.55F);
            if (this.level instanceof ServerLevel) {
                ServerLevel serverLevel = (ServerLevel) this.level;
                double x = pos.getX() + 0.5D;
                double y = pos.getY() + 0.5D;
                double z = pos.getZ() + 0.5D;
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        x, y, z, 14, 0.28D, 0.35D, 0.28D, 0.08D);
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        x, y, z, 8, 0.25D, 0.30D, 0.25D, 0.12D);
            }
        }
    }

    private boolean canDashBreak(BlockState state) {
        return isGlass(state)
                || state.is(BlockTags.LEAVES)
                || state.getBlock() instanceof FenceBlock
                || state.getBlock() instanceof DoorBlock
                || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof TrapDoorBlock
                || (BrassDiverCommonConfig.corruptedBreaksPlanks() && state.is(BlockTags.PLANKS));
    }

    private void spawnDashParticles() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level;
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
                this.getX(), this.getY() + 0.8D, this.getZ(),
                5, 0.28D, 0.30D, 0.28D, 0.035D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                this.getX(), this.getY() + 1.4D, this.getZ(),
                4, 0.25D, 0.35D, 0.25D, 0.10D);
    }

    private void spawnSlamParticles() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level;
        for (int i = 0; i < 32; i++) {
            double angle = i * Math.PI * 2.0D / 32.0D;
            double radius = SLAM_RADIUS * (0.35D + 0.65D * (i % 4) / 3.0D);
            double x = this.getX() + Math.cos(angle) * radius;
            double z = this.getZ() + Math.sin(angle) * radius;
            double y = this.getY() + 0.12D + (i % 3) * 0.12D;
            level.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0.0D, 0.08D, 0.0D, 0.035D);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.15D, z,
                    1, 0.0D, 0.12D, 0.0D, 0.025D);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    x, y, z, 1, 0.0D, 0.10D, 0.0D, 0.08D);
        }
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                this.getX(), this.getY() + 0.8D, this.getZ(),
                24, 2.8D, 0.45D, 2.8D, 0.035D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                this.getX(), this.getY() + 1.0D, this.getZ(),
                30, 2.4D, 0.55D, 2.4D, 0.14D);
    }

    private void tickTwitch() {
        if (this.twitchTicks > 0) {
            this.twitchTicks--;
        }
        // Count down during the two-tick twitch as well, so consecutive
        // starts are 60–100 ticks apart (three to five seconds), not 62–102.
        this.twitchCountdown--;
        if (this.twitchCountdown <= 0) {
            this.twitchTicks = 2;
            this.twitchCountdown = 60 + this.random.nextInt(41);
        }
        this.entityData.set(DATA_TWITCH_TICKS, this.twitchTicks);
    }

    private void tickHoseParticles() {
        if (--this.hoseParticleCountdown > 0) {
            return;
        }
        this.hoseParticleCountdown = 1 + this.random.nextInt(2);
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        Vec3 forward = this.getViewVector(1.0F);
        Vec3 horizontal = new Vec3(forward.x, 0.0D, forward.z);
        if (horizontal.lengthSqr() < 1.0E-8D) {
            horizontal = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            horizontal = horizontal.normalize();
        }
        Vec3 right = new Vec3(-horizontal.z, 0.0D, horizontal.x);
        // Approximate the animated model's torn end: the 0.8 hose now hangs
        // from the backpack to upper-leg height instead of behind the helmet.
        Vec3 tip = this.position().add(0.0D, 1.05D, 0.0D)
                .add(horizontal.scale(-0.95D)).add(right.scale(0.38D));
        ServerLevel level = (ServerLevel) this.level;
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                tip.x, tip.y, tip.z, 1, 0.08D, 0.10D, 0.08D, 0.025D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
                tip.x, tip.y, tip.z, 1, 0.06D, 0.08D, 0.06D, 0.018D);
        if (this.random.nextInt(16) == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    tip.x, tip.y, tip.z, 2, 0.12D, 0.12D, 0.12D, 0.08D);
        }
    }

    /** Places only replaceable air/own light, and always removes the old tracked position. */
    private void updateCorruptedLight() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel level = (ServerLevel) this.level;
        Vec3 look = this.getViewVector(1.0F);
        Vec3 lightVec = this.getEyePosition().add(look.scale(0.65D));
        BlockPos newPos = new BlockPos(lightVec.x, lightVec.y, lightVec.z);
        if (this.corruptedLightPos != null && !this.corruptedLightPos.equals(newPos)) {
            this.clearCorruptedLight();
        }
        BlockState existing = level.getBlockState(newPos);
        boolean ownLight = this.corruptedLightPos != null
                && this.corruptedLightPos.equals(newPos) && existing.is(Blocks.LIGHT);
        if (!existing.isAir() && !ownLight) {
            this.corruptedLightPos = null;
            return;
        }
        int lightLevel = this.getCorruptedLightLevel(this.tickCount);
        if (!ownLight || existing.getValue(LightBlock.LEVEL) != lightLevel) {
            level.setBlock(newPos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lightLevel), 3);
        }
        this.corruptedLightPos = newPos;
    }

    private void clearCorruptedLight() {
        if (this.corruptedLightPos == null || this.level.isClientSide) {
            this.corruptedLightPos = null;
            return;
        }
        BlockPos oldPos = this.corruptedLightPos;
        this.corruptedLightPos = null;
        if (this.level.getBlockState(oldPos).is(Blocks.LIGHT)) {
            this.level.setBlock(oldPos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private void clearSlamState() {
        this.slamTarget = null;
        this.dashTicks = 0;
        this.setSlamTick(0);
        this.setSlamPhase(SlamPhase.NONE);
    }

    private void setSlamPhase(SlamPhase phase) {
        this.entityData.set(DATA_SLAM_PHASE, phase.id);
    }

    private void setSlamTick(int tick) {
        this.entityData.set(DATA_SLAM_TICK, tick);
    }

    public SlamPhase getSlamPhase() {
        return SlamPhase.byId(this.entityData.get(DATA_SLAM_PHASE));
    }

    public int getSlamTick() {
        return this.entityData.get(DATA_SLAM_TICK);
    }

    public boolean isCorruptedTwitching() {
        return this.entityData.get(DATA_TWITCH_TICKS) > 0;
    }

    /** Shared by the server light block and the client emissive layers. */
    public float getCorruptedGlowAlpha(float ageInTicks) {
        float slow = Mth.sin(ageInTicks * 0.11F + 1.7F) * 0.5F + 0.5F;
        float fast = Mth.sin(ageInTicks * 0.37F) * 0.5F + 0.5F;
        float alpha = 0.28F + 0.72F * (slow * 0.35F + fast * 0.65F);
        if (this.getSlamPhase() == SlamPhase.WINDUP) {
            alpha = Math.max(alpha, 0.82F + 0.18F * fast);
        } else if (this.getSlamPhase() == SlamPhase.DASH) {
            alpha = 1.0F;
        }
        return Mth.clamp(alpha, 0.0F, 1.0F);
    }

    public int getCorruptedLightLevel(float ageInTicks) {
        return 7 + Mth.clamp(Mth.floor(this.getCorruptedGlowAlpha(ageInTicks) * 3.0F), 0, 2);
    }

    @Nullable
    public BlockPos getCorruptedLightPos() {
        return this.corruptedLightPos;
    }

    @Override
    public void die(DamageSource source) {
        this.clearCorruptedLight();
        this.clearSlamState();
        super.die(source);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.clearCorruptedLight();
        this.clearSlamState();
        super.remove(reason);
    }

    public enum SlamPhase {
        NONE(0),
        WINDUP(1),
        DASH(2),
        SLAM(3);

        private final int id;

        SlamPhase(int id) {
            this.id = id;
        }

        public static SlamPhase byId(int id) {
            for (SlamPhase phase : values()) {
                if (phase.id == id) {
                    return phase;
                }
            }
            return NONE;
        }
    }
}
