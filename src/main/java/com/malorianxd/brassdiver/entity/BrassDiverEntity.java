package com.malorianxd.brassdiver.entity;

import com.malorianxd.brassdiver.BrassDiverCommonConfig;
import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModSounds;
import com.malorianxd.brassdiver.spawner.BrassDiverDirectorSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * The Brass Diver is deliberately not a reskinned golem or warden.
 * Its close attack clamps and pulls, its ranged attack fires a chain hook,
 * and its defensive attack vents a radial pressure wave.
 */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class BrassDiverEntity extends Monster {
    public static final double STEP_DISTANCE = 1.65D;
    public static final float CHAIN_DAMAGE = 7.0F;
    public static final int CHAIN_DURATION_TICKS = 60;
    public static final int IDLE_DESPAWN_TICKS = 3600;
    public static final double IDLE_DESPAWN_DISTANCE = 64.0D;
    public static final int STALK_TICKS = 300;
    public static final double STALK_BREAK_DISTANCE = 14.0D;
    public static final double STALK_EYE_CONTACT_RANGE = 35.0D;
    public static final int POST_KILL_DESPAWN_TICKS = 900;
    public static final double POST_KILL_RETREAT_DISTANCE = 12.0D;
    public static final double CHAIN_BREAK_DISTANCE = 36.0D;
    public static final double CHAIN_RELEASE_DISTANCE = 2.8D;
    public static final double HARPOON_RANGE = 30.0D;
    public static final double HARPOON_PRIORITY_MIN_RANGE = 6.0D;
    public static final int HARPOON_INITIAL_COOLDOWN_TICKS = 15;
    public static final int HARPOON_COOLDOWN_TICKS = 42;
    public static final float HARPOON_SPEED = 2.15F;
    public static final int ATTACK_RECOVERY_TICKS = 6;
    private static final int NO_ATTACK_RECOVERY = -1;
    private static final int CHAIN_LOS_GRACE_TICKS = 10;
    private static final double CHAIN_FIRST_LIFT = 0.10D;
    private static final int NO_CHAIN_ID = -1;
    private static final double NOISE_RADIUS = 20.0D;
    private static final int NOISE_COOLDOWN_TICKS = 40;
    private static final int NOISE_INVESTIGATION_TICKS = 100;
    private static final double DOOR_BASH_PATH_REACH = 1.5D;
    private static final double DOOR_BASH_PATH_INFLATE = 0.20D;
    public static final double PRESSURE_RESET_RANGE = 6.0D;
    public static final int PRESSURE_RESET_BLOCKED_TICKS = 100;
    public static final double PRESSURE_VENT_RADIUS = 5.5D;
    public static final int PRESSURE_VENT_DURATION_TICKS = 100;
    public static final int PRESSURE_VENT_DAMAGE_INTERVAL_TICKS = 40;
    public static final float PRESSURE_VENT_DAMAGE = 2.0F;
    public static final int PRESSURE_VENT_DARKNESS_TICKS = 60;
    public static final int PRESSURE_VENT_CONFUSION_TICKS = 100;
    public static final double TUNNEL_GRAB_MIN_RANGE = 1.5D;
    public static final double TUNNEL_GRAB_MAX_RANGE = 4.5D;
    public static final double TUNNEL_GRAB_HOLD_DISTANCE = 2.2D;
    public static final int TUNNEL_GRAB_DURATION_TICKS = 35;
    public static final int TUNNEL_GRAB_HIT_TICK = 10;
    public static final int TUNNEL_GRAB_HOLD_TICKS = 20;
    public static final int TUNNEL_GRAB_THROW_TICK = TUNNEL_GRAB_HIT_TICK + TUNNEL_GRAB_HOLD_TICKS;
    public static final float TUNNEL_GRAB_DAMAGE = 8.0F;
    public static final int TUNNEL_GRAB_COOLDOWN_TICKS = 45;
    private static final int NO_GRABBED_TARGET = -1;

    private static final EntityDataAccessor<Integer> DATA_ATTACK_ID =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATTACK_TICK =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATTACK_RECOVERY_TICK =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHAIN_TARGET_ID =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHAIN_PROJECTILE_ID =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GRABBED_TARGET_ID =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_STALKING =
            SynchedEntityData.defineId(BrassDiverEntity.class, EntityDataSerializers.BOOLEAN);

    protected int globalCooldown;
    protected int crushCooldown;
    protected int harpoonCooldown = HARPOON_INITIAL_COOLDOWN_TICKS;
    protected int burstCooldown = 90;
    protected int chainTicks;
    private int chainBlockedTicks;
    private boolean chainCrushPending;
    private Vec3 heardNoise;
    private int noiseCooldown;
    private int noiseInvestigationTicks;
    private int noTargetTicks;
    private int pressureBlockedTicks;
    private int pressureVentTicks;
    private int pressureVentDamageCountdown;
    private int stalkTicks;
    private Player stalkPlayer;
    private int postKillDespawnTicks;
    private Vec3 postKillOrigin;
    private final List<BlockPos> brokenDoorPositions = new ArrayList<>();

    // Both sides measure actual horizontal movement. The model interpolates
    // these values, while the server uses the same distance for footfalls.
    private double walkDistance;
    private double walkDistanceOld;
    private double stepDistance;
    private float walkAmount;
    private float walkAmountOld;

    public BrassDiverEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 80;
        AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            // Config is intentionally read here, not in createAttributes():
            // Forge fires attribute registration before common config loading.
            maxHealth.setBaseValue(this.getConfiguredMaxHealth());
            this.setHealth(this.getMaxHealth());
        }
        AttributeInstance attackDamage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attackDamage != null) {
            attackDamage.setBaseValue(this.getConfiguredAttackDamage());
        }
    }

    protected double getConfiguredMaxHealth() {
        return BrassDiverCommonConfig.maxHealth(false);
    }

    protected double getConfiguredAttackDamage() {
        return BrassDiverCommonConfig.attackDamage();
    }

    public float getHarpoonDamage() {
        return BrassDiverCommonConfig.harpoonDamage(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMobAttributes()
                // The registered default is replaced from config in the constructor.
                .add(Attributes.MAX_HEALTH, BrassDiverCommonConfig.DEFAULT_MAX_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.275D)
                .add(Attributes.ATTACK_DAMAGE, BrassDiverCommonConfig.DEFAULT_ATTACK_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 40.0D)
                .add(Attributes.ARMOR, 18.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 8.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ATTACK_ID, AttackType.NONE.id);
        this.entityData.define(DATA_ATTACK_TICK, 0);
        this.entityData.define(DATA_ATTACK_RECOVERY_TICK, NO_ATTACK_RECOVERY);
        this.entityData.define(DATA_CHAIN_TARGET_ID, NO_CHAIN_ID);
        this.entityData.define(DATA_CHAIN_PROJECTILE_ID, NO_CHAIN_ID);
        this.entityData.define(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        this.entityData.define(DATA_STALKING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new DiverPostKillRetreatGoal(this));
        this.goalSelector.addGoal(2, new DiverStalkGoal(this));
        this.goalSelector.addGoal(3, new DiverTunnelGrabGoal(this));
        this.goalSelector.addGoal(4, new DiverDoorBashGoal(this));
        this.goalSelector.addGoal(5, new DiverCombatGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.65D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        // A retreating diver cannot be re-aggroed, including by hurt-by-target.
        if (this.isPostKillDespawning()) {
            super.setTarget(null);
            return;
        }
        // Observation keeps its original player as the only possible target.
        if (this.isStalking() && target != null && target != this.stalkPlayer) {
            super.setTarget(null);
            return;
        }
        // Divers are not valid prey for one another, including via hurt-by-target.
        super.setTarget(target instanceof BrassDiverEntity ? null : target);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        // Observation is non-combat even for the player being watched. Also
        // lets TargetGoal stop cleanly instead of retaining a rejected target.
        return !this.isPostKillDespawning() && !this.isStalking()
                && target != null && !(target instanceof BrassDiverEntity) && super.canAttack(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return false;
        }
        return super.doHurtTarget(target);
    }

    @Override
    public void aiStep() {
        if (!this.level.isClientSide) {
            this.tickPostKillDespawn();
            if (this.isRemoved()) {
                return;
            }
            this.tickStalk();
            this.tickChain();
            this.tickAttackRecovery();
            this.tickIdleDespawn();
            if (this.isRemoved()) {
                return;
            }
            this.tickPressureReset();
        }
        super.aiStep();
        if (!this.level.isClientSide) {
            this.tickNoiseInvestigation();
        }

        double dx = this.getX() - this.xo;
        double dz = this.getZ() - this.zo;
        double distance = Math.sqrt(dx * dx + dz * dz);
        this.advanceWalkCycle(distance, this.onGround && !this.isInWater());

        if (!this.level.isClientSide) {
            this.globalCooldown = Math.max(0, this.globalCooldown - 1);
            this.crushCooldown = Math.max(0, this.crushCooldown - 1);
            this.harpoonCooldown = Math.max(0, this.harpoonCooldown - 1);
            this.burstCooldown = Math.max(0, this.burstCooldown - 1);
            this.noiseCooldown = Math.max(0, this.noiseCooldown - 1);
        }
    }

    public boolean isStalking() {
        return this.stalkTicks > 0 || this.entityData.get(DATA_STALKING);
    }

    public int getStalkTicks() {
        return this.stalkTicks;
    }

    public boolean isPostKillDespawning() {
        return this.postKillDespawnTicks > 0;
    }

    public int getPostKillDespawnTicks() {
        return this.postKillDespawnTicks;
    }

    /** Starts the director-only observation phase; manual summons never call this. */
    public void beginStalk(Player player) {
        if (this.level.isClientSide || !this.isAlive() || this.isPostKillDespawning()
                || !this.isValidStalkPlayer(player)) {
            return;
        }
        this.clearStalk();
        if (this.distanceTo(player) <= STALK_BREAK_DISTANCE) {
            this.setTarget(player);
            this.getNavigation().moveTo(player, 1.0D);
            return;
        }
        this.releaseChain(false);
        if (this.getAttackType() != AttackType.NONE) {
            this.cancelAttack();
        }
        this.clearAttackState();
        this.stalkPlayer = player;
        this.stalkTicks = STALK_TICKS;
        this.entityData.set(DATA_STALKING, true);
        this.setTarget(player);
        this.getNavigation().stop();
        this.heardNoise = null;
        this.noiseInvestigationTicks = 0;
    }

    private boolean isValidStalkPlayer(Player player) {
        return player != null && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level == this.level;
    }

    private void tickStalk() {
        if (!this.isStalking()) {
            return;
        }
        Player player = this.stalkPlayer;
        if (!this.isValidStalkPlayer(player)) {
            this.finishStalk();
            return;
        }
        if (this.distanceTo(player) <= STALK_BREAK_DISTANCE
                || this.hasStalkEyeContact(player) || this.stalkTicks <= 1) {
            this.finishStalk();
        } else {
            this.stalkTicks--;
        }
    }

    private boolean hasStalkEyeContact(Player player) {
        if (this.distanceTo(player) > STALK_EYE_CONTACT_RANGE || !this.hasLineOfSight(player)) {
            return false;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 view = crosshairVector(player);
        Vec3 end = eye.add(view.scale(STALK_EYE_CONTACT_RANGE));
        ClipContext context = new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player) {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
                return isGlass(state) ? Shapes.empty() : super.getBlockShape(state, level, pos);
            }
        };
        BlockHitResult blockHit = this.level.clip(context);
        Vec3 collisionEnd = blockHit.getType() == HitResult.Type.MISS
                ? end : blockHit.getLocation();
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                this.level, player, eye, collisionEnd,
                player.getBoundingBox().expandTowards(view.scale(STALK_EYE_CONTACT_RANGE)).inflate(1.0D),
                entity -> entity != player && entity.isAlive() && !entity.isSpectator()
        );
        return entityHit != null && entityHit.getEntity() == this;
    }

    /** Server crosshair direction; LivingEntity's head-lerped view is not the camera aim. */
    private static Vec3 crosshairVector(Player player) {
        float yaw = player.getYRot() * ((float) Math.PI / 180.0F);
        float pitch = player.getXRot() * ((float) Math.PI / 180.0F);
        float cosPitch = Mth.cos(pitch);
        return new Vec3(-Mth.sin(yaw) * cosPitch, -Mth.sin(pitch), Mth.cos(yaw) * cosPitch);
    }

    private void finishStalk() {
        Player player = this.stalkPlayer;
        this.stalkTicks = 0;
        this.stalkPlayer = null;
        this.entityData.set(DATA_STALKING, false);
        if (this.isPostKillDespawning()) {
            return;
        }
        LivingEntity target = this.getTarget();
        if (target != null && !target.isAlive()) {
            this.setTarget(null);
            target = null;
        }
        if (target == null && this.isValidStalkPlayer(player)) {
            this.setTarget(player);
            target = player;
        }
        if (target != null && target.isAlive()) {
            this.getNavigation().moveTo(target, 1.0D);
        } else {
            this.getNavigation().stop();
        }
    }

    private void clearStalk() {
        this.stalkTicks = 0;
        this.stalkPlayer = null;
        this.entityData.set(DATA_STALKING, false);
    }

    /** Called by the director's LivingDeathEvent handler for either variant. */
    public void beginPostKillDespawn(Player player) {
        if (this.level.isClientSide || !this.isAlive() || this.isPostKillDespawning()) {
            return;
        }
        this.clearStalk();
        this.postKillOrigin = player == null ? this.position() : player.position();
        this.postKillDespawnTicks = POST_KILL_DESPAWN_TICKS;
        this.setTarget(null);
        this.heardNoise = null;
        this.noiseInvestigationTicks = 0;
        this.pressureBlockedTicks = 0;
        this.pressureVentTicks = 0;
        this.pressureVentDamageCountdown = 0;
        this.releaseChain(false);
        if (this.getAttackType() != AttackType.NONE) {
            this.cancelAttack();
        }
        this.clearAttackState();
        this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        this.getNavigation().stop();
        this.updatePostKillRetreat();
        // A low, slow breath is the only kill cue; there is no victory roar.
        this.playSound(ModSounds.POST_KILL_EXHALE.get(), 0.55F, 0.35F);
    }

    private void updatePostKillRetreat() {
        Vec3 origin = this.postKillOrigin == null ? this.position() : this.postKillOrigin;
        Vec3 away = this.position().subtract(origin);
        away = new Vec3(away.x, 0.0D, away.z);
        if (away.lengthSqr() < 1.0E-6D) {
            away = this.horizontalViewVector().scale(-1.0D);
        }
        away = away.normalize();
        Vec3 destination = this.position().add(away.scale(POST_KILL_RETREAT_DISTANCE));
        this.getNavigation().moveTo(destination.x, destination.y, destination.z, 1.0D);
    }

    private void tickPostKillDespawn() {
        if (!this.isPostKillDespawning()) {
            return;
        }
        if (this.postKillDespawnTicks % 40 == 0) {
            this.updatePostKillRetreat();
        }
        this.postKillDespawnTicks--;
        if (this.postKillDespawnTicks <= 0) {
            this.postKillDespawnTicks = 0;
            this.setTarget(null);
            this.releaseChain(false);
            this.getNavigation().stop();
            this.discard();
        }
    }

    /**
     * Director divers must not occupy the unique-hunt slot forever. Vanilla's
     * own distance despawn is disabled below so this explicit timer is the one
     * authority for ordinary, non-persistent divers.
     */
    private void tickIdleDespawn() {
        if (this.isPostKillDespawning() || this.isStalking()) {
            this.noTargetTicks = 0;
            return;
        }
        if (this.getTarget() != null) {
            this.noTargetTicks = 0;
            return;
        }
        // "Longer than 3600 ticks" means the first eligible tick is 3601.
        // Keep the counter bounded after that so an entity near a player does
        // not overflow during a long-running world.
        this.noTargetTicks = Math.min(IDLE_DESPAWN_TICKS + 1, this.noTargetTicks + 1);
        if (this.noTargetTicks <= IDLE_DESPAWN_TICKS) {
            return;
        }
        Player nearest = this.level.getNearestPlayer(this, -1.0D);
        // No nearby player is equivalent to an infinite nearest-player distance
        // for this cleanup rule. discard() is silent: no death sound or drops.
        if (nearest == null || nearest.distanceToSqr(this) > IDLE_DESPAWN_DISTANCE * IDLE_DESPAWN_DISTANCE) {
            this.discard();
        }
    }

    public int getNoTargetTicks() {
        return this.noTargetTicks;
    }

    public boolean isPressureVenting() {
        return this.pressureVentTicks > 0;
    }

    private void tickPressureReset() {
        if (this.isPostKillDespawning() || this.isStalking()) {
            this.pressureBlockedTicks = 0;
            this.pressureVentTicks = 0;
            this.pressureVentDamageCountdown = 0;
            return;
        }
        if (!BrassDiverCommonConfig.enableWallGas()) {
            // Solid cover is a real shelter by default. In particular, do not
            // leak Darkness through an intact wall while the option is off.
            this.pressureBlockedTicks = 0;
            this.pressureVentTicks = 0;
            this.pressureVentDamageCountdown = 0;
            return;
        }
        if (this.pressureVentTicks > 0) {
            this.pressureVentTicks--;
            this.spawnPressureVentParticles();
            if (this.pressureVentTicks % 20 == 0) {
                this.playSound(this.getValveSound(), 1.25F, 0.45F);
            }
            this.pressureVentDamageCountdown--;
            if (this.pressureVentDamageCountdown <= 0) {
                this.affectPressureVentPlayers(true);
                this.pressureVentDamageCountdown = PRESSURE_VENT_DAMAGE_INTERVAL_TICKS;
            }
            if (this.pressureVentTicks <= 0) {
                this.pressureVentTicks = 0;
                this.pressureVentDamageCountdown = 0;
                this.pressureBlockedTicks = 0;
            }
            return;
        }

        LivingEntity target = this.getTarget();
        if (!(target instanceof Player) || !target.isAlive()
                || this.distanceTo(target) > PRESSURE_RESET_RANGE) {
            this.pressureBlockedTicks = 0;
            return;
        }
        double distance = this.distanceTo(target);
        boolean lineOfSight = this.hasLineOfSight(target);
        boolean pathBlocked = !lineOfSight
                && (distance <= 2.65D || this.getNavigation().isDone());
        boolean attackActive = this.getAttackType() != AttackType.NONE || this.isChaining()
                || this.entityData.get(DATA_CHAIN_PROJECTILE_ID) >= 0;
        boolean attackAvailable = lineOfSight && this.globalCooldown <= 0
                && ((distance <= 3.7D && this.crushCooldown <= 0)
                || (distance <= 5.5D && this.burstCooldown <= 0)
                || (distance <= HARPOON_RANGE && this.harpoonCooldown <= 0
                && !this.isChaining() && this.entityData.get(DATA_CHAIN_PROJECTILE_ID) < 0));
        if (!pathBlocked || attackActive || attackAvailable) {
            this.pressureBlockedTicks = 0;
            return;
        }

        this.pressureBlockedTicks = Math.min(PRESSURE_RESET_BLOCKED_TICKS + 1,
                this.pressureBlockedTicks + 1);
        if (this.pressureBlockedTicks > PRESSURE_RESET_BLOCKED_TICKS) {
            this.startPressureVent();
        }
    }

    private void startPressureVent() {
        this.pressureBlockedTicks = 0;
        this.pressureVentTicks = PRESSURE_VENT_DURATION_TICKS;
        this.pressureVentDamageCountdown = PRESSURE_VENT_DAMAGE_INTERVAL_TICKS;
        this.affectPressureVentPlayers(true);
        this.spawnPressureVentParticles();
        this.playSound(this.getBurstSound(), 1.5F, 0.50F);
    }

    private void affectPressureVentPlayers(boolean damage) {
        double radiusSqr = PRESSURE_VENT_RADIUS * PRESSURE_VENT_RADIUS;
        List<Player> players = this.level.getEntitiesOfClass(Player.class,
                this.getBoundingBox().inflate(PRESSURE_VENT_RADIUS),
                player -> player.isAlive() && !player.isSpectator()
                        && player.distanceToSqr(this) <= radiusSqr);
        for (Player player : players) {
            // Wall gas is deliberately non-damaging. The ordinary
            // PRESSURE_BURST attack has its own independent damage path.
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS,
                    PRESSURE_VENT_DARKNESS_TICKS, 0), this);
        }
    }

    private void spawnPressureVentParticles() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level;
        for (int i = 0; i < 6; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double radius = Math.sqrt(this.random.nextDouble()) * PRESSURE_VENT_RADIUS;
            double x = this.getX() + Math.cos(angle) * radius;
            double y = this.getY() + 0.25D + this.random.nextDouble() * 3.0D;
            double z = this.getZ() + Math.sin(angle) * radius;
            serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    x, y, z, 1, 0.0D, 0.04D, 0.0D, 0.025D);
            if ((i & 1) == 0) {
                serverLevel.sendParticles(ParticleTypes.ASH,
                        x, y, z, 1, 0.0D, 0.03D, 0.0D, 0.02D);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /**
     * Keeps vanilla's distance-based footfall trigger aligned with the custom
     * walk phase. Entity.move() remains the only step-sound timer.
     */
    @Override
    protected float nextStep() {
        return (float) (this.moveDist + STEP_DISTANCE * 0.6D);
    }

    private void tickNoiseInvestigation() {
        if (this.isPostKillDespawning() || this.isStalking()
                || this.getTarget() != null || this.isChaining()) {
            this.heardNoise = null;
            this.noiseInvestigationTicks = 0;
            return;
        }
        if (this.heardNoise == null || this.getAttackType() == AttackType.DOOR_BASH) {
            return;
        }

        this.noiseInvestigationTicks++;
        if (this.noiseInvestigationTicks > NOISE_INVESTIGATION_TICKS
                || this.distanceToSqr(this.heardNoise.x, this.heardNoise.y, this.heardNoise.z) < 1.0D) {
            this.heardNoise = null;
            this.noiseInvestigationTicks = 0;
            return;
        }

        // Reassert the saved world position periodically after goals have
        // ticked, without rebuilding the path every tick. This is an
        // investigation path, never a direct target/aggro assignment.
        if (this.noiseInvestigationTicks == 1 || this.noiseInvestigationTicks % 10 == 0) {
            this.getNavigation().moveTo(
                    this.heardNoise.x, this.heardNoise.y, this.heardNoise.z, 1.0D
            );
        }
    }

    private void hearNoise(Vec3 noise) {
        if (this.level.isClientSide || !this.isAlive() || this.isPostKillDespawning()
                || this.isStalking() || this.getTarget() != null
                || this.isChaining() || this.noiseCooldown > 0) {
            return;
        }
        this.heardNoise = noise;
        this.noiseInvestigationTicks = 0;
        this.noiseCooldown = NOISE_COOLDOWN_TICKS;
        this.getNavigation().moveTo(noise.x, noise.y, noise.z, 1.0D);
        this.playSound(this.getNoiseSound(), 1.0F,
                0.55F + this.random.nextFloat() * 0.10F);
    }

    /**
     * Sonar is deliberately louder than ordinary footsteps: it bypasses the
     * noise cooldown and gives the diver a real target, even through walls.
     * Post-kill retreat remains inviolable.
     */
    public void hearSonar(Vec3 noise, @Nullable Player source) {
        if (this.level.isClientSide || !this.isAlive() || this.isPostKillDespawning()) {
            return;
        }
        this.clearStalk();
        this.heardNoise = noise;
        this.noiseInvestigationTicks = 0;
        this.noiseCooldown = NOISE_COOLDOWN_TICKS;
        if (source != null && this.isValidStalkPlayer(source)) {
            this.setTarget(source);
            this.getNavigation().moveTo(source, 1.15D);
        } else {
            this.setTarget(null);
            this.getNavigation().moveTo(noise.x, noise.y, noise.z, 1.15D);
        }
        this.playSound(this.getNoiseSound(), 1.4F, 0.48F);
    }

    /**
     * Advances one full left/right cycle per two STEP_DISTANCE blocks. Vanilla
     * clamps animationSpeed to 1, which makes a fast, long-legged mob slide;
     * this phase is deliberately uncapped and comes from distance instead.
     */
    private int advanceWalkCycle(double distance, boolean canStep) {
        this.walkDistanceOld = this.walkDistance;
        this.walkAmountOld = this.walkAmount;

        // A teleport or a position correction is not a giant walking stride.
        if (!Double.isFinite(distance) || distance < 0.0D || distance > 1.0D) {
            this.walkAmount *= 0.65F;
            this.stepDistance = 0.0D;
            return 0;
        }

        this.walkDistance += distance;
        float targetAmount = Mth.clamp((float) distance * 5.5F, 0.0F, 1.0F);
        this.walkAmount += (targetAmount - this.walkAmount) * 0.38F;
        if (this.walkAmount < 0.001F) {
            this.walkAmount = 0.0F;
        }

        if (!canStep) {
            this.stepDistance = 0.0D;
            return 0;
        }
        this.stepDistance += distance;
        if (this.stepDistance + 1.0E-6D >= STEP_DISTANCE) {
            this.stepDistance -= STEP_DISTANCE;
            return 1;
        }
        return 0;
    }

    public float getWalkPhase(float partialTick) {
        float partial = Mth.clamp(partialTick, 0.0F, 1.0F);
        double distance = Mth.lerp(partial, this.walkDistanceOld, this.walkDistance);
        return (float) (distance / STEP_DISTANCE * Math.PI);
    }

    public float getWalkAmount(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0F, 1.0F), this.walkAmountOld, this.walkAmount);
    }

    public boolean isChaining() {
        return this.entityData.get(DATA_CHAIN_TARGET_ID) >= 0;
    }

    public LivingEntity getChainTarget() {
        int targetId = this.entityData.get(DATA_CHAIN_TARGET_ID);
        Entity entity = targetId >= 0 ? this.level.getEntity(targetId) : null;
        return entity instanceof LivingEntity ? (LivingEntity) entity : null;
    }

    /** The hook in flight, or the hooked living target, for the client renderer. */
    public Entity getChainEndpoint() {
        LivingEntity target = this.getChainTarget();
        if (target != null) {
            return target;
        }
        int projectileId = this.entityData.get(DATA_CHAIN_PROJECTILE_ID);
        return projectileId >= 0 ? this.level.getEntity(projectileId) : null;
    }

    public void trackChainProjectile(HarpoonEntity hook) {
        if (!this.level.isClientSide && this.isAlive() && !this.isStalking()
                && !this.isPostKillDespawning() && !this.isChaining()) {
            this.entityData.set(DATA_CHAIN_PROJECTILE_ID, hook.getId());
        }
    }

    public void clearChainProjectile(HarpoonEntity hook) {
        if (!this.level.isClientSide
                && this.entityData.get(DATA_CHAIN_PROJECTILE_ID) == hook.getId()) {
            this.entityData.set(DATA_CHAIN_PROJECTILE_ID, NO_CHAIN_ID);
        }
    }

    /** Starts the server-authoritative tether after the projectile has connected. */
    public boolean attachChain(LivingEntity target) {
        if (this.level.isClientSide || !this.isAlive() || this.isPostKillDespawning()
                || this.isStalking() || !target.isAlive()
                || target == this || target.isSpectator() || target instanceof BrassDiverEntity
                || this.isChaining() || this.distanceTo(target) > CHAIN_BREAK_DISTANCE
                || !this.hasLineOfSight(target)) {
            return false;
        }
        this.entityData.set(DATA_CHAIN_PROJECTILE_ID, NO_CHAIN_ID);
        this.entityData.set(DATA_CHAIN_TARGET_ID, target.getId());
        this.chainTicks = 0;
        this.chainBlockedTicks = 0;
        this.chainCrushPending = false;
        this.level.playSound(null, target.blockPosition(), this.getChainHitSound(),
                SoundSource.HOSTILE, 0.9F, 0.72F);
        this.playSound(this.getChainStrainSound(), 1.15F, 0.72F);
        this.onChainAttached(target);
        return true;
    }

    /** Called once after a real projectile collision has established the tether. */
    protected void onChainAttached(LivingEntity target) {
    }

    /** Called when an established tether is released; ordinary divers have no extra effect. */
    protected void onChainReleased(@Nullable LivingEntity target, boolean playSnap) {
    }

    private void tickChain() {
        if (this.isStalking() || this.isPostKillDespawning()) {
            if (this.isChaining() || this.entityData.get(DATA_CHAIN_PROJECTILE_ID) >= 0) {
                this.releaseChain(false);
            }
            return;
        }
        int projectileId = this.entityData.get(DATA_CHAIN_PROJECTILE_ID);
        if (projectileId >= 0 && !(this.level.getEntity(projectileId) instanceof HarpoonEntity)) {
            this.entityData.set(DATA_CHAIN_PROJECTILE_ID, NO_CHAIN_ID);
        }
        if (!this.isChaining()) {
            return;
        }

        LivingEntity target = this.getChainTarget();
        this.chainTicks++;
        if (target == null || !this.isAlive() || !target.isAlive()
                || target instanceof BrassDiverEntity
                || this.chainTicks >= CHAIN_DURATION_TICKS
                || this.distanceTo(target) > CHAIN_BREAK_DISTANCE) {
            this.releaseChain(true);
            return;
        }

        // Brief occlusion is tolerated so a corner or a closing door does not
        // instantly cancel the pull. Sustained solid-block occlusion breaks it.
        if (this.hasLineOfSight(target)) {
            this.chainBlockedTicks = 0;
        } else {
            this.chainBlockedTicks++;
        }
        if (this.chainBlockedTicks > CHAIN_LOS_GRACE_TICKS) {
            this.releaseChain(true);
            return;
        }

        Vec3 anchor = this.getChainAnchorPosition();
        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 offset = anchor.subtract(targetCenter);
        boolean inReleaseRange = this.distanceTo(target) <= CHAIN_RELEASE_DISTANCE;
        if (inReleaseRange || offset.length() < 1.0E-4D) {
            this.releaseChainForCrush(target);
            return;
        }

        this.applyChainPull(target, offset);
    }

    /**
     * Applies the ordinary smooth pull. Variants can replace only this impulse
     * while retaining collision, range, line-of-sight and release handling.
     */
    protected void applyChainPull(LivingEntity target, Vec3 offset) {
        double distance = offset.length();
        Vec3 direction = offset.scale(1.0D / distance);
        double speed = Mth.clamp(distance * 0.05D, 0.18D, 0.42D);
        Vec3 desired = new Vec3(
                direction.x * speed,
                Mth.clamp(direction.y * speed + 0.035D, -0.04D, 0.18D),
                direction.z * speed
        );
        Vec3 current = target.getDeltaMovement();
        double response = target instanceof ServerPlayer ? 0.72D : 0.58D;
        double firstLift = this.chainTicks == 1 ? CHAIN_FIRST_LIFT : 0.0D;
        target.setDeltaMovement(
                Mth.lerp(response, current.x, desired.x),
                Mth.lerp(response, current.y, desired.y) + firstLift,
                Mth.lerp(response, current.z, desired.z)
        );
        this.syncChainImpulse(target);
    }

    protected final void syncChainImpulse(LivingEntity target) {
        target.hurtMarked = true;
        target.hasImpulse = true;
        target.fallDistance = 0.0F;
        if (target instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) target;
            player.connection.send(new ClientboundSetEntityMotionPacket(target));
        }
    }

    private void releaseChainForCrush(LivingEntity target) {
        this.releaseChain(false);
        // aiStep() ticks the chain before the combat goal, so this flag is
        // consumed in the same server tick and CRUSH starts immediately.
        this.chainCrushPending = true;
        if (this.getTarget() != target) {
            this.setTarget(target);
        }
    }

    protected void releaseChain(boolean playSnap) {
        LivingEntity target = this.getChainTarget();
        int projectileId = this.entityData.get(DATA_CHAIN_PROJECTILE_ID);
        Entity projectile = projectileId >= 0 ? this.level.getEntity(projectileId) : null;
        if (projectile instanceof HarpoonEntity) {
            // A released/observing/retreating diver must not leave a live hook
            // flying toward the player after its chain state has been cleared.
            projectile.discard();
        }
        this.entityData.set(DATA_CHAIN_TARGET_ID, NO_CHAIN_ID);
        this.entityData.set(DATA_CHAIN_PROJECTILE_ID, NO_CHAIN_ID);
        this.chainTicks = 0;
        this.chainBlockedTicks = 0;
        this.chainCrushPending = false;
        if (playSnap && !this.level.isClientSide) {
            this.playSound(this.getChainHitSound(), 0.55F, 0.5F);
        }
        this.onChainReleased(target, playSnap);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDiverAttacker(source)) {
            return false;
        }
        if (source.getEntity() instanceof Player && this.isStalking()) {
            // Any player attack is an explicit challenge, even if armor or a
            // shield subsequently reduces the damage.
            this.finishStalk();
        }
        boolean result = super.hurt(source, amount);
        if (result && !this.level.isClientSide && this.isChaining() && isPlayerMelee(source)) {
            // A successful player melee hit is an explicit counterplay window.
            this.releaseChain(true);
        }
        return result;
    }

    private static boolean isDiverAttacker(DamageSource source) {
        return source.getEntity() instanceof BrassDiverEntity
                || source.getDirectEntity() instanceof BrassDiverEntity;
    }

    private static boolean isPlayerMelee(DamageSource source) {
        return source.getEntity() instanceof Player
                && source.getDirectEntity() == source.getEntity()
                && !source.isProjectile();
    }

    @Override
    public void awardKillScore(Entity entity, int score, DamageSource source) {
        super.awardKillScore(entity, score, source);
        if (!this.level.isClientSide && entity instanceof Player) {
            BrassDiverDirectorSpawner.onPlayerKill(this, (Player) entity);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (!this.level.isClientSide) {
            this.clearStalk();
            this.postKillDespawnTicks = 0;
            this.releaseChain(false);
            this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        }
        super.die(source);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 3.12F;
    }

    /**
     * The diver's optics see through glass, but not through ordinary solid
     * blocks. Sensing and NearestAttackableTargetGoal both call this method.
     */
    @Override
    public boolean hasLineOfSight(Entity target) {
        if (target.level != this.level) {
            return false;
        }
        Vec3 from = this.getEyePosition();
        Vec3 to = target.getEyePosition();
        if (to.distanceTo(from) > 128.0D) {
            return false;
        }

        ClipContext context = new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
        ) {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
                if (isGlass(state)) {
                    return Shapes.empty();
                }
                return super.getBlockShape(state, level, pos);
            }
        };
        BlockHitResult hit = this.level.clip(context);
        return hit.getType() == HitResult.Type.MISS;
    }

    protected static boolean isGlass(BlockState state) {
        return state.is(Tags.Blocks.GLASS)
                || state.is(Tags.Blocks.GLASS_PANES)
                || state.getMaterial() == Material.GLASS;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // Keep the ordinary material footstep, then add the heavy brass layer.
        super.playStepSound(pos, state);
        this.playSound(ModSounds.HEAVY_STEP.get(), 1.5F,
                0.50F + this.random.nextFloat() * 0.10F);
    }

    protected SoundEvent getNoiseSound() {
        return ModSounds.NOISE.get();
    }

    protected SoundEvent getChainHitSound() {
        return ModSounds.HARPOON_HIT.get();
    }

    protected SoundEvent getChainStrainSound() {
        return ModSounds.CHAIN_STRAIN.get();
    }

    protected SoundEvent getValveSound() {
        return ModSounds.VALVE.get();
    }

    protected SoundEvent getCrushSound() {
        return ModSounds.CRUSH.get();
    }

    protected SoundEvent getHarpoonSound() {
        return ModSounds.HARPOON.get();
    }

    protected SoundEvent getBurstSound() {
        return ModSounds.BURST.get();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return !this.isPostKillDespawning() && !this.isStalking() && this.getTarget() == null
                ? ModSounds.IDLE_BREATH.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        // Mob.baseTick() is the sole ambient trigger; no manual aiStep roll.
        return !this.isPostKillDespawning() && !this.isStalking() && this.getTarget() == null
                ? 80 + this.random.nextInt(41) : 1200;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return this.getTarget() == null ? 1.5F : 1.0F;
    }

    @Override
    public float getVoicePitch() {
        return this.getTarget() == null
                ? 0.55F + this.random.nextFloat() * 0.10F
                : 0.85F;
    }

    public AttackType getAttackType() {
        return AttackType.byId(this.entityData.get(DATA_ATTACK_ID));
    }

    public int getAttackTick() {
        return this.entityData.get(DATA_ATTACK_TICK);
    }

    public int getAttackRecoveryTick() {
        return this.entityData.get(DATA_ATTACK_RECOVERY_TICK);
    }

    /** The player currently held by TUNNEL_GRAB, or -1 when the hand is empty. */
    public int getGrabbedTargetId() {
        return this.entityData.get(DATA_GRABBED_TARGET_ID);
    }

    protected void setAttackTick(int tick) {
        this.entityData.set(DATA_ATTACK_TICK, tick);
    }

    /** Returns a normalized animation position, including the render partial tick. */
    public float getAttackProgress(float ageInTicks) {
        AttackType attack = this.getAttackType();
        if (attack == AttackType.NONE) {
            return 0.0F;
        }
        // Recovery holds the interrupted pose instead of rewinding its tick.
        float partialTick = this.getAttackRecoveryTick() >= 0
                ? 0.0F : Mth.clamp(ageInTicks - this.tickCount, 0.0F, 1.0F);
        return Mth.clamp((this.getAttackTick() + partialTick) / attack.duration, 0.0F, 1.0F);
    }

    /** Blends the attack pose back to the current idle/walk pose over six ticks. */
    public float getAttackWeight(float ageInTicks) {
        AttackType attack = this.getAttackType();
        if (attack == AttackType.NONE) {
            return 0.0F;
        }
        float partialTick = Mth.clamp(ageInTicks - this.tickCount, 0.0F, 1.0F);
        int recoveryTick = this.getAttackRecoveryTick();
        if (recoveryTick >= 0) {
            float initialWeight = Mth.clamp(
                    (attack.duration - this.getAttackTick()) / (float) ATTACK_RECOVERY_TICKS,
                    0.0F, 1.0F
            );
            float remaining = 1.0F - Mth.clamp(
                    (recoveryTick + partialTick) / (float) ATTACK_RECOVERY_TICKS,
                    0.0F, 1.0F
            );
            return initialWeight * remaining;
        }
        float attackTick = this.getAttackTick() + partialTick;
        return Mth.clamp(
                (attack.duration - attackTick) / (float) ATTACK_RECOVERY_TICKS,
                0.0F, 1.0F
        );
    }

    protected void beginAttack(AttackType attack) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        this.entityData.set(DATA_ATTACK_RECOVERY_TICK, NO_ATTACK_RECOVERY);
        this.entityData.set(DATA_ATTACK_TICK, 0);
        this.entityData.set(DATA_ATTACK_ID, attack.id);
        if (attack != AttackType.TUNNEL_GRAB) {
            this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        }
        this.level.broadcastEntityEvent(this, (byte) attack.eventId);
        this.playAttackStartSound(attack);
    }

    protected void playAttackStartSound(AttackType attack) {
        if (attack == AttackType.TUNNEL_GRAB) {
            this.playSound(ModSounds.IDLE_BREATH.get(), 1.25F, 0.48F);
        } else if (attack != AttackType.HARPOON) {
            this.playSound(this.getValveSound(), 0.8F,
                    attack == AttackType.PRESSURE_BURST ? 0.62F : 0.72F);
        }
    }

    protected void finishAttack(AttackType attack) {
        this.globalCooldown = 10;
        switch (attack) {
            case CRUSH:
                this.crushCooldown = 38;
                break;
            case HARPOON:
                this.harpoonCooldown = HARPOON_COOLDOWN_TICKS;
                break;
            case DOOR_BASH:
                this.globalCooldown = 18;
                break;
            case TUNNEL_GRAB:
                this.globalCooldown = TUNNEL_GRAB_COOLDOWN_TICKS;
                this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
                break;
            case PRESSURE_BURST:
            case OVERPRESSURE_SLAM:
                this.burstCooldown = 125;
                break;
            default:
                break;
        }
        this.beginAttackRecovery();
    }

    protected void cancelAttack() {
        this.globalCooldown = Math.max(this.globalCooldown, ATTACK_RECOVERY_TICKS);
        if (this.getAttackType() == AttackType.TUNNEL_GRAB) {
            this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        }
        this.beginAttackRecovery();
    }

    private void beginAttackRecovery() {
        if (this.getAttackType() != AttackType.NONE && this.getAttackRecoveryTick() < 0) {
            this.entityData.set(DATA_ATTACK_RECOVERY_TICK, 0);
        }
    }

    private void tickAttackRecovery() {
        int recoveryTick = this.getAttackRecoveryTick();
        if (recoveryTick < 0) {
            return;
        }
        if (recoveryTick + 1 >= ATTACK_RECOVERY_TICKS) {
            this.clearAttackState();
        } else {
            this.entityData.set(DATA_ATTACK_RECOVERY_TICK, recoveryTick + 1);
        }
    }

    private void clearAttackState() {
        this.entityData.set(DATA_ATTACK_ID, AttackType.NONE.id);
        this.entityData.set(DATA_ATTACK_TICK, 0);
        this.entityData.set(DATA_ATTACK_RECOVERY_TICK, NO_ATTACK_RECOVERY);
        this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
    }

    protected void performAttack(AttackType attack, LivingEntity target) {
        LivingEntity activeTarget = this.getTarget();
        if (this.level.isClientSide || this.isPostKillDespawning() || this.isStalking()
                || (attack == AttackType.DOOR_BASH && (activeTarget == null || !activeTarget.isAlive()))
                || (target == null && attack != AttackType.DOOR_BASH)
                || (target != null && !target.isAlive())) {
            return;
        }
        switch (attack) {
            case CRUSH:
                this.performCrush();
                break;
            case HARPOON:
                this.performHarpoon(target);
                break;
            case DOOR_BASH:
                this.performDoorBash();
                break;
            case TUNNEL_GRAB:
                if (target instanceof Player) {
                    this.entityData.set(DATA_GRABBED_TARGET_ID, target.getId());
                }
                break;
            case PRESSURE_BURST:
                this.performPressureBurst();
                break;
            default:
                break;
        }
    }

    /**
     * Grabs through a low opening when the diver's full box cannot follow the
     * player, but a chest-to-chest ray remains clear. Both two- and three-block
     * high rooms are accepted; a broken/open door is not a special case.
     */
    public boolean canTunnelGrab(Player player) {
        if (!this.isAlive() || this.isStalking() || this.isPostKillDespawning()
                || player == null || !player.isAlive() || player.isRemoved() || player.isSpectator()
                || player.level != this.level || player.getBbHeight() > 2.0F) {
            return false;
        }
        double distance = this.distanceTo(player);
        if (distance < TUNNEL_GRAB_MIN_RANGE || distance > TUNNEL_GRAB_MAX_RANGE) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        if (!this.isSolidGrabBlock(feet.below())
                || !this.isGrabBlockEmpty(feet) || !this.isGrabBlockEmpty(feet.above())) {
            return false;
        }
        Vec3 targetChest = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
        return this.hasDirectGrabAccess(targetChest) && this.hasLowGrabCeiling(player);
    }

    /** Checks the target and the space between the diver and the target. */
    private boolean hasLowGrabCeiling(Player player) {
        Vec3 from = this.position();
        Vec3 to = player.position();
        AABB targetBox = this.getBoundingBox().move(to.subtract(from));
        if (this.hasLowGrabCeilingAt(player.blockPosition(), targetBox)) {
            return true;
        }

        // Sample the approach at half-block intervals. The diver's current
        // position is excluded: a roof over the diver alone is not a blocked
        // path to the player. The target itself was checked above.
        double horizontalDistance = Math.hypot(to.x - from.x, to.z - from.z);
        int steps = Math.max(1, Mth.ceil(horizontalDistance * 2.0D));
        for (int i = 1; i < steps; i++) {
            Vec3 point = from.lerp(to, (double) i / (double) steps);
            BlockPos feet = new BlockPos(Mth.floor(point.x), Mth.floor(point.y), Mth.floor(point.z));
            AABB diverBox = this.getBoundingBox().move(point.subtract(from));
            if (this.hasLowGrabCeilingAt(feet, diverBox)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when a y+2/y+3 collision shape intersects the diver box. */
    private boolean hasLowGrabCeilingAt(BlockPos feet, AABB diverBox) {
        for (int offset = 2; offset <= 3; offset++) {
            BlockPos ceiling = feet.above(offset);
            if (!this.isSolidGrabBlock(ceiling)) {
                continue;
            }
            VoxelShape shape = this.level.getBlockState(ceiling).getCollisionShape(this.level, ceiling);
            for (AABB shapeBox : shape.toAabbs()) {
                if (diverBox.intersects(shapeBox.move(ceiling))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isBehindBrokenDoor(Player player) {
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : this.brokenDoorPositions) {
            if (pos.distSqr(feet) <= 4.0D) {
                return true;
            }
        }
        // An opened door is also an accessible broken-opening case. Closed
        // doors never take this branch and remain DOOR_BASH obstacles.
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1))) {
            BlockState state = this.level.getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && state.hasProperty(DoorBlock.OPEN)
                    && state.getValue(DoorBlock.OPEN)) {
                return true;
            }
            if (state.getBlock() instanceof TrapDoorBlock && state.hasProperty(TrapDoorBlock.OPEN)
                    && state.getValue(TrapDoorBlock.OPEN)) {
                return true;
            }
        }
        return false;
    }

    private void rememberBrokenDoor(BlockPos pos) {
        BlockPos immutable = pos.immutable();
        this.brokenDoorPositions.remove(immutable);
        this.brokenDoorPositions.add(immutable);
        while (this.brokenDoorPositions.size() > 16) {
            this.brokenDoorPositions.remove(0);
        }
    }

    private boolean isSolidGrabBlock(BlockPos pos) {
        return !this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty();
    }

    private boolean isGrabBlockEmpty(BlockPos pos) {
        return this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty();
    }

    private boolean hasDirectGrabAccess(Vec3 targetPoint) {
        Vec3 origin = this.position().add(0.0D, 1.5D, 0.0D);
        ClipContext context = new ClipContext(origin, targetPoint,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
        return this.level.clip(context).getType() == HitResult.Type.MISS;
    }

    private boolean isValidGrabbedPlayer(Player player) {
        return !this.isStalking() && !this.isPostKillDespawning()
                && player != null && player.isAlive() && !player.isRemoved() && !player.isSpectator()
                && player.level == this.level;
    }

    /** The held player's center is 2.2 blocks in front of the diver's visor. */
    private Vec3 getTunnelGrabHoldPosition(Player player) {
        Vec3 center = this.getEyePosition().add(this.horizontalViewVector().scale(TUNNEL_GRAB_HOLD_DISTANCE));
        return center.subtract(0.0D, player.getBbHeight() * 0.5D, 0.0D);
    }

    /** Smoothly pull the player to the visor and reject client-side escape input. */
    protected void holdTunnelGrabbedPlayer(Player player) {
        if (!this.isValidGrabbedPlayer(player)) {
            return;
        }
        Vec3 current = player.position();
        Vec3 desired = this.getTunnelGrabHoldPosition(player);
        Vec3 next = current.lerp(desired, 0.32D);
        Vec3 motion = next.subtract(current);
        player.setPos(next);
        player.setDeltaMovement(motion);
        if (player instanceof ServerPlayer) {
            ServerPlayer serverPlayer = (ServerPlayer) player;
            // A large correction is an absolute position update; ordinary
            // interpolation remains velocity-driven and smoothly replicated.
            if (current.distanceTo(desired) > 0.45D && serverPlayer.connection != null) {
                serverPlayer.connection.teleport(next.x, next.y, next.z,
                        serverPlayer.getYRot(), serverPlayer.getXRot());
                serverPlayer.setDeltaMovement(motion);
            }
        }
        this.syncTunnelGrabMotion(player);
        if (this.getAttackTick() % 10 == 0) {
            this.playSound(ModSounds.IDLE_BREATH.get(), 1.35F, 0.42F);
        }
    }

    /** Throw along the saved exit vector, back out of the tunnel cover. */
    protected void throwTunnelGrabbedPlayer(Player player, Vec3 direction) {
        if (!this.isValidGrabbedPlayer(player)) {
            this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
            return;
        }
        Vec3 horizontal = new Vec3(direction.x, 0.0D, direction.z);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            horizontal = this.horizontalViewVector();
        } else {
            horizontal = horizontal.normalize();
        }
        player.hurt(DamageSource.mobAttack(this), TUNNEL_GRAB_DAMAGE);
        if (!player.isAlive() || this.isPostKillDespawning()) {
            this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
            return;
        }
        // LivingEntity.knockback subtracts the supplied vector. Supplying the
        // inverse of the desired exit direction produces the throw impulse.
        player.knockback(1.15D, -horizontal.x, -horizontal.z);
        Vec3 knocked = player.getDeltaMovement();
        player.setDeltaMovement(knocked.x + horizontal.x * 0.35D,
                Math.max(0.55D, knocked.y + 0.20D), knocked.z + horizontal.z * 0.35D);
        this.syncTunnelGrabMotion(player);
        this.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
        this.playSound(this.getCrushSound(), 1.1F, 0.58F);
    }

    private void syncTunnelGrabMotion(Player player) {
        player.hurtMarked = true;
        player.hasImpulse = true;
        player.fallDistance = 0.0F;
        if (player instanceof ServerPlayer) {
            ServerPlayer serverPlayer = (ServerPlayer) player;
            if (serverPlayer.connection != null) {
                serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
            }
        }
    }

    protected boolean canHarm(LivingEntity entity) {
        return !this.isStalking() && !this.isPostKillDespawning()
                && entity != this && entity.isAlive() && !(entity instanceof BrassDiverEntity);
    }

    /** A short-range clamp: damage, a pull toward the diver, and a brief pin. */
    private void performCrush() {
        if (this.level.isClientSide || this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        Vec3 forward = this.horizontalViewVector();
        AABB area = this.getBoundingBox().inflate(2.1D, 0.8D, 2.1D);
        List<LivingEntity> victims = this.level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                this::canHarm
        );
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        boolean connected = false;

        for (LivingEntity victim : victims) {
            Vec3 offset = victim.position().subtract(this.position());
            Vec3 horizontal = new Vec3(offset.x, 0.0D, offset.z);
            double distance = horizontal.length();
            if (distance > 3.65D || (distance > 0.001D && horizontal.normalize().dot(forward) < -0.15D)) {
                continue;
            }
            if (victim.hurt(DamageSource.mobAttack(this), damage)) {
                if (this.isPostKillDespawning()) {
                    return;
                }
                connected = true;
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 65, 2), this);
                victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 1), this);
                victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3D, 1.0D, 0.3D));
                if (distance > 0.001D) {
                    Vec3 pull = horizontal.normalize().scale(-0.32D);
                    victim.push(pull.x, 0.025D, pull.z);
                }
            }
        }

        if (connected) {
            this.playSound(this.getCrushSound(), 1.35F, 0.72F);
            this.spawnImpactParticles(this.getX() + forward.x * 1.8D,
                    this.getY() + 1.0D, this.getZ() + forward.z * 1.8D, 22);
        }
    }

    /** Approximate server-side spool anchor; the client renderer uses the exact animated bone. */
    private Vec3 getChainAnchorPosition() {
        Vec3 forward = this.horizontalViewVector();
        Vec3 right = new Vec3(-forward.z, 0.0D, forward.x);
        return this.position().add(0.0D, 1.20D, 0.0D)
                .add(forward.scale(0.55D)).add(right.scale(0.72D));
    }

    /** Fires the hook; the chain and pull are handled after a real collision. */
    private void performHarpoon(LivingEntity target) {
        if (target == null || !target.isAlive() || target instanceof BrassDiverEntity
                || this.isStalking() || this.isPostKillDespawning() || this.isChaining()
                || this.entityData.get(DATA_CHAIN_PROJECTILE_ID) >= 0
                || this.distanceTo(target) > HARPOON_RANGE || !this.hasLineOfSight(target)) {
            return;
        }
        Vec3 origin = this.getChainAnchorPosition();
        Vec3 aim = new Vec3(target.getX(), target.getY() + target.getEyeHeight() * 0.7D, target.getZ());
        Vec3 direction = aim.subtract(origin).normalize();

        // Range is measured from the diver, while the visible projectile starts
        // at the offset chain anchor. This keeps a target at exactly 30 blocks
        // reachable without letting the anchor extension increase the range.
        HarpoonEntity hook = new HarpoonEntity(ModEntities.HARPOON.get(), this, this.level, this.position());
        hook.setPos(origin.x, origin.y, origin.z);
        // Keep the entity hook on a straight chain trajectory so a 30-block
        // shot stays on its aim. PlayerHarpoonEntity physics are independent.
        hook.setNoGravity(true);
        hook.shoot(direction.x, direction.y, direction.z, HARPOON_SPEED, 0.0F);
        if (this.level.addFreshEntity(hook)) {
            this.trackChainProjectile(hook);
            this.playSound(this.getHarpoonSound(), 1.15F, 0.78F);
        }
    }

    private List<BlockPos> findDoorBashBlocks() {
        List<BlockPos> blocks = new ArrayList<>();
        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            // Noise investigation may continue on foot, but it never gives
            // permission to destroy doors, gates, trapdoors or glass.
            return blocks;
        }
        Vec3 destination = target.position();
        Vec3 direction = new Vec3(destination.x - this.getX(), 0.0D, destination.z - this.getZ());
        double targetDistance = direction.length();
        direction = direction.lengthSqr() < 1.0E-6D ? this.horizontalViewVector() : direction.normalize();
        double maxForward = targetDistance > 1.0E-6D ? Math.min(2.5D, targetDistance) : 2.5D;
        AABB area = this.getBoundingBox().inflate(2.5D, 0.0D, 2.5D);
        BlockPos min = new BlockPos(Mth.floor(area.minX), Mth.floor(this.getY()) - 1, Mth.floor(area.minZ));
        BlockPos max = new BlockPos(Mth.floor(area.maxX - 1.0E-7D), Mth.floor(area.maxY),
                Mth.floor(area.maxZ - 1.0E-7D));
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = this.level.getBlockState(pos);
            if (!isDoorBashBlock(state)) {
                continue;
            }
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 offset = new Vec3(center.x - this.getX(), 0.0D, center.z - this.getZ());
            if (offset.lengthSqr() > 2.5D * 2.5D) {
                continue;
            }
            double forward = offset.dot(direction);
            Vec3 perpendicular = offset.subtract(direction.scale(forward));
            if (forward >= 0.0D && forward <= maxForward
                    && perpendicular.lengthSqr() <= 1.5D * 1.5D
                    && this.isDoorBashObstruction(pos, state, direction)) {
                blocks.add(pos.immutable());
            }
        }
        return blocks;
    }

    private static boolean isDoorBashBlock(BlockState state) {
        return state.getBlock() instanceof DoorBlock
                || state.getBlock() instanceof FenceGateBlock
                || state.getBlock() instanceof TrapDoorBlock
                || isGlass(state);
    }

    /** Only a collision shape touching the immediate approach is an obstruction. */
    private boolean isDoorBashObstruction(BlockPos pos, BlockState state, Vec3 direction) {
        // Vanilla open doors/gates/trapdoors can retain a thin panel collision
        // shape even though their LAND pathfinding state is passable. Never
        // mistake that panel for permission to destroy an open passage.
        if (state.hasProperty(BlockStateProperties.OPEN) && state.getValue(BlockStateProperties.OPEN)) {
            return false;
        }
        VoxelShape shape = state.getCollisionShape(this.level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        AABB pathBox = this.getBoundingBox()
                .inflate(DOOR_BASH_PATH_INFLATE, 0.0D, DOOR_BASH_PATH_INFLATE)
                .expandTowards(direction.scale(DOOR_BASH_PATH_REACH));
        for (AABB shapeBox : shape.toAabbs()) {
            if (pathBox.intersects(shapeBox.move(pos))) {
                return true;
            }
        }
        return false;
    }

    private void performDoorBash() {
        LivingEntity target = this.getTarget();
        if (this.level.isClientSide || this.isStalking() || this.isPostKillDespawning()
                || target == null || !target.isAlive()
                || !ForgeEventFactory.getMobGriefingEvent(this.level, this)) {
            return;
        }
        boolean broken = false;
        for (BlockPos pos : this.findDoorBashBlocks()) {
            LivingEntity activeTarget = this.getTarget();
            if (activeTarget == null || !activeTarget.isAlive()) {
                return;
            }
            BlockState state = this.level.getBlockState(pos);
            if (!isDoorBashBlock(state)) {
                continue;
            }
            if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock) {
                this.rememberBrokenDoor(pos);
            }
            this.level.destroyBlock(pos, true);
            this.level.playSound(null, pos, state.getSoundType().getBreakSound(),
                    SoundSource.HOSTILE, 1.15F, 0.55F);
            broken = true;
        }
        if (broken) {
            this.playSound(this.getCrushSound(), 1.1F, 0.55F);
        }
    }

    /** A radial valve vent. It has no beam, no sonic boom and no darkness effect. */
    private void performPressureBurst() {
        if (this.level.isClientSide || this.isStalking() || this.isPostKillDespawning()) {
            return;
        }
        final double radius = 5.4D;
        AABB area = this.getBoundingBox().inflate(radius, 1.4D, radius);
        List<LivingEntity> victims = this.level.getEntitiesOfClass(
                LivingEntity.class,
                area,
                this::canHarm
        );
        boolean connected = false;
        for (LivingEntity victim : victims) {
            Vec3 offset = victim.position().subtract(this.position());
            Vec3 horizontal = new Vec3(offset.x, 0.0D, offset.z);
            double distance = horizontal.length();
            if (distance > radius || !this.hasLineOfSight(victim)) {
                continue;
            }
            if (victim.hurt(DamageSource.mobAttack(this), 25.0F)) {
                if (this.isPostKillDespawning()) {
                    return;
                }
                connected = true;
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 85, 1), this);
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
                if (distance > 0.001D) {
                    Vec3 push = horizontal.normalize().scale(0.82D);
                    victim.push(push.x, 0.08D, push.z);
                }
            }
        }

        this.spawnPressureRing();
        this.playSound(this.getBurstSound(), 1.5F, 0.65F);
        if (connected) {
            this.spawnImpactParticles(this.getX(), this.getY() + 1.0D, this.getZ(), 36);
        }
    }

    protected Vec3 horizontalViewVector() {
        Vec3 view = this.getViewVector(1.0F);
        Vec3 horizontal = new Vec3(view.x, 0.0D, view.z);
        return horizontal.lengthSqr() < 1.0E-5D ? new Vec3(0.0D, 0.0D, 1.0D) : horizontal.normalize();
    }

    private void spawnImpactParticles(double x, double y, double z, int count) {
        if (this.level instanceof ServerLevel) {
            ServerLevel serverLevel = (ServerLevel) this.level;
            serverLevel.sendParticles(ParticleTypes.BUBBLE, x, y, z, count, 0.45D, 0.35D, 0.45D, 0.08D);
            serverLevel.sendParticles(ParticleTypes.CLOUD, x, y, z, Math.max(4, count / 3), 0.3D, 0.25D, 0.3D, 0.025D);
        }
    }

    private void spawnPressureRing() {
        if (!(this.level instanceof ServerLevel)) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level;
        for (int ring = 0; ring < 3; ring++) {
            double radius = 1.4D + ring * 1.75D;
            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI * 2.0D / 40.0D;
                double x = this.getX() + Math.cos(angle) * radius;
                double z = this.getZ() + Math.sin(angle) * radius;
                serverLevel.sendParticles(ParticleTypes.BUBBLE,
                        x, this.getY() + 0.18D + ring * 0.28D, z,
                        1, 0.0D, 0.08D, 0.0D, 0.035D);
            }
        }
        serverLevel.sendParticles(ParticleTypes.CLOUD,
                this.getX(), this.getY() + 0.8D, this.getZ(),
                28, 2.8D, 0.35D, 2.8D, 0.04D);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level.isClientSide) {
            return;
        }
        Player player = event.player;
        boolean running = player.isSprinting() && !player.isCrouching();
        boolean jumping = running && !player.isOnGround() && player.getDeltaMovement().y > 0.0D;
        if ((running || jumping) && player.level instanceof ServerLevel) {
            emitNoise((ServerLevel) player.level,
                    player.getX(), player.getY(), player.getZ());
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel) {
            BlockPos pos = event.getPos();
            emitNoise((ServerLevel) event.getLevel(),
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        emitBlockNoise(event);
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        emitBlockNoise(event);
    }

    private static void emitBlockNoise(BlockEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel)) {
            return;
        }
        BlockPos pos = event.getPos();
        ServerLevel level = (ServerLevel) event.getLevel();
        BlockState state = event.getState();
        if (event instanceof BlockEvent.BreakEvent
                && (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock)) {
            AABB area = new AABB(pos).inflate(NOISE_RADIUS);
            for (BrassDiverEntity diver : level.getEntitiesOfClass(BrassDiverEntity.class, area)) {
                diver.rememberBrokenDoor(pos);
            }
        }
        emitNoise(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
    }

    private static void emitNoise(ServerLevel level, double x, double y, double z) {
        Vec3 noise = new Vec3(x, y, z);
        AABB area = new AABB(
                x - NOISE_RADIUS, y - NOISE_RADIUS, z - NOISE_RADIUS,
                x + NOISE_RADIUS, y + NOISE_RADIUS, z + NOISE_RADIUS
        );
        for (BrassDiverEntity diver : level.getEntitiesOfClass(BrassDiverEntity.class, area)) {
            if (diver.getTarget() == null && diver.isAlive()
                    && diver.distanceToSqr(x, y, z) <= NOISE_RADIUS * NOISE_RADIUS) {
                // Only investigate the saved position. Never setTarget(player),
                // so a noise behind a wall cannot become direct aggro.
                diver.hearNoise(noise);
            }
        }
    }

    @Override
    public void handleEntityEvent(byte eventId) {
        if (this.level.isClientSide && AttackType.byEvent(eventId) != AttackType.NONE) {
            // A small client-side valve puff supplements the server-authoritative hit effects.
            for (int i = 0; i < 10; i++) {
                double angle = this.random.nextDouble() * Math.PI * 2.0D;
                this.level.addParticle(ParticleTypes.BUBBLE,
                        this.getX() + Math.cos(angle) * 0.65D,
                        this.getY() + 3.25D,
                        this.getZ() + Math.sin(angle) * 0.65D,
                        Math.cos(angle) * 0.08D, 0.12D, Math.sin(angle) * 0.08D);
            }
        }
        super.handleEntityEvent(eventId);
    }

    /** Selects an attack without changing the ordinary diver's cooldown rules. */
    protected AttackType chooseAttack(double distance) {
        if (this.isStalking() || this.isPostKillDespawning()) {
            return AttackType.NONE;
        }
        LivingEntity target = this.getTarget();
        // A confined player must not be answered with a crush or a hook that
        // cannot fit through the opening. This check intentionally comes first.
        if (target instanceof Player && this.canTunnelGrab((Player) target)) {
            return AttackType.TUNNEL_GRAB;
        }
        if (distance <= 3.7D) {
            if (this.burstCooldown <= 0 && this.random.nextInt(4) == 0) {
                return AttackType.PRESSURE_BURST;
            }
            if (this.crushCooldown <= 0) {
                return AttackType.CRUSH;
            }
        }
        if (distance <= 5.5D && this.burstCooldown <= 0 && this.random.nextInt(3) == 0) {
            return AttackType.PRESSURE_BURST;
        }
        if (distance >= HARPOON_PRIORITY_MIN_RANGE && distance <= HARPOON_RANGE
                && this.harpoonCooldown <= 0 && target != null && this.hasLineOfSight(target)) {
            return AttackType.HARPOON;
        }
        // Preserve the old close-range fallback when no crush was selected.
        if (distance < HARPOON_PRIORITY_MIN_RANGE && this.harpoonCooldown <= 0) {
            return AttackType.HARPOON;
        }
        return AttackType.NONE;
    }

    /** Allows a variant attack to finish on its own impact/recovery timeline. */
    protected boolean isAttackComplete(AttackType attack, int attackTick) {
        return attackTick >= attack.duration;
    }

    public enum AttackType {
        NONE(0, 0, 0, 0),
        CRUSH(1, 36, 18, 60),
        HARPOON(2, 44, 20, 61),
        PRESSURE_BURST(3, 52, 26, 62),
        OVERPRESSURE_SLAM(4, 40, 12, 63),
        DOOR_BASH(5, 30, 12, 64),
        TUNNEL_GRAB(6, TUNNEL_GRAB_DURATION_TICKS, TUNNEL_GRAB_HIT_TICK, 65);

        private final int id;
        private final int duration;
        private final int hitTick;
        private final int eventId;

        AttackType(int id, int duration, int hitTick, int eventId) {
            this.id = id;
            this.duration = duration;
            this.hitTick = hitTick;
            this.eventId = eventId;
        }

        public int getDuration() {
            return this.duration;
        }

        public static AttackType byId(int id) {
            for (AttackType type : values()) {
                if (type.id == id) {
                    return type;
                }
            }
            return NONE;
        }

        public static AttackType byEvent(int eventId) {
            for (AttackType type : values()) {
                if (type.eventId == eventId && type != NONE) {
                    return type;
                }
            }
            return NONE;
        }
    }

    /** Server-authoritative tunnel grab; the client receives the attack and target IDs. */
    private static final class DiverTunnelGrabGoal extends Goal {
        private final BrassDiverEntity diver;
        private Player player;
        private Vec3 throwDirection = Vec3.ZERO;
        private int attackTick;
        private boolean thrown;

        private DiverTunnelGrabGoal(BrassDiverEntity diver) {
            this.diver = diver;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.diver.getTarget();
            return this.diver.isAlive() && !this.diver.isStalking() && !this.diver.isPostKillDespawning()
                    && !this.diver.isChaining() && !this.diver.isPressureVenting()
                    && this.diver.getAttackType() == AttackType.NONE && this.diver.globalCooldown <= 0
                    && target instanceof Player && this.diver.canTunnelGrab((Player) target);
        }

        @Override
        public boolean canContinueToUse() {
            if (!this.diver.isAlive() || this.diver.isStalking() || this.diver.isPostKillDespawning()
                    || this.player == null || !this.diver.isValidGrabbedPlayer(this.player)
                    || this.diver.getTarget() != this.player
                    || this.diver.getAttackType() != AttackType.TUNNEL_GRAB
                    || this.diver.getAttackRecoveryTick() >= 0) {
                return false;
            }
            // Before the hand closes, the target must still be in the same
            // narrow opening. During the hold it is intentionally pulled out.
            return this.attackTick >= AttackType.TUNNEL_GRAB.hitTick
                    || this.diver.canTunnelGrab(this.player);
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.player = (Player) this.diver.getTarget();
            this.attackTick = 0;
            this.thrown = false;
            // The diver is outside the opening; the vector toward the diver
            // leads back through the entrance instead of deeper into cover.
            Vec3 offset = this.diver.position().subtract(this.player.position());
            this.throwDirection = new Vec3(offset.x, 0.0D, offset.z);
            if (this.throwDirection.lengthSqr() < 1.0E-6D) {
                this.throwDirection = this.diver.horizontalViewVector();
            } else {
                this.throwDirection = this.throwDirection.normalize();
            }
            this.diver.getNavigation().stop();
            this.diver.beginAttack(AttackType.TUNNEL_GRAB);
            this.diver.entityData.set(DATA_GRABBED_TARGET_ID, this.player.getId());
        }

        @Override
        public void tick() {
            if (this.player == null) {
                return;
            }
            if (this.diver.isStalking() || this.diver.isPostKillDespawning()) {
                if (this.diver.getAttackType() == AttackType.TUNNEL_GRAB
                        && this.diver.getAttackRecoveryTick() < 0) {
                    this.diver.cancelAttack();
                }
                return;
            }
            this.diver.getNavigation().stop();
            this.diver.getLookControl().setLookAt(this.player, 35.0F, 35.0F);
            this.attackTick++;
            this.diver.setAttackTick(this.attackTick);
            if (this.attackTick == AttackType.TUNNEL_GRAB.hitTick) {
                this.diver.performAttack(AttackType.TUNNEL_GRAB, this.player);
            }
            if (this.attackTick >= AttackType.TUNNEL_GRAB.hitTick
                    && this.attackTick < AttackType.TUNNEL_GRAB.hitTick + TUNNEL_GRAB_HOLD_TICKS) {
                this.diver.holdTunnelGrabbedPlayer(this.player);
            }
            if (!this.thrown && this.attackTick >= TUNNEL_GRAB_THROW_TICK) {
                this.thrown = true;
                this.diver.throwTunnelGrabbedPlayer(this.player, this.throwDirection);
            }
            if (this.attackTick >= AttackType.TUNNEL_GRAB.duration) {
                this.diver.finishAttack(AttackType.TUNNEL_GRAB);
            }
        }

        @Override
        public void stop() {
            if (this.diver.getAttackType() == AttackType.TUNNEL_GRAB
                    && this.diver.getAttackRecoveryTick() < 0) {
                this.diver.cancelAttack();
            }
            this.diver.entityData.set(DATA_GRABBED_TARGET_ID, NO_GRABBED_TARGET);
            this.player = null;
            this.attackTick = 0;
            this.thrown = false;
        }
    }

    /** Breaks a small path obstruction before ordinary combat selects an attack. */
    private static final class DiverDoorBashGoal extends Goal {
        private final BrassDiverEntity diver;
        private int attackTick;
        private boolean hitDone;

        private DiverDoorBashGoal(BrassDiverEntity diver) {
            this.diver = diver;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.diver.getTarget();
            if (!this.diver.isAlive() || this.diver.isStalking() || this.diver.isPostKillDespawning()
                    || this.diver.isChaining() || this.diver.isPressureVenting()
                    || this.diver.getAttackType() != AttackType.NONE || this.diver.globalCooldown > 0
                    || target == null || !target.isAlive()
                    || !ForgeEventFactory.getMobGriefingEvent(this.diver.level, this.diver)) {
                return false;
            }
            return !this.diver.findDoorBashBlocks().isEmpty();
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.diver.getTarget();
            return this.diver.isAlive() && !this.diver.isStalking() && !this.diver.isPostKillDespawning()
                    && target != null && target.isAlive()
                    && this.diver.getAttackType() == AttackType.DOOR_BASH
                    && this.diver.getAttackRecoveryTick() < 0;
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.attackTick = 0;
            this.hitDone = false;
            this.diver.getNavigation().stop();
            this.diver.beginAttack(AttackType.DOOR_BASH);
        }

        @Override
        public void tick() {
            LivingEntity target = this.diver.getTarget();
            if (this.diver.isStalking() || this.diver.isPostKillDespawning()
                    || target == null || !target.isAlive()) {
                if (this.diver.getAttackType() == AttackType.DOOR_BASH
                        && this.diver.getAttackRecoveryTick() < 0) {
                    this.diver.cancelAttack();
                }
                return;
            }
            this.diver.getNavigation().stop();
            this.attackTick++;
            this.diver.setAttackTick(this.attackTick);
            if (!this.hitDone && this.attackTick >= AttackType.DOOR_BASH.hitTick) {
                this.hitDone = true;
                this.diver.performAttack(AttackType.DOOR_BASH, target);
            }
            if (this.attackTick >= AttackType.DOOR_BASH.duration) {
                this.diver.finishAttack(AttackType.DOOR_BASH);
            }
        }

        @Override
        public void stop() {
            if (this.diver.getAttackType() == AttackType.DOOR_BASH
                    && this.diver.getAttackRecoveryTick() < 0) {
                this.diver.cancelAttack();
            }
            if (this.diver.getTarget() == null && this.diver.heardNoise != null) {
                Vec3 noise = this.diver.heardNoise;
                this.diver.getNavigation().moveTo(noise.x, noise.y, noise.z, 1.0D);
            }
        }
    }

    /** Director observation: motionless and quiet until proximity, eye contact or time. */
    private static final class DiverStalkGoal extends Goal {
        private final BrassDiverEntity diver;

        private DiverStalkGoal(BrassDiverEntity diver) {
            this.diver = diver;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.diver.isStalking();
        }

        @Override
        public boolean canContinueToUse() {
            return this.diver.isStalking();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.diver.getNavigation().stop();
        }

        @Override
        public void tick() {
            Player player = this.diver.stalkPlayer;
            if (player != null && this.diver.isValidStalkPlayer(player)) {
                this.diver.getNavigation().stop();
                this.diver.getLookControl().setLookAt(player, 20.0F, 20.0F);
            }
        }

        @Override
        public void stop() {
            // finishStalk() has already issued the next hunt navigation path.
            // Stopping here would cancel that path before the combat goal ticks.
        }
    }

    /** A killed player's diver retreats, ignores all prey/noise, then leaves silently. */
    private static final class DiverPostKillRetreatGoal extends Goal {
        private final BrassDiverEntity diver;

        private DiverPostKillRetreatGoal(BrassDiverEntity diver) {
            this.diver = diver;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.diver.isPostKillDespawning();
        }

        @Override
        public boolean canContinueToUse() {
            return this.diver.isPostKillDespawning();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.diver.setTarget(null);
        }

        @Override
        public void stop() {
            this.diver.getNavigation().stop();
        }
    }

    /** Server-authoritative attack timing; the client only receives the animation state. */
    private static final class DiverCombatGoal extends Goal {
        private final BrassDiverEntity diver;
        private AttackType attack = AttackType.NONE;
        private int attackTick;
        private boolean hitDone;

        private DiverCombatGoal(BrassDiverEntity diver) {
            this.diver = diver;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.diver.getTarget();
            return !this.diver.isStalking() && !this.diver.isPostKillDespawning()
                    && target != null && target.isAlive()
                    && this.diver.distanceToSqr(target) <= HARPOON_RANGE * HARPOON_RANGE;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = this.diver.getTarget();
            return !this.diver.isStalking() && !this.diver.isPostKillDespawning()
                    && target != null && target.isAlive()
                    && (this.attack != AttackType.NONE
                    || this.diver.distanceToSqr(target) <= CHAIN_BREAK_DISTANCE * CHAIN_BREAK_DISTANCE);
        }

        @Override
        public boolean isInterruptable() {
            return this.attack == AttackType.NONE;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            this.attack = AttackType.NONE;
            this.attackTick = 0;
            this.hitDone = false;
        }

        @Override
        public void stop() {
            if (this.attack != AttackType.NONE) {
                this.diver.cancelAttack();
            }
            this.attack = AttackType.NONE;
            this.attackTick = 0;
            this.hitDone = false;
            this.diver.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (this.diver.isStalking() || this.diver.isPostKillDespawning()) {
                // A goal that was already running when observation began must
                // not get one last impact callback before the selector stops it.
                this.attack = AttackType.NONE;
                this.attackTick = 0;
                this.hitDone = false;
                this.diver.chainCrushPending = false;
                this.diver.getNavigation().stop();
                return;
            }
            if (this.diver.chainCrushPending && !this.diver.isChaining()
                    && this.diver.getAttackType() == AttackType.NONE) {
                LivingEntity pendingTarget = this.diver.getTarget();
                if (pendingTarget != null && pendingTarget.isAlive()) {
                    this.diver.chainCrushPending = false;
                    this.attack = AttackType.CRUSH;
                    this.attackTick = 0;
                    this.hitDone = false;
                    this.diver.getNavigation().stop();
                    this.diver.getLookControl().setLookAt(pendingTarget, 35.0F, 35.0F);
                    this.diver.beginAttack(AttackType.CRUSH);
                    return;
                }
                this.diver.chainCrushPending = false;
            }

            if (this.diver.isChaining()) {
                this.diver.getNavigation().stop();
                LivingEntity chained = this.diver.getChainTarget();
                if (chained != null) {
                    this.diver.getLookControl().setLookAt(chained, 35.0F, 35.0F);
                }
                return;
            }

            LivingEntity target = this.diver.getTarget();
            if (target == null) {
                return;
            }
            if (this.diver.isPressureVenting()) {
                this.diver.getNavigation().stop();
                return;
            }
            this.diver.getLookControl().setLookAt(target, 35.0F, 35.0F);

            if (this.attack != AttackType.NONE) {
                this.diver.getNavigation().stop();
                this.attackTick++;
                this.diver.setAttackTick(this.attackTick);
                if (!this.hitDone && this.attackTick >= this.attack.hitTick) {
                    this.hitDone = true;
                    this.diver.performAttack(this.attack, target);
                }
                if (this.diver.isAttackComplete(this.attack, this.attackTick)) {
                    AttackType finished = this.attack;
                    this.attack = AttackType.NONE;
                    this.attackTick = 0;
                    this.hitDone = false;
                    this.diver.finishAttack(finished);
                }
                return;
            }

            // The synced attack ID remains active during its recovery tail.
            // Do not start another attack or replace that fading pose early.
            if (this.diver.getAttackType() != AttackType.NONE) {
                return;
            }

            double distance = this.diver.distanceTo(target);
            if (distance > 2.65D) {
                this.diver.getNavigation().moveTo(target, 1.0D);
            } else {
                this.diver.getNavigation().stop();
            }

            if (this.diver.globalCooldown > 0 || !this.diver.hasLineOfSight(target)) {
                return;
            }
            AttackType next = this.diver.chooseAttack(distance);
            if (next == AttackType.TUNNEL_GRAB) {
                // The dedicated goal owns the hold/throw timeline and its
                // revalidation; never run grab through the generic hit timer.
                return;
            }
            if (next != AttackType.NONE) {
                this.attack = next;
                this.attackTick = 0;
                this.hitDone = false;
                this.diver.getNavigation().stop();
                this.diver.beginAttack(next);
            }
        }

    }
}
