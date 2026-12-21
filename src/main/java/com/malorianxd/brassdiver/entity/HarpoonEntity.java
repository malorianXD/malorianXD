package com.malorianxd.brassdiver.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * The hook at the end of the diver's chain. The legacy class/registry name is
 * kept for save compatibility; this is intentionally not an AbstractArrow.
 */
public class HarpoonEntity extends Projectile {
    public static final int MAX_FLIGHT_TICKS = 20;
    public static final double MAX_FLIGHT_DISTANCE = BrassDiverEntity.HARPOON_RANGE;

    @Nullable
    private Vec3 rangeOrigin;

    public HarpoonEntity(EntityType<HarpoonEntity> type, Level level) {
        super(type, level);
    }

    public HarpoonEntity(EntityType<HarpoonEntity> type, LivingEntity owner, Level level) {
        super(type, level);
        this.setOwner(owner);
        this.rangeOrigin = owner.position();
    }

    public HarpoonEntity(EntityType<HarpoonEntity> type, LivingEntity owner, Level level, Vec3 rangeOrigin) {
        this(type, owner, level);
        this.rangeOrigin = rangeOrigin;
    }

    @Override
    protected void defineSynchedData() {
        // The owner remains server-side; the diver synchronizes the hook ID.
    }

    @Override
    public Packet<?> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.rangeOrigin != null) {
            tag.putDouble("HookOriginX", this.rangeOrigin.x);
            tag.putDouble("HookOriginY", this.rangeOrigin.y);
            tag.putDouble("HookOriginZ", this.rangeOrigin.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("HookOriginX") && tag.contains("HookOriginY") && tag.contains("HookOriginZ")) {
            this.rangeOrigin = new Vec3(tag.getDouble("HookOriginX"),
                    tag.getDouble("HookOriginY"), tag.getDouble("HookOriginZ"));
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (this.getOwner() instanceof BrassDiverEntity && entity instanceof BrassDiverEntity) {
            return false;
        }
        return super.canHitEntity(entity)
                && entity instanceof LivingEntity
                && entity != this.getOwner()
                && entity.isAlive()
                && !entity.isSpectator();
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 velocity = this.getDeltaMovement();
        Vec3 start = this.position();
        if (this.tickCount > MAX_FLIGHT_TICKS || (!this.level.isClientSide
                && (!this.hasActiveDiverOwner() || this.isBeyondFlightRange(start)))) {
            this.breakHook();
            return;
        }
        Vec3 end = start.add(velocity);
        boolean rangeLimited = false;
        if (!this.level.isClientSide) {
            Vec3 cappedEnd = this.capFlightEnd(start, end);
            rangeLimited = cappedEnd.distanceToSqr(end) > 1.0E-12D;
            end = cappedEnd;
        }

        if (!this.level.isClientSide) {
            BlockHitResult blockHit = this.level.clip(new ClipContext(
                    start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this
            ));
            Vec3 collisionEnd = blockHit.getType() == HitResult.Type.MISS
                    ? end : blockHit.getLocation();
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    this.level,
                    this,
                    start,
                    collisionEnd,
                    this.getBoundingBox().expandTowards(end.subtract(start)).inflate(0.3D),
                    this::canHitEntity
            );

            if (entityHit != null) {
                this.setPos(entityHit.getLocation().x, entityHit.getLocation().y, entityHit.getLocation().z);
                this.hitLivingEntity(entityHit.getEntity());
                return;
            }
            if (blockHit.getType() != HitResult.Type.MISS) {
                this.setPos(blockHit.getLocation().x, blockHit.getLocation().y, blockHit.getLocation().z);
                this.breakHook();
                return;
            }
        }

        this.setPos(end.x, end.y, end.z);
        if (rangeLimited) {
            this.breakHook();
            return;
        }
        double inertia = this.isInWater() ? 0.82D : 0.985D;
        Vec3 nextVelocity = velocity.scale(inertia);
        if (!this.isNoGravity()) {
            nextVelocity = nextVelocity.add(0.0D, -0.025D, 0.0D);
        }
        this.setDeltaMovement(nextVelocity);
        this.updateRotation();

        if (this.level.isClientSide && this.tickCount % 2 == 0) {
            this.level.addParticle(ParticleTypes.BUBBLE,
                    this.getX(), this.getY(), this.getZ(),
                    0.0D, 0.025D, 0.0D);
        }
    }

    private boolean hasActiveDiverOwner() {
        if (!(this.getOwner() instanceof BrassDiverEntity)) {
            return false;
        }
        BrassDiverEntity diver = (BrassDiverEntity) this.getOwner();
        return diver.isAlive() && !diver.isStalking() && !diver.isPostKillDespawning();
    }

    private boolean isBeyondFlightRange(Vec3 start) {
        return this.rangeOrigin != null
                && start.distanceToSqr(this.rangeOrigin) > MAX_FLIGHT_DISTANCE * MAX_FLIGHT_DISTANCE;
    }

    /** Clips the actual ray to the diver-centred range sphere, preserving its direction. */
    private Vec3 capFlightEnd(Vec3 start, Vec3 end) {
        if (this.rangeOrigin == null
                || end.distanceToSqr(this.rangeOrigin) <= MAX_FLIGHT_DISTANCE * MAX_FLIGHT_DISTANCE) {
            return end;
        }
        Vec3 delta = end.subtract(start);
        double a = delta.lengthSqr();
        if (a <= 1.0E-12D) {
            return start;
        }
        Vec3 offset = start.subtract(this.rangeOrigin);
        double b = 2.0D * offset.dot(delta);
        double c = offset.lengthSqr() - MAX_FLIGHT_DISTANCE * MAX_FLIGHT_DISTANCE;
        double discriminant = b * b - 4.0D * a * c;
        if (discriminant < 0.0D) {
            return start;
        }
        // The start is inside the sphere (checked by the caller), so the
        // larger quadratic root is the exit point on this forward segment.
        double t = (-b + Math.sqrt(discriminant)) / (2.0D * a);
        t = Math.max(0.0D, Math.min(1.0D, t));
        return start.add(delta.scale(t));
    }

    private void hitLivingEntity(Entity entity) {
        if (!(this.getOwner() instanceof BrassDiverEntity) || !(entity instanceof LivingEntity)) {
            this.breakHook();
            return;
        }
        BrassDiverEntity diver = (BrassDiverEntity) this.getOwner();
        if (!diver.isAlive() || diver.isStalking() || diver.isPostKillDespawning()) {
            this.breakHook();
            return;
        }
        LivingEntity target = (LivingEntity) entity;
        if (target instanceof BrassDiverEntity) {
            this.breakHook();
            return;
        }

        // Full physical damage goes through the normal hurt/armor path. A
        // weakened target can therefore be killed; no health floor or execution
        // safeguard is applied before the vanilla damage calculation.
        target.hurt(DamageSource.indirectMobAttack(this, diver).setProjectile(),
                diver.getHarpoonDamage());
        diver.clearChainProjectile(this);
        if (diver.isPostKillDespawning() || !target.isAlive()) {
            this.discard();
            return;
        }
        diver.attachChain(target);
        this.discard();
    }

    private void breakHook() {
        if (!this.level.isClientSide && this.getOwner() instanceof BrassDiverEntity) {
            BrassDiverEntity diver = (BrassDiverEntity) this.getOwner();
            diver.clearChainProjectile(this);
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.discard();
    }
}
