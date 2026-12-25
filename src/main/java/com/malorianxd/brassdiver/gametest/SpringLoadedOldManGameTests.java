package com.malorianxd.brassdiver.gametest;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModItems;
import com.malorianxd.brassdiver.spawner.SpringLoadedOldManDirector;
import com.malorianxd.brassdiver.spawner.SpringLoadedOldManSpawnRules;
import com.malorianxd.brassdiver.util.OldManAnimationMath;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/** Deterministic regression coverage for the independent old-man director. */
@GameTestHolder(BrassDiverMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpringLoadedOldManGameTests {
    private static final String TEMPLATE = "brassdiver_test";
    private static final String BATCH = "oldManBatch";
    private static final BlockPos OLD_MAN_POS = new BlockPos(17, 2, 17);

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void michaelSpearEggUsesModTab(GameTestHelper helper) {
        check(helper, ModItems.BRASS_DIVER_SPAWN_EGG.get().getItemCategory() == BrassDiverMod.CREATIVE_TAB,
                "Michael's Spear egg left the Brass Diver tab", null);
        check(helper, ModItems.BROKEN_SPEAR_SPAWN_EGG.get().getItemCategory() == BrassDiverMod.CREATIVE_TAB,
                "Broken Spear egg tab regressed", null);
        check(helper, ModItems.SPRING_LOADED_OLD_MAN_SPAWN_EGG.get().getItemCategory() == BrassDiverMod.CREATIVE_TAB,
                "Old man egg is not in the mod tab", null);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void oldManAttributesAndPostures(GameTestHelper helper) throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        try {
            check(helper, oldMan.getMaxHealth() == 100.0F
                            && oldMan.getAttributeValue(Attributes.ARMOR) == 4.0D
                            && oldMan.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 0.5D
                            && oldMan.getAttributeValue(Attributes.ATTACK_DAMAGE) == 9.0D,
                    "Old man attributes do not match the spec", oldMan);
            check(helper, oldMan.getBbWidth() == 1.2F && oldMan.getBbHeight() == 6.5F,
                    "Standing hitbox is not 1.2 x 6.5", oldMan);
            setFloatData(oldMan, "DATA_FOLD", 1.0F);
            oldMan.refreshDimensions();
            check(helper, oldMan.getBbWidth() == 1.2F && oldMan.getBbHeight() == 2.5F,
                    "Folded hitbox is not 1.2 x 2.5", oldMan);
            setFloatData(oldMan, "DATA_FOLD", 0.0F);
            setFloatData(oldMan, "DATA_CROUCH", 1.0F);
            oldMan.refreshDimensions();
            check(helper, oldMan.getBbHeight() == 5.0F,
                    "Windup hitbox did not crouch to 5 blocks", oldMan);
            setFloatData(oldMan, "DATA_CROUCH", 0.0F);
            oldMan.refreshDimensions();
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                            && oldMan.getAnimationName().equals("idle_observe"),
                    "Old man did not start in idle_observe", oldMan);
            oldMan.beginRelease();
            check(helper, oldMan.getAnimationName().equals("windup_charge")
                            && oldMan.isVisorFlashing(), "Release pose/visor did not start", oldMan);
            oldMan.beginStun();
            check(helper, oldMan.getAnimationName().equals("stunned")
                            && SpringLoadedOldManEntity.modifyIncomingDamage(oldMan.getState(), 10.0F) == 15.0F,
                    "Stunned pose or 1.5x damage opening is wrong", oldMan);
            check(helper, SpringLoadedOldManEntity.isFoldObstacleHeight(2.5D)
                            && SpringLoadedOldManEntity.isFoldObstacleHeight(6.5D)
                            && !SpringLoadedOldManEntity.isFoldObstacleHeight(2.49D)
                            && !SpringLoadedOldManEntity.isFoldObstacleHeight(6.51D),
                    "Fold obstacle boundaries are wrong", oldMan);
        } finally {
            oldMan.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void oldManLegIkBendsJointsAndPlantsFeet(GameTestHelper helper) {
        float plantedPhase = (float) (Math.PI * 0.5D);
        float hipOffset = OldManAnimationMath.gaitHipOffset(plantedPhase, 1.0F, 0.0F);
        OldManAnimationMath.FootTarget planted = OldManAnimationMath.gaitFoot(plantedPhase, 1.0F, 0.0F);
        OldManAnimationMath.LegPose plantedPose = OldManAnimationMath.solveLeg(
                OldManAnimationMath.REST_HIP_Y + hipOffset, 0.0D,
                planted.ankleY, planted.ankleZ, planted.pitch);
        Vec3 plantedAnkle = OldManAnimationMath.getAnkleOffset(plantedPose);
        double plantedY = OldManAnimationMath.REST_HIP_Y + hipOffset + plantedAnkle.y;
        double plantedZ = plantedAnkle.z;
        double soleY = plantedY + OldManAnimationMath.FOOT_HEIGHT
                * Math.cos(plantedPose.hip + plantedPose.knee + plantedPose.foot);
        check(helper, planted.lift == 0.0F && Math.abs(planted.pitch) < 0.0001F
                        && Math.abs(plantedY - planted.ankleY) < 0.002D
                        && Math.abs(plantedZ - planted.ankleZ) < 0.002D
                        && Math.abs(soleY - OldManAnimationMath.GROUND_Y) < 0.002D
                        && plantedPose.knee > 0.10F,
                "Planted gait foot missed its IK target or the ground", null);

        float liftedPhase = (float) (Math.PI * 0.25D);
        float liftedHipOffset = OldManAnimationMath.gaitHipOffset(liftedPhase, 1.0F, 0.0F);
        OldManAnimationMath.FootTarget lifted = OldManAnimationMath.gaitFoot(liftedPhase, 1.0F, 0.0F);
        OldManAnimationMath.FootTarget opposite = OldManAnimationMath.gaitFoot(
                liftedPhase + (float) Math.PI, 1.0F, 0.0F);
        OldManAnimationMath.LegPose liftedPose = OldManAnimationMath.solveLeg(
                OldManAnimationMath.REST_HIP_Y + liftedHipOffset, 0.0D,
                lifted.ankleY, lifted.ankleZ, lifted.pitch);
        Vec3 liftedAnkle = OldManAnimationMath.getAnkleOffset(liftedPose);
        check(helper, lifted.lift > 0.0F && opposite.lift == 0.0F && liftedPose.knee > 0.20F
                        && Math.abs(OldManAnimationMath.REST_HIP_Y + liftedHipOffset + liftedAnkle.y
                        - lifted.ankleY) < 0.002D
                        && Math.abs(liftedAnkle.z - lifted.ankleZ) < 0.002D,
                "Swing foot did not lift with a bent knee while the opposite foot stayed planted", null);

        OldManAnimationMath.LegPose unreachable = OldManAnimationMath.solveLeg(
                OldManAnimationMath.REST_HIP_Y, 0.0D, -100.0D, 100.0D, 0.0D);
        Vec3 clamped = OldManAnimationMath.getAnkleOffset(unreachable);
        check(helper, Float.isFinite(unreachable.hip) && Float.isFinite(unreachable.knee)
                        && Float.isFinite(unreachable.foot)
                        && clamped.lengthSqr() <= 42.01D * 42.01D
                        && OldManAnimationMath.smoothStep(0.0F, 1.0F, 0.5F) == 0.5F,
                "Unreachable IK target produced NaN or overextended the leg", null);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void oldManAnimationStatesExposeDistinctProgress(GameTestHelper helper)
            throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 4));
        try {
            oldMan.beginRelease();
            setStateTick(oldMan, SpringLoadedOldManEntity.RELEASE_TICKS / 2);
            check(helper, oldMan.getAnimationName().equals("windup_charge")
                            && oldMan.getStateProgress(0.0F) == 0.5F,
                    "Release animation progress is not normalized", oldMan);

            Method setState = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "setState", SpringLoadedOldManEntity.State.class);
            setState.setAccessible(true);
            setState.invoke(oldMan, SpringLoadedOldManEntity.State.DASH);
            setStateTick(oldMan, SpringLoadedOldManEntity.DASH_TICKS / 2);
            check(helper, oldMan.getAnimationName().equals("dash_strike")
                            && oldMan.getStateProgress(0.0F) == 0.5F,
                    "Dash needs its own normalized strike progress", oldMan);

            Method beginLeap = SpringLoadedOldManEntity.class.getDeclaredMethod("beginLeap", Player.class);
            beginLeap.setAccessible(true);
            beginLeap.invoke(oldMan, player);
            setStateTick(oldMan, 17);
            check(helper, oldMan.getAnimationName().equals("leap_strike")
                            && oldMan.getStateProgress(0.0F) == 0.5F,
                    "Leap must not reuse the dash animation/progress", oldMan);

            oldMan.beginStun();
            setStateTick(oldMan, SpringLoadedOldManEntity.STUN_TICKS / 2);
            check(helper, oldMan.getAnimationName().equals("stunned")
                            && oldMan.getStateProgress(0.0F) == 0.5F,
                    "Stun recovery progress is not normalized", oldMan);

            oldMan.beginHunt(player);
            oldMan.setDeltaMovement(Vec3.ZERO);
            check(helper, oldMan.getAnimationName().equals("walk_tall"),
                    "Stationary hunt lost its walk hook", oldMan);
            oldMan.setDeltaMovement(new Vec3(0.30D, 0.0D, 0.0D));
            check(helper, oldMan.getAnimationName().equals("sprint_tall"),
                    "Moving hunt lost its sprint hook", oldMan);
            setFloatData(oldMan, "DATA_FOLD", 1.0F);
            check(helper, oldMan.getAnimationName().equals("crawl_folded"),
                    "Folded hunt lost its crawl hook", oldMan);
        } finally {
            oldMan.setNoGravity(false);
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "oldManLeapTraversalBatch", timeoutTicks = 80)
    public static void leapClearsRaisedLandingWithoutCatchingOnBlocks(GameTestHelper helper)
            throws ReflectiveOperationException {
        for (int x = 13; x <= 21; x++) {
            for (int z = 10; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 10; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        // The platform top is Y=5, three blocks above the old man's feet.
        // Its near edge is close enough to clip an early horizontal leap step.
        for (int x = 16; x <= 18; x++) {
            for (int z = 15; z <= 22; z++) {
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        BlockPos start = new BlockPos(17, 2, 13);
        BlockPos playerPos = new BlockPos(17, 5, 19);
        SpringLoadedOldManEntity oldMan = helper.spawnWithNoFreeWill(
                ModEntities.SPRING_LOADED_OLD_MAN.get(), start);
        ServerPlayer player = spawnServerPlayer(helper, playerPos);
        try {
            Method beginLeap = SpringLoadedOldManEntity.class.getDeclaredMethod("beginLeap", Player.class);
            Method tickLeap = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickLeap", ServerLevel.class, Player.class);
            beginLeap.setAccessible(true);
            tickLeap.setAccessible(true);
            beginLeap.invoke(oldMan, player);
            for (int tick = 0; tick <= 34 && oldMan.getState() == SpringLoadedOldManEntity.State.LEAP; tick++) {
                setStateTick(oldMan, tick);
                tickLeap.invoke(oldMan, helper.getLevel(), player);
                check(helper, helper.getLevel().noCollision(oldMan.getBoundingBox()),
                        "Leap left the collision box inside blocks at tick " + tick
                                + ", position=" + oldMan.position(), oldMan);
            }
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.HUNT
                            && !oldMan.isNoGravity()
                            && oldMan.getZ() > helper.absolutePos(new BlockPos(17, 2, 15)).getZ()
                            && Math.abs(oldMan.getY() - player.getY()) < 0.75D,
                    "Leap did not recover onto the raised landing: state=" + oldMan.getState()
                            + ", position=" + oldMan.position() + ", target=" + player.position(), oldMan);
        } finally {
            oldMan.setNoGravity(false);
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "oldManTunnelTraversalBatch", timeoutTicks = 200)
    public static void raisedTwoByThreeTunnelIsEnteredWithoutGettingStuck(GameTestHelper helper)
            throws ReflectiveOperationException {
        for (int x = 13; x <= 21; x++) {
            for (int z = 10; z <= 25; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 11; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        // Interior cells are X=16..17 and Y=3..5: exactly two blocks wide and
        // three high. Its floor is one block above the outside floor at Y=2.
        for (int z = 15; z <= 22; z++) {
            for (int x = 16; x <= 17; x++) {
                helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
            }
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(15, y, z), Blocks.STONE);
                helper.setBlock(new BlockPos(18, y, z), Blocks.STONE);
            }
        }
        BlockPos start = new BlockPos(17, 2, 13);
        BlockPos playerPos = new BlockPos(17, 3, 20);
        BlockPos absoluteStart = helper.absolutePos(start);
        BlockPos absolutePlayer = helper.absolutePos(playerPos);
        // X=17 is the boundary between the two interior columns. A 1.2-wide
        // box fits there, so this test isolates the raised entrance rather
        // than accidentally requiring a third column for alignment.
        double centerX = absoluteStart.getX();
        SpringLoadedOldManEntity oldMan = helper.spawn(ModEntities.SPRING_LOADED_OLD_MAN.get(), start);
        ServerPlayer player = spawnServerPlayer(helper, playerPos);
        AtomicInteger collidingTicks = new AtomicInteger();
        try {
            oldMan.setPos(centerX, absoluteStart.getY(), absoluteStart.getZ() + 0.5D);
            player.setPos(centerX, absolutePlayer.getY(), absolutePlayer.getZ() + 0.5D);
            oldMan.beginHunt(player);
            setField(oldMan, "dashCooldown", 10_000);
            setField(oldMan, "leapCooldown", 10_000);
            setField(oldMan, "clawCooldown", 10_000);
            helper.runAtTickTime(1, () -> System.out.println("OLDMAN_TUNNEL_DEBUG start=" + absoluteStart
                    + ", playerBlock=" + absolutePlayer + ", oldMan=" + oldMan.position()
                    + ", player=" + player.position() + ", targetUUID=" + oldMan.getTargetUUID()
                    + ", playerUUID=" + player.getUUID()));
            helper.runAtTickTime(40, () -> System.out.println("OLDMAN_TUNNEL_DEBUG t40 oldMan="
                    + oldMan.position() + ", player=" + player.position() + ", target=" + oldMan.getTarget()
                    + ", delta=" + oldMan.getDeltaMovement() + ", path=" + oldMan.getNavigation().getPath()));
            helper.runAtTickTime(100, () -> System.out.println("OLDMAN_TUNNEL_DEBUG t100 oldMan="
                    + oldMan.position() + ", player=" + player.position() + ", target=" + oldMan.getTarget()
                    + ", delta=" + oldMan.getDeltaMovement() + ", path=" + oldMan.getNavigation().getPath()));
            helper.onEachTick(() -> {
                if (!helper.getLevel().noCollision(oldMan.getBoundingBox())) {
                    collidingTicks.incrementAndGet();
                }
            });
            double entranceZ = helper.absolutePos(new BlockPos(17, 2, 15)).getZ();
            helper.runAtTickTime(160, () -> {
                try {
                    boolean inside = oldMan.getZ() > entranceZ + 1.0D
                            && oldMan.getY() >= absolutePlayer.getY() - 0.05D;
                    check(helper, inside && oldMan.getState() == SpringLoadedOldManEntity.State.HUNT
                                    && oldMan.getFold() > 0.5F && collidingTicks.get() == 0,
                            "Raised 2x3 tunnel was not traversed cleanly: state=" + oldMan.getState()
                                    + ", position=" + oldMan.position() + ", fold=" + oldMan.getFold()
                                    + ", collidingTicks=" + collidingTicks.get()
                                    + ", navigationDone=" + oldMan.getNavigation().isDone(), oldMan);
                    helper.succeed();
                } finally {
                    oldMan.discard();
                    helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                }
            });
        } catch (ReflectiveOperationException | RuntimeException exception) {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            throw exception;
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void directorChanceCapsAndNbtRoundTrip(GameTestHelper helper) {
        int chance = SpringLoadedOldManDirector.BASE_CHANCE_PERCENT;
        check(helper, chance == 35, "Base nightly chance is not 35%", null);
        for (int i = 0; i < 8; i++) {
            chance = SpringLoadedOldManDirector.chanceAfterFailure(chance);
        }
        check(helper, chance == 75, "Failed-roll chance did not cap at 75%", null);
        check(helper, SpringLoadedOldManDirector.chanceAfterSuccess() == 35,
                "Successful roll did not reset chance to 35%", null);

        SpringLoadedOldManDirector director = new SpringLoadedOldManDirector();
        UUID active = UUID.randomUUID();
        try {
            setField(director, "activeEntityUUID", active);
            setField(director, "realTicks", 1234L);
            setField(director, "graceUntilTick", 49234L);
            setField(director, "chancePercent", 65);
            setField(director, "pendingSleepBonus", 10);
            CompoundTag tag = director.save(new CompoundTag());
            SpringLoadedOldManDirector copy = SpringLoadedOldManDirector.fromNbt(tag);
            check(helper, active.equals(copy.getActiveEntityUUID())
                            && copy.getRealTicks() == 1234L
                            && copy.getGraceUntilTick() == 49234L
                            && copy.getChancePercent() == 65
                            && copy.getPendingSleepBonus() == 10,
                    "Director ownership/timers did not survive NBT", null);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not prepare director NBT test: " + exception);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void spawnViewConeAndClearanceConstants(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        player.setPos(0.0D, 64.0D, 0.0D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        Vec3 front = new Vec3(0.0D, 64.0D, 20.0D);
        Vec3 behind = new Vec3(0.0D, 64.0D, -20.0D);
        check(helper, !SpringLoadedOldManSpawnRules.isOutsideView(player, front)
                        && SpringLoadedOldManSpawnRules.isOutsideView(player, behind),
                "The >100 degree blind-cone check is reversed", null);
        check(helper, SpringLoadedOldManSpawnRules.MIN_SPAWN_DISTANCE == 45.0D
                        && SpringLoadedOldManSpawnRules.MAX_SPAWN_DISTANCE == 65.0D
                        && SpringLoadedOldManSpawnRules.REQUIRED_CLEARANCE_BLOCKS == 7
                        && SpringLoadedOldManSpawnRules.MAX_BLOCK_LIGHT == 3,
                "Spawn distance/light/clearance constants changed", null);
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void observationCloseRangeReleasesIntoHunt(GameTestHelper helper) throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 10));
        try {
            BlockPos oldPos = helper.absolutePos(OLD_MAN_POS);
            BlockPos playerPos = helper.absolutePos(OLD_MAN_POS.offset(0, 0, 10));
            oldMan.setPos(oldPos.getX() + 0.5D, oldPos.getY(), oldPos.getZ() + 0.5D);
            player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
            oldMan.beginObservation(player);
            setField(oldMan, "observationRelocationPending", false);
            oldMan.setTension(99.0F);
            Method tickObserve = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickObserve", ServerLevel.class, Player.class);
            tickObserve.setAccessible(true);
            tickObserve.invoke(oldMan, helper.getLevel(), player);
            check(helper, oldMan.getTension() == 100.0F
                            && oldMan.getState() == SpringLoadedOldManEntity.State.RELEASING,
                    "16-block tension trigger did not release the stopper", oldMan);
            setStateTick(oldMan, SpringLoadedOldManEntity.RELEASE_TICKS);
            Method tickRelease = SpringLoadedOldManEntity.class.getDeclaredMethod("tickRelease", Player.class);
            tickRelease.setAccessible(true);
            tickRelease.invoke(oldMan, player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.HUNT,
                    "1.5-second release did not enter HUNT", oldMan);
        } finally {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 80)
    public static void dashWindupAndWallCollisionStun(GameTestHelper helper) throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 15));
        try {
            BlockPos oldPos = helper.absolutePos(OLD_MAN_POS);
            BlockPos playerPos = helper.absolutePos(OLD_MAN_POS.offset(0, 0, 15));
            oldMan.setPos(oldPos.getX() + 0.5D, oldPos.getY(), oldPos.getZ() + 0.5D);
            player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
            oldMan.beginHunt(player);
            Method windup = SpringLoadedOldManEntity.class.getDeclaredMethod("beginWindup", Player.class);
            windup.setAccessible(true);
            windup.invoke(oldMan, player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.WINDUP
                            && oldMan.getDashCooldown() == SpringLoadedOldManEntity.DASH_COOLDOWN_TICKS,
                    "Dash did not start its 12-second cooldown/windup", oldMan);
            setStateTick(oldMan, SpringLoadedOldManEntity.WINDUP_TICKS);
            Method tickWindup = SpringLoadedOldManEntity.class.getDeclaredMethod("tickWindup", Player.class);
            tickWindup.setAccessible(true);
            tickWindup.invoke(oldMan, player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.DASH,
                    "Windup did not transition to dash", oldMan);
            helper.setBlock(OLD_MAN_POS.offset(0, 0, 2), Blocks.STONE);
            helper.setBlock(OLD_MAN_POS.offset(0, 1, 2), Blocks.STONE);
            Method tickDash = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickDash", ServerLevel.class, Player.class);
            tickDash.setAccessible(true);
            for (int i = 0; i < 12 && oldMan.getState() == SpringLoadedOldManEntity.State.DASH; i++) {
                tickDash.invoke(oldMan, helper.getLevel(), player);
            }
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.STUNNED,
                    "Dash wall collision did not stun the old man", oldMan);
            setStateTick(oldMan, SpringLoadedOldManEntity.STUN_TICKS);
            Method tickStunned = SpringLoadedOldManEntity.class.getDeclaredMethod("tickStunned", Player.class);
            tickStunned.setAccessible(true);
            tickStunned.invoke(oldMan, player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.HUNT,
                    "2.5-second stun did not recover into hunt", oldMan);
        } finally {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 100)
    public static void liveObservationDoesNotAggroOrDamage(GameTestHelper helper)
            throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 30));
        AtomicInteger ticks = new AtomicInteger();
        float before = player.getHealth();
        try {
            oldMan.beginObservation(player);
            setField(oldMan, "observationRelocationPending", false);
            player.setYRot(0.0F);
            player.setXRot(0.0F);
            helper.onEachTick(ticks::incrementAndGet);
            helper.succeedWhen(() -> {
                if (ticks.get() < 40) {
                    return;
                }
                try {
                    check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                                    && oldMan.getTarget() == null
                                    && player.getHealth() == before
                                    && oldMan.getTension() > 0.0F && oldMan.getTension() < 100.0F,
                            "Live observe tick caused aggression, damage, or instant hunt", oldMan);
                } finally {
                    oldMan.discard();
                    helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                }
            });
        } catch (ReflectiveOperationException exception) {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            throw exception;
        }
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void creativeTargetIsIgnoredAndDisengaged(GameTestHelper helper)
            throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 4));
        try {
            player.setGameMode(GameType.SURVIVAL);
            oldMan.beginHunt(player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.HUNT
                            && oldMan.getTarget() == player,
                    "Survival player did not start the control hunt", oldMan);

            player.setGameMode(GameType.CREATIVE);
            Method tickServer = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickServer", ServerLevel.class);
            tickServer.setAccessible(true);
            tickServer.invoke(oldMan, helper.getLevel());
            float health = player.getHealth();
            check(helper, !SpringLoadedOldManEntity.isValidPlayerTarget(player)
                            && oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                            && oldMan.getTarget() == null && oldMan.getTargetUUID() == null,
                    "Creative switch did not immediately disengage the old man", oldMan);

            oldMan.beginHunt(player);
            boolean hurt = oldMan.doHurtTarget(player);
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                            && oldMan.getTarget() == null && !hurt && player.getHealth() == health,
                    "Creative player could still be hunted or damaged", oldMan);
        } finally {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "oldManReacquireBatch", timeoutTicks = 90)
    public static void creativeReturnIsReacquiredWithoutTargetLossWait(GameTestHelper helper)
            throws ReflectiveOperationException {
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 20));
        player.setGameMode(GameType.CREATIVE);
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        SpringLoadedOldManEntity oldMan = helper.spawn(ModEntities.SPRING_LOADED_OLD_MAN.get(), OLD_MAN_POS);
        try {
            oldMan.beginObservation(null);
            setField(oldMan, "lostTicks", SpringLoadedOldManEntity.TARGET_LOSS_TICKS - 1);
            Method tickServer = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickServer", ServerLevel.class);
            tickServer.setAccessible(true);
            tickServer.invoke(oldMan, helper.getLevel());
            check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                            && oldMan.getTargetUUID() == null,
                    "An empty creative observation incorrectly entered target-loss waiting", oldMan);
            player.setGameMode(GameType.SURVIVAL);
            oldMan.tickCount = 0;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            throw exception;
        }
        helper.runAtTickTime(45, () -> {
            try {
                check(helper, player.getUUID().equals(oldMan.getTargetUUID())
                                && oldMan.getState() == SpringLoadedOldManEntity.State.OBSERVE
                                && oldMan.getTarget() == null,
                        "Old man did not reacquire a player who returned from creative", oldMan);
                helper.succeed();
            } finally {
                oldMan.discard();
                helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "oldManHuntBatch", timeoutTicks = 90)
    public static void huntMovesTowardSurvivalPlayer(GameTestHelper helper)
            throws ReflectiveOperationException {
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 8));
        SpringLoadedOldManEntity oldMan = helper.spawn(ModEntities.SPRING_LOADED_OLD_MAN.get(), OLD_MAN_POS);
        try {
            oldMan.beginHunt(player);
            setField(oldMan, "dashCooldown", 10_000);
            setField(oldMan, "leapCooldown", 10_000);
            setField(oldMan, "clawCooldown", 10_000);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            throw exception;
        }
        double initialDistance = oldMan.distanceTo(player);
        helper.runAtTickTime(60, () -> {
            try {
                check(helper, oldMan.getState() == SpringLoadedOldManEntity.State.HUNT
                                && oldMan.getTarget() == player
                                && oldMan.distanceTo(player) < initialDistance - 1.0D,
                        "HUNT did not move the old man toward its survival target: state="
                                + oldMan.getState() + ", distance=" + oldMan.distanceTo(player)
                                + ", initial=" + initialDistance + ", navigationDone="
                                + oldMan.getNavigation().isDone() + ", position=" + oldMan.position(), oldMan);
                helper.succeed();
            } finally {
                oldMan.discard();
                helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void targetLossWaitsWithoutReleasingOwnership(GameTestHelper helper)
            throws ReflectiveOperationException {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        ServerPlayer player = spawnServerPlayer(helper, OLD_MAN_POS.offset(0, 0, 4));
        try {
            SpringLoadedOldManDirector director = SpringLoadedOldManDirector.get(helper.getLevel());
            UUID owned = oldMan.getUUID();
            oldMan.beginHunt(player);
            setField(oldMan, "lostTicks", SpringLoadedOldManEntity.TARGET_LOSS_TICKS - 1);
            player.setPos(oldMan.getX() + 150.0D, oldMan.getY(), oldMan.getZ());
            Method loss = SpringLoadedOldManEntity.class.getDeclaredMethod(
                    "tickTargetLoss", ServerLevel.class, Player.class);
            loss.setAccessible(true);
            loss.invoke(oldMan, helper.getLevel(), player);
            long delay = director.getRelocationAtTick() - director.getRealTicks();
            check(helper, director.isWaiting() && owned.equals(director.getActiveEntityUUID())
                            && oldMan.getState() == SpringLoadedOldManEntity.State.WAITING
                            && delay >= SpringLoadedOldManDirector.WAITING_MIN_TICKS
                            && delay <= SpringLoadedOldManDirector.WAITING_MAX_TICKS,
                    "Target loss reset uniqueness or used the wrong relocation delay", oldMan);
        } finally {
            oldMan.discard();
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = BATCH, timeoutTicks = 60)
    public static void chunkUnloadDoesNotReleaseActiveUUID(GameTestHelper helper) {
        SpringLoadedOldManEntity oldMan = spawnOldMan(helper);
        SpringLoadedOldManDirector director = SpringLoadedOldManDirector.get(helper.getLevel());
        UUID owned = oldMan.getUUID();
        oldMan.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        director.tick(helper.getLevel());
        check(helper, owned.equals(director.getActiveEntityUUID()),
                "Chunk unload incorrectly released the unique UUID", oldMan);
        // Explicit cleanup is intentional after directly simulating an unload.
        director.onEntityGone(oldMan);
        helper.succeed();
    }

    private static SpringLoadedOldManEntity spawnOldMan(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(ModEntities.SPRING_LOADED_OLD_MAN.get(), OLD_MAN_POS);
    }

    private static ServerPlayer spawnServerPlayer(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "old-man-gametest"), null);
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.CLIENTBOUND), player);
        player.setInvulnerable(false);
        player.invulnerableTime = 0;
        player.getAbilities().invulnerable = false;
        BlockPos absolute = helper.absolutePos(pos);
        player.setPos(absolute.getX() + 0.5D, absolute.getY(), absolute.getZ() + 0.5D);
        level.addNewPlayer(player);
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    private static void setFloatData(SpringLoadedOldManEntity oldMan, String name, float value)
            throws ReflectiveOperationException {
        Field field = SpringLoadedOldManEntity.class.getDeclaredField(name);
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        EntityDataAccessor<Float> accessor = (EntityDataAccessor<Float>) field.get(null);
        oldMan.getEntityData().set(accessor, value);
    }

    private static void setStateTick(SpringLoadedOldManEntity oldMan, int value)
            throws ReflectiveOperationException {
        Field field = SpringLoadedOldManEntity.class.getDeclaredField("DATA_STATE_TICK");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        EntityDataAccessor<Integer> accessor = (EntityDataAccessor<Integer>) field.get(null);
        oldMan.getEntityData().set(accessor, value);
    }

    private static void setField(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void check(GameTestHelper helper, boolean condition, String message, Entity entity) {
        if (!condition) {
            if (entity == null) {
                helper.fail(message);
            } else {
                helper.fail(message, entity);
            }
        }
    }

    private SpringLoadedOldManGameTests() {
    }
}
