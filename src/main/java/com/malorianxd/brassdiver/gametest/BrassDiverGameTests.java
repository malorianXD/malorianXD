package com.malorianxd.brassdiver.gametest;

import com.malorianxd.brassdiver.BrassDiverCommonConfig;
import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.BrassDiverEntity;
import com.malorianxd.brassdiver.entity.CorruptedBrassDiverEntity;
import com.malorianxd.brassdiver.entity.HarpoonEntity;
import com.malorianxd.brassdiver.entity.PlayerHarpoonEntity;
import com.malorianxd.brassdiver.item.HarpoonGunItem;
import com.malorianxd.brassdiver.menu.DivingTankMenu;
import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModItems;
import com.malorianxd.brassdiver.registry.ModSounds;
import com.malorianxd.brassdiver.spawner.BrassDiverDirectorSpawner;
import com.malorianxd.brassdiver.util.ChainRenderMath;
import com.malorianxd.brassdiver.util.DivingArmorData;
import com.malorianxd.brassdiver.util.DivingArmorService;
import com.malorianxd.brassdiver.util.DivingSpotlight;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Server-side checks for the real entity, chain projectile and walk cycle. */
@GameTestHolder(BrassDiverMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BrassDiverGameTests {
    private static final String TEMPLATE = "brassdiver_test";
    private static final BlockPos DIVER_POS = new BlockPos(17, 2, 17);

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void attributesAndDimensions(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        int ambientInterval = diver.getAmbientSoundInterval();
        if (!check(helper, diver.getMaxHealth() == 300.0F, "Expected 300 max health", diver)
                || !check(helper, diver.getAttributeValue(Attributes.ATTACK_DAMAGE) == 17.0D,
                        "Expected 17 attack damage", diver)
                || !check(helper, Math.abs(diver.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.275D) < 1.0E-6D,
                        "Expected base movement speed 0.275 (exactly +10%)", diver)
                || !check(helper, ambientInterval >= 80 && ambientInterval <= 120,
                        "Idle ambient sounds must use an 80-120 tick interval", diver)
                || !check(helper, diver.getBbWidth() == 1.35F && diver.getBbHeight() == 3.85F,
                        "Unexpected entity dimensions", diver)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void crushDamage(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 19));
        float before = target.getHealth();
        try {
            invoke(diver, "performCrush");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not invoke crush: " + exception, diver);
            return;
        }
        if (!check(helper, target.getHealth() < before, "Crush did not damage its target", target)
                || !check(helper, target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "Crush did not apply slowness", target)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain01Batch", timeoutTicks = 160)
    public static void chainProjectileAttachesWithPhysicalDamage(GameTestHelper helper) {
        verifyChainRenderMath(helper);
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 7));
        float before = target.getHealth();
        AtomicBoolean sawHook = new AtomicBoolean();
        AtomicBoolean sawChain = new AtomicBoolean();
        helper.onEachTick(() -> {
            if (!helper.getLevel().getEntitiesOfClass(HarpoonEntity.class,
                    diver.getBoundingBox().inflate(40.0D)).isEmpty()) {
                sawHook.set(true);
            }
            if (diver.getChainTarget() == target) {
                sawChain.set(true);
            }
        });
        try {
            invoke(diver, "performHarpoon", new Class<?>[]{LivingEntity.class}, target);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not invoke chain hook: " + exception, diver);
            return;
        }
        helper.succeedWhen(() -> {
            if (!sawHook.get()) {
                helper.fail("No physical chain hook was spawned", diver);
            }
            if (!sawChain.get()) {
                helper.fail("The hook did not attach a chain", diver);
            }
            float damage = before - target.getHealth();
            if (!target.isAlive() || damage <= 0.0F || damage > diver.getHarpoonDamage() + 0.01F) {
                helper.fail("Healthy-target chain damage was outside the physical range, max "
                        + diver.getHarpoonDamage(), target);
            }
            if (target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || target.hasEffect(MobEffects.WEAKNESS)) {
                helper.fail("The chain retained the old arrow debuffs", target);
            }
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void harpoonRangeAndCooldownDefaults(GameTestHelper helper) {
        BrassDiverEntity diver = new BrassDiverEntity(ModEntities.BRASS_DIVER.get(), helper.getLevel());
        try {
            if (!check(helper, BrassDiverEntity.HARPOON_RANGE == 30.0D
                            && BrassDiverEntity.HARPOON_PRIORITY_MIN_RANGE == 6.0D
                            && BrassDiverEntity.CHAIN_BREAK_DISTANCE == 36.0D
                            && Float.compare(BrassDiverEntity.HARPOON_SPEED, 2.15F) == 0,
                    "The 0.9.5 harpoon range constants changed", diver)
                    || !check(helper, ((Integer) getField(diver, "harpoonCooldown"))
                            == BrassDiverEntity.HARPOON_INITIAL_COOLDOWN_TICKS,
                            "The initial harpoon cooldown is not 15 ticks", diver)) {
                return;
            }
            invoke(diver, "finishAttack", new Class<?>[]{BrassDiverEntity.AttackType.class},
                    BrassDiverEntity.AttackType.HARPOON);
            if (!check(helper, ((Integer) getField(diver, "harpoonCooldown"))
                            == BrassDiverEntity.HARPOON_COOLDOWN_TICKS
                            && BrassDiverEntity.HARPOON_COOLDOWN_TICKS == 42,
                    "The post-shot harpoon cooldown is not 42 ticks", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not verify harpoon cooldowns: " + exception, diver);
            return;
        } finally {
            diver.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain02Batch", timeoutTicks = 60)
    public static void chainMissIsStraightBoundedAndCleanedUp(GameTestHelper helper) {
        clearHarpoonTestEntities(helper);
        // A clear 30-block lane makes this a genuine miss rather than an early
        // collision with the template or a leftover mob from another test.
        for (int x = 2; x <= 34; x++) {
            for (int z = 15; z <= 20; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 8; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BRASS_DIVER.get(), new BlockPos(2, 2, 17));
        IronGolem target = target(helper, new BlockPos(12, 2, 17));
        try {
            diver.setYRot(-90.0F); // Look along +X, down the cleared lane.
            diver.setYHeadRot(-90.0F);
            diver.yBodyRot = -90.0F;
            diver.setXRot(0.0F);
            Vec3 rangeOrigin = diver.position();
            invoke(diver, "performHarpoon", new Class<?>[]{LivingEntity.class}, target);
            List<HarpoonEntity> hooks = helper.getLevel().getEntitiesOfClass(
                    HarpoonEntity.class, diver.getBoundingBox().inflate(40.0D),
                    hook -> hook.getOwner() == diver && !hook.isRemoved());
            if (!check(helper, hooks.size() == 1, "Expected exactly one diver hook", diver)) {
                return;
            }
            HarpoonEntity hook = hooks.get(0);
            Method anchor = BrassDiverEntity.class.getDeclaredMethod("getChainAnchorPosition");
            anchor.setAccessible(true);
            Vec3 origin = (Vec3) anchor.invoke(diver);
            Vec3 aim = target.position().add(0.0D, target.getEyeHeight() * 0.7D, 0.0D);
            Vec3 direction = aim.subtract(origin).normalize();
            Vec3 expectedVelocity = direction.scale(BrassDiverEntity.HARPOON_SPEED);
            if (!check(helper, hook.position().distanceToSqr(origin) < 1.0E-6D
                            && hook.getDeltaMovement().distanceToSqr(expectedVelocity) < 1.0E-5D,
                    "The diver hook did not start on its exact zero-spread trajectory", hook)) {
                return;
            }

            // Remove the aim target before the first projectile tick. The hook
            // must now miss, remain on the same ray, stop at 30 blocks and clear
            // the diver's tracked endpoint instead of flying for 90 ticks.
            target.discard();
            double maxDistance = 0.0D;
            boolean straight = true;
            boolean bounded = true;
            for (int i = 0; i < HarpoonEntity.MAX_FLIGHT_TICKS + 2 && !hook.isRemoved(); i++) {
                hook.tick();
                Vec3 offset = hook.position().subtract(origin);
                double distance = hook.position().distanceTo(rangeOrigin);
                maxDistance = Math.max(maxDistance, distance);
                straight &= offset.cross(direction).lengthSqr() < 1.0E-5D;
                bounded &= distance <= HarpoonEntity.MAX_FLIGHT_DISTANCE + 1.0E-6D;
            }
            if (!check(helper, straight && bounded && maxDistance > 29.9D && hook.isRemoved()
                            && diver.getChainEndpoint() == null,
                    "Missed hook was not straight/bounded/cleaned up: distance=" + maxDistance
                            + ", straight=" + straight + ", bounded=" + bounded
                            + ", removed=" + hook.isRemoved() + ", endpoint=" + diver.getChainEndpoint(), hook)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise a missed chain hook: " + exception, diver);
            return;
        } finally {
            for (HarpoonEntity hook : helper.getLevel().getEntitiesOfClass(
                    HarpoonEntity.class, diver.getBoundingBox().inflate(40.0D),
                    hook -> hook.getOwner() == diver)) {
                hook.discard();
            }
            diver.discard();
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain03Batch", timeoutTicks = 160)
    public static void combatGoalFiresHarpoonAtThirtyBlocks(GameTestHelper helper) {
        for (int x = 2; x <= 32; x++) {
            for (int z = 16; z <= 18; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 6; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BrassDiverEntity diver = helper.spawn(ModEntities.BRASS_DIVER.get(), new BlockPos(2, 2, 17));
        IronGolem target = target(helper, new BlockPos(32, 2, 17));
        float before = target.getHealth();
        AtomicBoolean sawAttack = new AtomicBoolean();
        AtomicBoolean sawHook = new AtomicBoolean();
        AtomicBoolean sawChain = new AtomicBoolean();
        try {
            setInt(diver, "globalCooldown", 0);
            setInt(diver, "crushCooldown", 10000);
            setInt(diver, "harpoonCooldown", 0);
            setInt(diver, "burstCooldown", 10000);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not configure the 30-block harpoon test: " + exception, diver);
            return;
        }
        diver.setTarget(target);
        helper.onEachTick(() -> {
            if (diver.getAttackType() == BrassDiverEntity.AttackType.HARPOON) {
                sawAttack.set(true);
            }
            if (!helper.getLevel().getEntitiesOfClass(HarpoonEntity.class,
                    diver.getBoundingBox().inflate(40.0D)).isEmpty()) {
                sawHook.set(true);
            }
            if (diver.getChainTarget() == target) {
                sawChain.set(true);
            }
        });
        helper.succeedWhen(() -> {
            if (!sawAttack.get() || !sawHook.get()) {
                helper.fail("The combat goal did not fire its harpoon at 30 blocks", diver);
            }
            if (!sawChain.get()) {
                helper.fail("The 30-block harpoon did not attach its chain", diver);
            }
            if (target.getHealth() >= before) {
                helper.fail("The 30-block harpoon did not damage its target", target);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzChain04Batch", timeoutTicks = 160)
    public static void chainCanExecuteWeakenedTarget(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 7));
        target.setHealth(1.0F);
        try {
            invoke(diver, "performHarpoon", new Class<?>[]{LivingEntity.class}, target);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not invoke lethal chain hook: " + exception, diver);
            return;
        }
        helper.succeedWhen(() -> {
            if (target.isAlive()) {
                helper.fail("Full physical chain damage did not kill the weakened target", diver);
            }
            if (diver.isChaining()) {
                helper.fail("A dead target remained attached to the chain", diver);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzChain05Batch", timeoutTicks = 160)
    public static void chainDamageIsReducedByArmor(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 7));
        target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        float before = target.getHealth();
        try {
            invoke(diver, "performHarpoon", new Class<?>[]{LivingEntity.class}, target);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not invoke armored chain hook: " + exception, diver);
            return;
        }
        helper.succeedWhen(() -> {
            float damage = before - target.getHealth();
            if (damage <= 0.0F) {
                helper.fail("The armored target did not receive chain damage", target);
            }
            if (damage >= diver.getHarpoonDamage()) {
                helper.fail("Armor did not reduce the base chain damage of "
                        + diver.getHarpoonDamage(), target);
            }
            if (diver.getChainTarget() != target) {
                helper.fail("The surviving armored target was not hooked", diver);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzChain06Batch", timeoutTicks = 120)
    public static void chainPullsTargetAndReleases(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        double initialDistance = diver.distanceTo(target);
        if (!check(helper, diver.attachChain(target), "Could not attach the test chain", diver)) {
            return;
        }
        AtomicBoolean pulled = new AtomicBoolean();
        AtomicBoolean releasedNearDiver = new AtomicBoolean();
        helper.onEachTick(() -> {
            double distance = diver.distanceTo(target);
            if (diver.isChaining() && distance < initialDistance - 1.0D) {
                pulled.set(true);
            }
            if (pulled.get() && !diver.isChaining() && distance <= 3.4D) {
                releasedNearDiver.set(true);
            }
        });
        helper.runAtTickTime(75, () -> {
            if (!check(helper, pulled.get(), "The chain never pulled its target closer", target)
                    || !check(helper, releasedNearDiver.get(), "The chain did not release near the diver", target)
                    || !check(helper, target.isAlive(), "The pull killed its target", target)) {
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzChain07Batch", timeoutTicks = 100)
    public static void chainTimesOut(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 5));
        if (!check(helper, diver.attachChain(target), "Could not attach the timeout chain", diver)) {
            return;
        }
        Vec3 lockedPosition = target.position();
        helper.onEachTick(() -> {
            if (diver.isChaining()) {
                target.setPos(lockedPosition.x, lockedPosition.y, lockedPosition.z);
            }
        });
        helper.runAtTickTime(BrassDiverEntity.CHAIN_DURATION_TICKS + 5, () -> {
            if (!check(helper, !diver.isChaining(), "The chain did not time out", diver)
                    || !check(helper, target.isAlive(), "The timeout killed its target", target)) {
                return;
            }
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzChain08Batch", timeoutTicks = 60)
    public static void chainFirstPullLiftsTarget(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        if (!check(helper, diver.attachChain(target), "Could not attach the impulse test chain", diver)) {
            return;
        }
        try {
            invoke(diver, "tickChain");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not tick the impulse chain: " + exception, diver);
            return;
        }
        if (!check(helper, target.getDeltaMovement().y >= 0.08D,
                "The first pull did not add the upward impulse", target)
                || !check(helper, target.hurtMarked, "The pull did not mark the target for motion sync", target)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain09Batch", timeoutTicks = 60)
    public static void chainBreaksBeyondThirtySixBlocks(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        if (!check(helper, diver.attachChain(target), "Could not attach the distance test chain", diver)) {
            return;
        }
        target.setPos(diver.getX(), diver.getY(), diver.getZ() + BrassDiverEntity.CHAIN_BREAK_DISTANCE + 1.0D);
        try {
            invoke(diver, "tickChain");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not tick the distance chain: " + exception, diver);
            return;
        }
        if (!check(helper, !diver.isChaining(), "The chain did not break beyond 36 blocks", diver)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain10Batch", timeoutTicks = 60)
    public static void chainBreaksOnPlayerMelee(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        if (!check(helper, diver.attachChain(target), "Could not attach the melee test chain", diver)) {
            return;
        }
        Player player = helper.makeMockPlayer();
        if (!check(helper, diver.hurt(DamageSource.playerAttack(player), 1.0F),
                "The test player melee hit did not land", diver)
                || !check(helper, !diver.isChaining(), "Player melee did not break the chain", diver)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain11Batch", timeoutTicks = 60)
    public static void chainWaitsTenTicksForLostLineOfSight(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        if (!check(helper, diver.attachChain(target), "Could not attach the LOS test chain", diver)) {
            return;
        }
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(x, y, 13), Blocks.STONE);
            }
        }
        try {
            for (int i = 0; i < 10; i++) {
                invoke(diver, "tickChain");
                if (!check(helper, diver.isChaining(),
                        "The chain broke before the LOS grace period elapsed at tick " + i, diver)) {
                    return;
                }
            }
            invoke(diver, "tickChain");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not tick the LOS chain: " + exception, diver);
            return;
        }
        if (!check(helper, !diver.isChaining(), "The chain ignored sustained solid-block occlusion", diver)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzChain12Batch", timeoutTicks = 60)
    public static void chainReleaseStartsCrush(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawn(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 14));
        try {
            setInt(diver, "globalCooldown", 10000);
            setInt(diver, "crushCooldown", 10000);
            setInt(diver, "harpoonCooldown", 10000);
            setInt(diver, "burstCooldown", 10000);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not configure the forced CRUSH test: " + exception, diver);
            return;
        }
        diver.setTarget(target);
        if (!check(helper, diver.attachChain(target), "Could not attach the CRUSH release chain", diver)) {
            return;
        }
        target.setPos(diver.getX(), diver.getY(), diver.getZ() + 2.7D);
        try {
            invoke(diver, "tickChain");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not release the CRUSH chain: " + exception, diver);
            return;
        }
        helper.runAtTickTime(2, () -> {
            if (!check(helper, diver.getAttackType() == BrassDiverEntity.AttackType.CRUSH,
                    "Release at 2.8 blocks did not immediately start CRUSH", diver)) {
                return;
            }
            helper.succeed();
        });
    }

    /** Uses unspawned entities so these pure math checks cannot alter batch layout or world state. */
    private static void verifyChainRenderMath(GameTestHelper helper) {
        BrassDiverEntity diver = new BrassDiverEntity(ModEntities.BRASS_DIVER.get(), helper.getLevel());
        IronGolem target = new IronGolem(EntityType.IRON_GOLEM, helper.getLevel());
        float partialTick = 0.5F;
        diver.setPos(17.5D, 2.0D, 17.5D);
        diver.xo = 17.0D;
        diver.yo = 2.5D;
        diver.zo = 17.0D;

        float[] bodyYaws = {0.0F, -90.0F, 37.0F, 123.0F};
        Vec3[] worldDirections = {
                new Vec3(0.0D, 0.0D, 1.0D),
                new Vec3(1.0D, 0.0D, 0.0D),
                new Vec3(0.0D, 0.0D, 1.0D),
                new Vec3(0.125D, 0.25D, 1.0D)
        };
        for (int i = 0; i < bodyYaws.length; i++) {
            diver.yBodyRotO = bodyYaws[i] - 20.0F;
            diver.yBodyRot = bodyYaws[i] + 20.0F;
            Vec3 diverPosition = ChainRenderMath.getDiverPosition(diver, partialTick);
            if (!check(helper, vecClose(diverPosition, new Vec3(17.25D, 2.25D, 17.25D)),
                    "Chain diver interpolation failed in case " + i, diver)) {
                return;
            }

            float bodyRad = bodyYaws[i] * Mth.DEG_TO_RAD;
            Vec3 expectedStart = diverPosition.add(
                    Math.sin(-bodyRad) * 0.65D - Math.cos(-bodyRad) * 0.75D,
                    2.05D,
                    Math.cos(-bodyRad) * 0.65D + Math.sin(-bodyRad) * 0.75D
            );
            Vec3 startWorld = ChainRenderMath.getStartWorld(diver, partialTick);
            if (!check(helper, vecClose(startWorld, expectedStart),
                    "Chain start ignored yBodyRot in case " + i + ": " + startWorld, diver)) {
                return;
            }

            Vec3 expectedDelta = worldDirections[i].scale(6.0D);
            Vec3 expectedEnd = startWorld.add(expectedDelta);
            Vec3 interpolationOffset = new Vec3(0.4D, -0.2D, 0.6D);
            // old = current + offset, hence lerp(p, old, current) adds (1-p)*offset.
            Vec3 targetBase = expectedEnd.subtract(0.0D, target.getBbHeight() * 0.65D, 0.0D)
                    .subtract(interpolationOffset.scale(1.0D - partialTick));
            target.setPos(targetBase.x, targetBase.y, targetBase.z);
            target.xo = targetBase.x + interpolationOffset.x;
            target.yo = targetBase.y + interpolationOffset.y;
            target.zo = targetBase.z + interpolationOffset.z;
            Vec3 endWorld = ChainRenderMath.getEndWorld(target, partialTick);
            if (!check(helper, vecClose(endWorld, expectedEnd),
                    "Chain endpoint missed the interpolated chest in case " + i, target)) {
                return;
            }

            Vec3 delta = endWorld.subtract(startWorld);
            float yaw = ChainRenderMath.getYaw(delta);
            float pitch = ChainRenderMath.getPitch(delta);
            double length = delta.length();
            double horizontal = Math.cos(pitch) * length;
            // Independent trigonometric reconstruction of YP(yaw) * XP(pitch) * +Z.
            Vec3 rotatedAxis = new Vec3(
                    Math.sin(yaw) * horizontal,
                    -Math.sin(pitch) * length,
                    Math.cos(yaw) * horizontal
            );
            if (!check(helper, vecClose(rotatedAxis, delta),
                    "Chain local +Z did not aim at the target in case " + i
                            + ": expected " + delta + ", got " + rotatedAxis, target)) {
                return;
            }
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void attackRecoveryPreservesTickAndPartialWeight(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        BrassDiverEntity.AttackType harpoon = BrassDiverEntity.AttackType.HARPOON;
        int duration = harpoon.getDuration();
        try {
            invoke(diver, "beginAttack", new Class<?>[]{BrassDiverEntity.AttackType.class}, harpoon);
            invoke(diver, "setAttackTick", new Class<?>[]{int.class}, duration - 3);
            diver.tickCount = 100;
            float expectedPartialProgress = (duration - 2.5F) / duration;
            if (!check(helper, Math.abs(diver.getAttackProgress(100.5F) - expectedPartialProgress) < 1.0E-5F,
                            "Attack progress did not include partialTick", diver)
                    || !check(helper, Math.abs(diver.getAttackWeight(100.0F) - 0.5F) < 1.0E-5F
                            && Math.abs(diver.getAttackWeight(100.5F) - (2.5F / 6.0F)) < 1.0E-5F,
                            "The last six attack ticks did not fade with partialTick", diver)) {
                return;
            }

            invoke(diver, "setAttackTick", new Class<?>[]{int.class}, 10);
            invoke(diver, "cancelAttack");
            if (!check(helper, diver.getAttackType() == harpoon && diver.getAttackTick() == 10
                            && diver.getAttackRecoveryTick() == 0,
                    "Cancellation reset the attack before recovery completed", diver)
                    || !check(helper, Math.abs(diver.getAttackProgress(100.5F) - (10.0F / duration)) < 1.0E-5F,
                            "Recovery did not freeze the interrupted attack progress", diver)
                    || !check(helper, Math.abs(diver.getAttackWeight(100.5F) - (5.5F / 6.0F)) < 1.0E-5F,
                            "Recovery weight did not interpolate with partialTick", diver)) {
                return;
            }

            for (int i = 0; i < 5; i++) {
                invoke(diver, "tickAttackRecovery");
            }
            if (!check(helper, diver.getAttackType() == harpoon && diver.getAttackTick() == 10
                            && diver.getAttackRecoveryTick() == 5,
                    "Attack state was cleared before the six-tick recovery elapsed", diver)
                    || !check(helper, Math.abs(diver.getAttackWeight(100.5F) - (0.5F / 6.0F)) < 1.0E-5F,
                            "Recovery weight did not approach zero smoothly", diver)) {
                return;
            }
            invoke(diver, "tickAttackRecovery");
            if (!check(helper, diver.getAttackType() == BrassDiverEntity.AttackType.NONE
                            && diver.getAttackTick() == 0 && diver.getAttackRecoveryTick() == -1
                            && diver.getAttackWeight(100.5F) == 0.0F,
                    "Attack state did not clear after recovery", diver)) {
                return;
            }

            BrassDiverEntity.AttackType crush = BrassDiverEntity.AttackType.CRUSH;
            invoke(diver, "beginAttack", new Class<?>[]{BrassDiverEntity.AttackType.class}, crush);
            invoke(diver, "setAttackTick", new Class<?>[]{int.class}, crush.getDuration());
            invoke(diver, "finishAttack", new Class<?>[]{BrassDiverEntity.AttackType.class}, crush);
            if (!check(helper, diver.getAttackType() == crush
                            && diver.getAttackTick() == crush.getDuration()
                            && diver.getAttackRecoveryTick() == 0
                            && diver.getAttackWeight(100.5F) == 0.0F,
                    "Normal completion skipped its synchronized recovery state", diver)) {
                return;
            }
            for (int i = 0; i < BrassDiverEntity.ATTACK_RECOVERY_TICKS; i++) {
                invoke(diver, "tickAttackRecovery");
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise attack recovery: " + exception, diver);
            return;
        }
        if (!check(helper, diver.getAttackType() == BrassDiverEntity.AttackType.NONE
                        && diver.getAttackTick() == 0 && diver.getAttackRecoveryTick() == -1,
                "Normal attack recovery did not finish cleanly", diver)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void walkCycleUsesDistance(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        try {
            Method advance = BrassDiverEntity.class.getDeclaredMethod(
                    "advanceWalkCycle", double.class, boolean.class
            );
            advance.setAccessible(true);
            int first = (Integer) advance.invoke(diver, BrassDiverEntity.STEP_DISTANCE / 2.0D, true);
            float halfPhase = diver.getWalkPhase(1.0F);
            int second = (Integer) advance.invoke(diver, BrassDiverEntity.STEP_DISTANCE / 2.0D, true);
            float oneStepPhase = diver.getWalkPhase(1.0F);
            int third = (Integer) advance.invoke(diver, BrassDiverEntity.STEP_DISTANCE / 2.0D, true);
            third += (Integer) advance.invoke(diver, BrassDiverEntity.STEP_DISTANCE / 2.0D, true);
            float twoStepPhase = diver.getWalkPhase(1.0F);
            float stoppedPhase = twoStepPhase;
            int stoppedSteps = 0;
            for (int i = 0; i < 20; i++) {
                stoppedSteps += (Integer) advance.invoke(diver, 0.0D, true);
            }

            if (!check(helper, first == 0 && second == 1 && third == 1,
                    "Footfalls do not occur at STEP_DISTANCE boundaries", diver)
                    || !check(helper, Math.abs(halfPhase - Math.PI / 2.0D) < 1.0E-5D
                            && Math.abs(oneStepPhase - Math.PI) < 1.0E-5D
                            && Math.abs(twoStepPhase - Math.PI * 2.0D) < 1.0E-5D,
                            "Walk phase does not match travelled distance", diver)
                    || !check(helper, stoppedSteps == 0 && diver.getWalkPhase(1.0F) == stoppedPhase,
                            "Walk phase or footsteps advanced without movement", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise walk cycle: " + exception, diver);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void diversRejectFriendlyFire(GameTestHelper helper) {
        BrassDiverEntity attacker = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        BrassDiverEntity victim = helper.spawnWithNoFreeWill(
                ModEntities.BRASS_DIVER.get(), new BlockPos(17, 2, 19)
        );
        float before = victim.getHealth();
        attacker.setTarget(victim);
        if (!check(helper, attacker.getTarget() == null,
                        "A diver accepted another diver as its target", attacker)
                || !check(helper, !attacker.canAttack(victim) && !victim.canAttack(attacker),
                        "Diver-vs-diver melee targeting was not rejected", attacker)
                || !check(helper, !attacker.attachChain(victim),
                        "A diver attached a chain to another diver", attacker)
                || !check(helper, !victim.hurt(DamageSource.mobAttack(attacker), 7.0F),
                        "Direct diver-vs-diver damage was not rejected", victim)) {
            return;
        }

        try {
            invoke(attacker, "performCrush");
            invoke(attacker, "performHarpoon", new Class<?>[]{LivingEntity.class}, victim);
            invoke(attacker, "performPressureBurst");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise diver friendly-fire guards: " + exception, attacker);
            return;
        }
        if (!check(helper, victim.getHealth() == before,
                        "Crush, harpoon or pressure burst damaged another diver", victim)
                || !check(helper, !victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                                && !victim.hasEffect(MobEffects.DIG_SLOWDOWN)
                                && !victim.hasEffect(MobEffects.WEAKNESS),
                        "A diver attack applied effects to another diver", victim)
                || !check(helper, !attacker.isChaining() && attacker.getChainEndpoint() == null,
                        "A diver harpoon spawned or attached despite the friendly-fire guard", attacker)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void glassAllowsSightButStoneBlocksIt(GameTestHelper helper) {
        BrassDiverEntity observer = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        BrassDiverEntity target = helper.spawnWithNoFreeWill(
                ModEntities.BRASS_DIVER.get(), new BlockPos(17, 2, 21)
        );
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(x, y, 19), Blocks.GLASS);
            }
        }
        if (!check(helper, observer.hasLineOfSight(target),
                "Glass incorrectly blocked the diver's line of sight", observer)) {
            return;
        }
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(new BlockPos(x, y, 19), Blocks.STONE);
            }
        }
        if (!check(helper, !observer.hasLineOfSight(target),
                "An ordinary solid wall did not block the diver's line of sight", observer)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void sprintNoiseInvestigatesSavedPositionWithoutAggro(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        // A freshly spawned entity has not taken its first ground-collision tick.
        diver.setOnGround(true);
        Player player = helper.makeMockPlayer();
        BlockPos playerPos = helper.absolutePos(new BlockPos(17, 2, 21));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);

        try {
            player.setSprinting(false);
            player.setOnGround(false);
            player.setDeltaMovement(0.0D, 0.5D, 0.0D);
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            if (!check(helper, getField(diver, "heardNoise") == null,
                    "A non-sprinting jump emitted diver investigation noise", diver)) {
                return;
            }

            // First prove investigation pathfinding in an open area.
            player.setSprinting(true);
            player.setOnGround(true);
            player.setDeltaMovement(Vec3.ZERO);
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            Vec3 heard = (Vec3) getField(diver, "heardNoise");
            BlockPos navigationTarget = diver.getNavigation().getTargetPos();
            if (!check(helper, heard != null && heard.distanceToSqr(player.position()) < 1.0E-6D
                            && heard.z > diver.getZ(),
                    "Sprint noise did not save the actual world-space noise position", diver)
                    || !check(helper, navigationTarget != null
                                    && navigationTarget.getZ() > diver.blockPosition().getZ(),
                            "Open-area noise investigation did not path toward the saved position", diver)
                    || !check(helper, diver.getTarget() == null,
                            "Investigation noise directly assigned a combat target", diver)) {
                return;
            }

            // Then put a real solid wall between the same diver and player.
            // The saved noise may still be investigated, but must never aggro.
            for (int x = 16; x <= 18; x++) {
                for (int y = 2; y <= 6; y++) {
                    helper.setBlock(new BlockPos(x, y, 19), Blocks.STONE);
                }
            }
            if (!check(helper, !diver.hasLineOfSight(player),
                    "The noise test wall did not actually occlude the player", diver)) {
                return;
            }
            diver.getNavigation().stop();
            setInt(diver, "noiseCooldown", 0);
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            Vec3 behindWall = (Vec3) getField(diver, "heardNoise");
            if (!check(helper, behindWall != null
                            && behindWall.distanceToSqr(player.position()) < 1.0E-6D,
                    "The occluded sprint noise was not saved for investigation", diver)
                    || !check(helper, diver.getTarget() == null,
                            "Noise through a solid wall caused direct target aggro", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not inspect noise investigation state: " + exception, diver);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "directorBatch", timeoutTicks = 60)
    public static void directorTimerWeatherAndViewRules(GameTestHelper helper) {
        RandomSource random = RandomSource.create(991737L);
        for (int i = 0; i < 2048; i++) {
            int delay = BrassDiverDirectorSpawner.nextSpawnDelay(random);
            if (!check(helper, delay >= BrassDiverCommonConfig.minSpawnIntervalTicks()
                            && delay <= Math.max(BrassDiverCommonConfig.minSpawnIntervalTicks(),
                            BrassDiverCommonConfig.maxSpawnIntervalTicks()),
                    "Director interval outside configured bounds: " + delay, null)) {
                return;
            }
        }

        float clearDay = BrassDiverDirectorSpawner.spawnChance(false, false, false);
        float night = BrassDiverDirectorSpawner.spawnChance(true, false, false);
        float rain = BrassDiverDirectorSpawner.spawnChance(false, true, false);
        float storm = BrassDiverDirectorSpawner.spawnChance(false, true, true);
        if (!check(helper, Math.abs(clearDay - 0.05F) < 1.0E-6F
                        && Math.abs(night - 0.45F) < 1.0E-6F
                        && Math.abs(rain - 0.60F) < 1.0E-6F
                        && Math.abs(storm - 0.85F) < 1.0E-6F
                        && Math.abs(BrassDiverDirectorSpawner.spawnChance(true, true, false) - 0.75F) < 1.0E-6F,
                "Configured director weather chances changed", null)) {
            return;
        }

        Player player = helper.makeMockPlayer();
        player.setPos(0.0D, 64.0D, 0.0D);
        player.setXRot(0.0F);
        player.setYRot(0.0F); // Vanilla yaw zero looks along +Z.
        Vec3 eye = player.getEyePosition();
        if (!check(helper, BrassDiverDirectorSpawner.isOutsideView(player, eye.add(0.0D, 0.0D, -10.0D)),
                        "A point directly behind the player passed the view check", player)
                || !check(helper, !BrassDiverDirectorSpawner.isOutsideView(player, eye.add(0.0D, 0.0D, 10.0D)),
                        "A point directly in front of the player passed the view check", player)
                || !check(helper, BrassDiverDirectorSpawner.isOutsideView(player, eye.add(10.0D, 0.0D, 0.0D)),
                        "A perpendicular point with dot 0 did not pass the < 0.2 rule", player)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "directorBatch", timeoutTicks = 100)
    public static void directorSpawnsOnlyOneHiddenDiver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
        Difficulty previousDifficulty = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.NORMAL, false);
        Player player = helper.makeMockPlayer();
        BlockPos playerPos = helper.absolutePos(DIVER_POS);
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        player.setXRot(0.0F);
        player.setYRot(90.0F); // Look along -X; the deterministic candidate is at +X.

        int candidateX = Mth.floor(player.getX() + BrassDiverDirectorSpawner.MIN_SPAWN_DISTANCE);
        int candidateZ = Mth.floor(player.getZ());
        BlockPos column = new BlockPos(candidateX, 0, candidateZ);
        int feetY = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).getY();
        Map<BlockPos, BlockState> originalBlocks = new HashMap<>();
        // Batches are sequential, but vanilla leaves entities from a completed
        // batch in the level. The other test in directorBatch creates no entities,
        // so removing those leftovers cannot disrupt an active gameplay test.
        for (BrassDiverEntity leftover : livingDivers(level)) {
            leftover.discard();
        }
        List<BrassDiverEntity> before = livingDivers(level);
        try {
            // Build and clear a 5x5 platform so the diver's full width and four
            // vertical blocks fit. Everything outside the template is restored.
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int x = candidateX + dx;
                    int z = candidateZ + dz;
                    setWorldBlock(level, new BlockPos(x, feetY - 1, z),
                            Blocks.STONE.defaultBlockState(), originalBlocks);
                    for (int y = 0; y <= BrassDiverDirectorSpawner.REQUIRED_CLEARANCE_BLOCKS; y++) {
                        setWorldBlock(level, new BlockPos(x, feetY + y, z),
                                Blocks.AIR.defaultBlockState(), originalBlocks);
                    }
                }
            }

            BlockPos expected = new BlockPos(candidateX, feetY, candidateZ);
            BlockPos found = BrassDiverDirectorSpawner.findSpawnPosition(level, player, new FixedRandom());
            if (!check(helper, expected.equals(found),
                    "Director did not select the deterministic hidden surface: " + found, player)) {
                return;
            }
            double distance = Math.hypot(found.getX() + 0.5D - player.getX(),
                    found.getZ() + 0.5D - player.getZ());
            if (!check(helper, distance >= BrassDiverDirectorSpawner.MIN_SPAWN_DISTANCE
                            && distance <= BrassDiverDirectorSpawner.MAX_SPAWN_DISTANCE,
                    "Director spawn distance outside 25–45 blocks: " + distance, player)
                    || !check(helper, BrassDiverDirectorSpawner.isOutsideView(player, Vec3.atCenterOf(found)),
                            "Director selected a point inside the player's view cone", player)
                    || !check(helper, BrassDiverDirectorSpawner.hasClearance(level, found),
                            "Director selected a point without four clear blocks", player)) {
                return;
            }

            boolean spawned = BrassDiverDirectorSpawner.trySpawnForPlayer(level, player, new FixedRandom());
            BrassDiverEntity created = null;
            for (BrassDiverEntity diver : livingDivers(level)) {
                if (!before.contains(diver)) {
                    created = diver;
                    break;
                }
            }
            if (!check(helper, spawned && created != null,
                    "Director did not spawn the validated hidden diver", player)) {
                return;
            }
            Vec3 expectedCenter = new Vec3(expected.getX() + 0.5D, expected.getY(), expected.getZ() + 0.5D);
            if (!check(helper, !created.isPersistenceRequired(),
                    "Director diver must use the idle timer instead of unconditional persistence", created)
                    || !check(helper, created.getTarget() == player,
                            "Director diver did not acquire its initial hunt target", created)
                    || !check(helper, created.isStalking() && created.getStalkTicks() == BrassDiverEntity.STALK_TICKS,
                            "Director diver did not begin its silent stalk", created)
                    || !check(helper, BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level)
                            == BrassDiverCommonConfig.serverSpawnCooldownTicks(),
                            "A successful director spawn did not start the server cooldown", created)
                    || !check(helper, created.distanceToSqr(expectedCenter) < 1.0E-6D,
                            "Director diver spawned at the wrong position", created)) {
                return;
            }

            // Move the mock player, not the non-persistent diver. Teleporting the
            // diver into an unloaded section removes it from LevelEntityGetter and
            // would test chunk visibility instead of the 120-block radius rule.
            player.setPos(created.getX() - 119.0D, created.getY(), created.getZ());
            if (!check(helper, livingDivers(level).contains(created),
                    "The 119-block radius test unloaded its diver", created)
                    || !check(helper, BrassDiverDirectorSpawner.hasLivingDiverWithin(
                            level, player, BrassDiverDirectorSpawner.UNIQUE_RADIUS),
                    "A living diver at 119 blocks was not detected", created)) {
                return;
            }
            player.setPos(created.getX() - 121.0D, created.getY(), created.getZ());
            if (!check(helper, livingDivers(level).contains(created),
                    "The server-wide uniqueness test unloaded its diver", created)
                    || !check(helper, !BrassDiverDirectorSpawner.hasLivingDiverWithin(
                            level, player, BrassDiverDirectorSpawner.UNIQUE_RADIUS),
                    "The 120-block radius check included a diver at 121 blocks", created)
                    || !check(helper, BrassDiverDirectorSpawner.hasLivingDiver(level),
                            "The server-wide loaded-entity uniqueness check missed a diver", created)) {
                return;
            }

            int count = livingDivers(level).size();
            if (!check(helper, !BrassDiverDirectorSpawner.trySpawnForPlayer(
                            level, player, new FixedRandom()),
                    "Director spawned a second pursuer", created)
                    || !check(helper, livingDivers(level).size() == count,
                            "The duplicate attempt changed the living diver count", created)) {
                return;
            }
        } finally {
            for (BrassDiverEntity diver : livingDivers(level)) {
                if (!before.contains(diver)) {
                    diver.discard();
                }
            }
            for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
            level.getServer().setDifficulty(previousDifficulty, false);
            BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zStalkBatch", timeoutTicks = 60)
    public static void stalkEndsOnProximityEyeContactAndTimeout(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        Player player = helper.makeMockPlayer();
        try {
            // Keep the ray fixture above terrain so only the crosshair rules
            // are under test, not an accidental surface occlusion.
            diver.setPos(diver.getX(), 150.0D, diver.getZ());
            player.setPos(diver.getX() + 20.0D, diver.getY(), diver.getZ());
            // A mock player has no server connection tick to copy body yaw into
            // yHeadRot. Deliberately diverge current/old body and head rotations:
            // the server crosshair must follow body yaw, not LivingEntity's
            // head-lerped view vector. Head yaw points at the diver while the
            // body looks away in this first case.
            setStalkFixtureRotations(player, -90.0F, 90.0F);
            diver.beginStalk(player);
            Method tick = BrassDiverEntity.class.getDeclaredMethod("tickStalk");
            tick.setAccessible(true);
            if (!check(helper, diver.isStalking() && diver.getStalkTicks() == 300
                            && diver.getAmbientSoundInterval() == 1200,
                    "Director stalk did not start silently at range", diver)) {
                return;
            }
            tick.invoke(diver);
            if (!check(helper, diver.isStalking() && diver.getStalkTicks() == 299,
                    "Looking away ended the stalk early even though only the stale head yaw aimed at the diver",
                    diver)) {
                return;
            }

            // Now the body looks directly at the diver at -X while both current
            // and old head yaw point away. This is the inverse regression case.
            setStalkFixtureRotations(player, 90.0F, -90.0F);
            tick.invoke(diver);
            if (!check(helper, !diver.isStalking() && diver.getTarget() == player,
                    "Direct crosshair contact did not start hunting: distance=" + diver.distanceTo(player)
                            + ", los=" + diver.hasLineOfSight(player) + ", bodyYaw=" + player.getYRot()
                            + ", headYaw=" + player.getYHeadRot() + ", oldBodyYaw=" + player.yRotO
                            + ", oldHeadYaw=" + player.yHeadRotO + ", pitch=" + player.getXRot()
                            + ", stalk=" + diver.getStalkTicks(), diver)) {
                return;
            }

            setStalkFixtureRotations(player, -90.0F, 90.0F);
            diver.beginStalk(player);
            player.setPos(diver.getX() + 13.0D, diver.getY(), diver.getZ());
            tick.invoke(diver);
            if (!check(helper, !diver.isStalking(), "Proximity did not end the stalk", diver)) {
                return;
            }

            player.setPos(diver.getX() + 20.0D, diver.getY(), diver.getZ());
            // Keep the head aimed at the diver throughout the timeout case;
            // only the body/crosshair looks away, so a head-based ray would
            // incorrectly end the stalk on its first tick.
            setStalkFixtureRotations(player, -90.0F, 90.0F);
            diver.beginStalk(player);
            for (int i = 0; i < BrassDiverEntity.STALK_TICKS; i++) {
                tick.invoke(diver);
            }
            if (!check(helper, !diver.isStalking() && diver.getStalkTicks() == 0
                            && diver.getTarget() == player,
                    "The 300-tick stalk did not transition to hunting", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise stalk transitions: " + exception, diver);
            return;
        } finally {
            diver.discard();
        }
        helper.succeed();
    }

    private static void setStalkFixtureRotations(Player player, float bodyYaw, float headYaw) {
        player.setYRot(bodyYaw);
        player.yRotO = -bodyYaw;
        player.setXRot(0.0F);
        player.xRotO = 30.0F;
        player.setYHeadRot(headYaw);
        player.yHeadRotO = -headYaw;
    }

    @GameTest(template = TEMPLATE, batch = "zStalkBatch", timeoutTicks = 80)
    public static void stalkBlocksGameplayAttacksForBothVariants(GameTestHelper helper) {
        clearHarpoonTestEntities(helper);
        for (int x = 2; x <= 23; x++) {
            for (int z = 16; z <= 20; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 7; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BrassDiverEntity ordinary = helper.spawn(ModEntities.BRASS_DIVER.get(), new BlockPos(2, 2, 17));
        CorruptedBrassDiverEntity corrupted = helper.spawn(
                ModEntities.BROKEN_SPEAR.get(), new BlockPos(2, 2, 19));
        ServerPlayer player = spawnServerPlayer(helper, DIVER_POS);
        BrassDiverEntity[] divers = {ordinary, corrupted};
        try {
            player.setPos(22.5D, 2.0D, 17.5D);
            player.setHealth(player.getMaxHealth());
            // Body/crosshair looks +X, away from both divers behind it. The
            // stale head yaw deliberately points back at them.
            setStalkFixtureRotations(player, -90.0F, 90.0F);
            for (BrassDiverEntity diver : divers) {
                setInt(diver, "globalCooldown", 0);
                setInt(diver, "crushCooldown", 0);
                setInt(diver, "harpoonCooldown", 0);
                setInt(diver, "burstCooldown", 0);
                diver.beginStalk(player);
            }
        } catch (ReflectiveOperationException exception) {
            cleanupStalkAttackFixture(helper, player, divers);
            helper.fail("Could not configure the stalk attack lockout: " + exception, ordinary);
            return;
        }

        float healthBefore = player.getHealth();
        AtomicBoolean attackObserved = new AtomicBoolean();
        helper.onEachTick(() -> {
            for (BrassDiverEntity diver : divers) {
                if (diver.getAttackType() != BrassDiverEntity.AttackType.NONE
                        || diver.isChaining() || diver.getChainEndpoint() != null
                        || !helper.getLevel().getEntitiesOfClass(HarpoonEntity.class,
                                diver.getBoundingBox().inflate(40.0D),
                                hook -> hook.getOwner() == diver && !hook.isRemoved()).isEmpty()) {
                    attackObserved.set(true);
                }
            }
            if (player.getHealth() < healthBefore || player.isOnFire()
                    || player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                    || player.hasEffect(MobEffects.WEAKNESS)
                    || player.hasEffect(MobEffects.BLINDNESS)) {
                attackObserved.set(true);
            }
        });
        helper.runAtTickTime(20, () -> {
            BlockPos door = new BlockPos(4, 2, 17);
            try {
                for (BrassDiverEntity diver : divers) {
                    if (!check(helper, diver.isStalking() && !diver.canAttack(player)
                                    && diver.getAttackType() == BrassDiverEntity.AttackType.NONE,
                            "Observation ended or permitted an attack before its existing exit rules", diver)) {
                        return;
                    }
                }
                if (!check(helper, !attackObserved.get() && player.getHealth() == healthBefore,
                        "A live combat goal damaged or attacked the player during observation", player)) {
                    return;
                }

                // Direct invocation must not bypass the same lockout. Restore
                // the observed target explicitly because target goals may have
                // rejected it through canAttack while observation continues.
                Vec3 playerPosition = player.position();
                for (BrassDiverEntity diver : divers) {
                    diver.setTarget(player);
                    for (BrassDiverEntity.AttackType attack : new BrassDiverEntity.AttackType[]{
                            BrassDiverEntity.AttackType.CRUSH,
                            BrassDiverEntity.AttackType.HARPOON,
                            BrassDiverEntity.AttackType.PRESSURE_BURST,
                            BrassDiverEntity.AttackType.DOOR_BASH,
                            BrassDiverEntity.AttackType.TUNNEL_GRAB
                    }) {
                        invoke(diver, "performAttack", new Class<?>[]{
                                BrassDiverEntity.AttackType.class, LivingEntity.class
                        }, attack, player);
                    }
                    invoke(diver, "performHarpoon", new Class<?>[]{LivingEntity.class}, player);
                    diver.doHurtTarget(player);
                    Method choose = BrassDiverEntity.class.getDeclaredMethod("chooseAttack", double.class);
                    choose.setAccessible(true);
                    if (!check(helper, choose.invoke(diver, 20.0D) == BrassDiverEntity.AttackType.NONE,
                            "Attack selection was available during observation", diver)) {
                        return;
                    }
                    Method hold = BrassDiverEntity.class.getDeclaredMethod(
                            "holdTunnelGrabbedPlayer", Player.class);
                    hold.setAccessible(true);
                    hold.invoke(diver, player);
                    Method throwGrab = BrassDiverEntity.class.getDeclaredMethod(
                            "throwTunnelGrabbedPlayer", Player.class, Vec3.class);
                    throwGrab.setAccessible(true);
                    throwGrab.invoke(diver, player, new Vec3(1.0D, 0.0D, 0.0D));
                    if (!check(helper, diver.getGrabbedTargetId() < 0
                                    && helper.getLevel().getEntitiesOfClass(HarpoonEntity.class,
                                            diver.getBoundingBox().inflate(40.0D),
                                            hook -> hook.getOwner() == diver && !hook.isRemoved()).isEmpty(),
                            "A direct attack created a hook or grab during observation", diver)) {
                        return;
                    }
                }
                invoke(corrupted, "performAttack", new Class<?>[]{
                        BrassDiverEntity.AttackType.class, LivingEntity.class
                }, BrassDiverEntity.AttackType.OVERPRESSURE_SLAM, player);
                Method impact = CorruptedBrassDiverEntity.class.getDeclaredMethod("impactSlam");
                impact.setAccessible(true);
                impact.invoke(corrupted);

                helper.setBlock(door, Blocks.OAK_DOOR);
                ordinary.setTarget(player);
                invoke(ordinary, "performAttack", new Class<?>[]{
                        BrassDiverEntity.AttackType.class, LivingEntity.class
                }, BrassDiverEntity.AttackType.DOOR_BASH, player);
                if (!check(helper, corrupted.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.NONE
                                && helper.getBlockState(door).is(Blocks.OAK_DOOR)
                                && player.getHealth() == healthBefore
                                && player.position().distanceToSqr(playerPosition) < 1.0E-6D,
                        "A direct slam/door/grab path bypassed observation lockout", player)) {
                    return;
                }
                helper.succeed();
            } catch (ReflectiveOperationException exception) {
                helper.fail("Could not exercise stalk attack lockout: " + exception, ordinary);
            } finally {
                helper.setBlock(door, Blocks.AIR);
                cleanupStalkAttackFixture(helper, player, divers);
            }
        });
    }

    private static void cleanupStalkAttackFixture(GameTestHelper helper, ServerPlayer player,
                                                   BrassDiverEntity[] divers) {
        for (BrassDiverEntity diver : divers) {
            for (HarpoonEntity hook : helper.getLevel().getEntitiesOfClass(
                    HarpoonEntity.class, diver.getBoundingBox().inflate(40.0D),
                    hook -> hook.getOwner() == diver)) {
                hook.discard();
            }
            diver.discard();
        }
        if (player != null && !player.isRemoved()) {
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void postKillRetreatBlocksReAggroAndDiscardsBothVariants(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BrassDiverEntity ordinary = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        CorruptedBrassDiverEntity corrupted = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        try {
            Method tick = BrassDiverEntity.class.getDeclaredMethod("tickPostKillDespawn");
            tick.setAccessible(true);
            boolean firstVariant = true;
            for (BrassDiverEntity diver : new BrassDiverEntity[]{ordinary, corrupted}) {
                // Use a different player for the second variant: this is a
                // genuine later kill, not another notification for the first
                // death. Its cooldown must refresh the shared server gate.
                Player player = helper.makeMockPlayer();
                if (firstVariant) {
                    BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
                } else if (!check(helper,
                        BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level) == 17999,
                        "The distinct-kill fixture did not retain the first server cooldown", diver)) {
                    return;
                }
                player.setPos(diver.getX() + 2.0D, diver.getY(), diver.getZ());
                diver.setTarget(player);
                diver.awardKillScore(player, 0, DamageSource.mobAttack(diver));
                if (!check(helper, diver.isPostKillDespawning()
                                && diver.getPostKillDespawnTicks() == 900
                                && diver.getTarget() == null && !diver.canAttack(player)
                                && BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level) == 18000,
                        "Player kill did not start post-kill retreat and cooldown", diver)) {
                    return;
                }
                diver.setTarget(player);
                if (!check(helper, diver.getTarget() == null,
                        "A retreating diver re-acquired its dead player", diver)) {
                    return;
                }

                // Advance both timers once, then report the same death through
                // vanilla kill credit and Forge's death-event entry point.
                // Neither duplicate may restart retreat or the server cooldown.
                BrassDiverDirectorSpawner.tickServerCooldown(level.getServer());
                tick.invoke(diver);
                if (!check(helper, diver.getPostKillDespawnTicks() == 899
                                && BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level) == 17999,
                        "The duplicate-kill fixture did not advance both timers exactly once", diver)) {
                    return;
                }
                diver.awardKillScore(player, 0, DamageSource.mobAttack(diver));
                BrassDiverDirectorSpawner.onPlayerKill(diver, player);
                if (!check(helper, diver.getPostKillDespawnTicks() == 899
                                && BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level) == 17999,
                        "A duplicate kill notification restarted retreat or the server cooldown", diver)) {
                    return;
                }

                // One tick has already elapsed; advance the remaining 898 to
                // reach the exact pre-despawn boundary at one tick remaining.
                for (int i = 1; i < 899; i++) {
                    tick.invoke(diver);
                }
                if (!check(helper, !diver.isRemoved() && diver.getPostKillDespawnTicks() == 1,
                        "Post-kill diver despawned before 900 ticks", diver)) {
                    return;
                }
                tick.invoke(diver);
                if (!check(helper, diver.isRemoved() && diver.getTarget() == null,
                        "Post-kill diver did not silently discard on tick 900", diver)) {
                    return;
                }
                firstVariant = false;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise post-kill retreat: " + exception, ordinary);
            return;
        } finally {
            ordinary.discard();
            corrupted.discard();
            BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "directorBatch", timeoutTicks = 60)
    public static void directorCooldownIsServerWideAndLastsEighteenThousandTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
        try {
            BrassDiverDirectorSpawner.startServerSpawnCooldown(level);
            for (int i = 0; i < 17999; i++) {
                BrassDiverDirectorSpawner.tickServerCooldown(level.getServer());
            }
            if (!check(helper, BrassDiverDirectorSpawner.getServerSpawnCooldownTicks(level) == 1
                            && BrassDiverDirectorSpawner.isServerSpawnCooldownActive(level),
                    "Director cooldown expired before 18000 ticks", null)) {
                return;
            }
            BrassDiverDirectorSpawner.tickServerCooldown(level.getServer());
            if (!check(helper, !BrassDiverDirectorSpawner.isServerSpawnCooldownActive(level),
                    "Director cooldown did not expire after 18000 ticks", null)) {
                return;
            }
        } finally {
            BrassDiverDirectorSpawner.clearServerSpawnCooldown(level);
        }
        helper.succeed();
    }

    // A real player and global nearest-player lookups must not run concurrently
    // with directorBatch's uniqueness and mock-player assertions.
    @GameTest(template = TEMPLATE, batch = "idleDespawnBatch", timeoutTicks = 60)
    public static void idleDespawnRequiresTimeAndDistance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(DIVER_POS);
        BrassDiverEntity diver = createIdleTestDiver(level, pos);
        BrassDiverEntity noPlayerDiver = null;
        ServerPlayer player = null;
        try {
            if (!check(helper, level.addFreshEntity(diver), "Could not add the idle despawn test diver", diver)) {
                return;
            }
            player = spawnServerPlayer(helper, pos);
            if (!check(helper, level.getNearestPlayer(diver, -1.0D) == player,
                    "The spawned test player was not visible to nearest-player lookup", diver)) {
                return;
            }

            diver.setTarget(player);
            setInt(diver, "noTargetTicks", BrassDiverEntity.IDLE_DESPAWN_TICKS - 1);
            invoke(diver, "tickIdleDespawn");
            if (!check(helper, diver.getNoTargetTicks() == 0 && !diver.isRemoved(),
                    "Acquiring a target did not reset the idle despawn timer", diver)) {
                return;
            }

            diver.setTarget(null);
            player.setPos(diver.getX() + BrassDiverEntity.IDLE_DESPAWN_DISTANCE,
                    diver.getY(), diver.getZ());
            setInt(diver, "noTargetTicks", BrassDiverEntity.IDLE_DESPAWN_TICKS - 1);
            invoke(diver, "tickIdleDespawn");
            if (!check(helper, !diver.isRemoved()
                            && diver.getNoTargetTicks() == BrassDiverEntity.IDLE_DESPAWN_TICKS,
                    "Tick 3600 discarded a diver before the time threshold was exceeded", diver)) {
                return;
            }

            setInt(diver, "noTargetTicks", BrassDiverEntity.IDLE_DESPAWN_TICKS);
            invoke(diver, "tickIdleDespawn");
            if (!check(helper, !diver.isRemoved()
                            && diver.getNoTargetTicks() == BrassDiverEntity.IDLE_DESPAWN_TICKS + 1,
                    "A diver at exactly 64 blocks was discarded at tick 3601", diver)) {
                return;
            }

            player.setPos(diver.getX() + BrassDiverEntity.IDLE_DESPAWN_DISTANCE + 0.01D,
                    diver.getY(), diver.getZ());
            setInt(diver, "noTargetTicks", BrassDiverEntity.IDLE_DESPAWN_TICKS - 1);
            invoke(diver, "tickIdleDespawn");
            if (!check(helper, !diver.isRemoved()
                            && diver.getNoTargetTicks() == BrassDiverEntity.IDLE_DESPAWN_TICKS,
                    "Distance alone discarded a diver at tick 3600", diver)) {
                return;
            }
            invoke(diver, "tickIdleDespawn");
            if (!check(helper, diver.isRemoved()
                            && diver.getNoTargetTicks() == BrassDiverEntity.IDLE_DESPAWN_TICKS + 1,
                    "Tick 3601 beyond 64 blocks did not silently discard the diver", diver)) {
                return;
            }

            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            noPlayerDiver = createIdleTestDiver(level, pos);
            if (!check(helper, level.addFreshEntity(noPlayerDiver),
                    "Could not add the no-player idle despawn test diver", noPlayerDiver)) {
                return;
            }
            setInt(noPlayerDiver, "noTargetTicks", BrassDiverEntity.IDLE_DESPAWN_TICKS);
            invoke(noPlayerDiver, "tickIdleDespawn");
            if (!check(helper, noPlayerDiver.isRemoved(),
                    "An idle diver with no player in the level was not discarded", noPlayerDiver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise idle despawn: " + exception, diver);
            return;
        } finally {
            diver.discard();
            if (noPlayerDiver != null) {
                noPlayerDiver.discard();
            }
            if (player != null && !player.isRemoved()) {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        }
        helper.succeed();
    }

    private static BrassDiverEntity createIdleTestDiver(ServerLevel level, BlockPos pos) {
        BrassDiverEntity diver = BrassDiverDirectorSpawner.createDiver(level, 0.0F);
        diver.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        diver.removeFreeWill();
        return diver;
    }

    /** Adds a real ServerPlayer without opening a socket; disconnected packets simply queue. */
    private static ServerPlayer spawnServerPlayer(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "brassdiver-gametest"), null);
        new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.CLIENTBOUND), player);
        // These tests invoke attacks synchronously, before vanilla's 60-tick
        // spawn protection could expire. Clear only the test player's protection.
        player.setInvulnerable(false);
        player.invulnerableTime = 0;
        player.getAbilities().invulnerable = false;
        try {
            Field spawnProtection = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            spawnProtection.setAccessible(true);
            spawnProtection.setInt(player, 0);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not clear GameTest player spawn protection", exception);
        }
        player.setPos(pos.getX() + 2.5D, pos.getY(), pos.getZ() + 0.5D);
        level.addNewPlayer(player);
        return player;
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void commonConfigAndCorruptedSoundDefaults(GameTestHelper helper) {
        BrassDiverEntity ordinary = BrassDiverDirectorSpawner.createDiver(helper.getLevel(), 0.0F);
        BrassDiverEntity corrupted = BrassDiverDirectorSpawner.createDiver(helper.getLevel(), 1.0F);
        try {
            if (!check(helper, BrassDiverCommonConfig.minSpawnIntervalTicks() == 12000
                            && BrassDiverCommonConfig.maxSpawnIntervalTicks() == 24000
                            && BrassDiverCommonConfig.serverSpawnCooldownTicks() == 18000
                            && BrassDiverCommonConfig.attackDamage() == 17.0D
                            && !BrassDiverCommonConfig.enableWallGas()
                            && Math.abs(BrassDiverCommonConfig.corruptedVariantChance() - 0.15F) < 1.0E-6F
                            && BrassDiverCommonConfig.maxHealth(false) == 300.0D
                            && BrassDiverCommonConfig.maxHealth(true) == 300.0D
                            && BrassDiverCommonConfig.harpoonDamage(false) == 7.0F
                            && BrassDiverCommonConfig.harpoonDamage(true) == 7.0F
                            && !BrassDiverCommonConfig.corruptedBreaksPlanks(),
                    "Common config defaults changed", null)
                    || !check(helper, ordinary.getMaxHealth() == 300.0F
                            && corrupted.getMaxHealth() == 300.0F
                            && ordinary.getAttributeValue(Attributes.ATTACK_DAMAGE) == 17.0D
                            && corrupted.getAttributeValue(Attributes.ATTACK_DAMAGE) == 17.0D
                            && ordinary.getHarpoonDamage() == 7.0F
                            && corrupted.getHarpoonDamage() == 7.0F,
                            "Configured attributes were not applied to newly created divers", corrupted)
                    || !check(helper, ModSounds.POST_KILL_EXHALE.get() != null
                            && ModSounds.CORRUPTED_AMBIENT.get() != null
                            && ModSounds.CORRUPTED_STEP.get() != null
                            && ModSounds.CORRUPTED_HURT.get() != null
                            && ModSounds.CORRUPTED_DEATH.get() != null
                            && ModSounds.CORRUPTED_SLAM.get() != null,
                            "A corrupted sound event is not registered", null)) {
                return;
            }
        } finally {
            ordinary.discard();
            corrupted.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void doorBashBreaksPathBlocksForBothVariants(GameTestHelper helper) {
        if (!verifyDoorBash(helper, ModEntities.BRASS_DIVER.get())
                || !verifyDoorBash(helper, ModEntities.BROKEN_SPEAR.get())) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void doorBashGoalRequiresLivingTarget(GameTestHelper helper) {
        if (!verifyDoorBashGoal(helper, false) || !verifyDoorBashGoal(helper, true)
                || !verifyDoorBashTargetLoss(helper)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zGriefingBatch", timeoutTicks = 60)
    public static void doorBashRespectsMobGriefing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean previous = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        BrassDiverEntity diver = null;
        IronGolem target = null;
        try {
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
            diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
            target = target(helper, new BlockPos(17, 2, 21));
            BlockPos glass = new BlockPos(17, 2, 19);
            helper.setBlock(glass, Blocks.GLASS);
            diver.setTarget(target);
            invoke(diver, "performAttack", new Class<?>[]{
                    BrassDiverEntity.AttackType.class, LivingEntity.class
            }, BrassDiverEntity.AttackType.DOOR_BASH, target);
            if (!check(helper, helper.getBlockState(glass).is(Blocks.GLASS),
                    "Door bash ignored mobGriefing=false", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise door-bash griefing protection: " + exception, diver);
            return;
        } finally {
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(previous, level.getServer());
            if (diver != null) {
                diver.discard();
            }
            if (target != null) {
                target.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zDashBatch", timeoutTicks = 60)
    public static void corruptedDashBreaksObstaclesAndHonorsPlankConfig(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean previous = BrassDiverCommonConfig.corruptedBreaksPlanks();
        boolean previousGriefing = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        CorruptedBrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 21));
        BlockPos glass = new BlockPos(17, 2, 17);
        BlockPos leaves = new BlockPos(18, 2, 17);
        BlockPos planks = new BlockPos(16, 2, 17);
        BlockPos stone = new BlockPos(16, 3, 17);
        BlockPos fence = new BlockPos(17, 3, 17);
        BlockPos door = new BlockPos(18, 3, 17);
        BlockPos gate = new BlockPos(16, 4, 17);
        BlockPos trapdoor = new BlockPos(17, 4, 17);
        try {
            BrassDiverCommonConfig.CORRUPTED_BREAKS_PLANKS.set(false);
            helper.setBlock(glass, Blocks.GLASS);
            helper.setBlock(leaves, Blocks.OAK_LEAVES);
            helper.setBlock(planks, Blocks.OAK_PLANKS);
            helper.setBlock(stone, Blocks.STONE);
            helper.setBlock(fence, Blocks.OAK_FENCE);
            helper.setBlock(door, Blocks.OAK_DOOR);
            helper.setBlock(gate, Blocks.OAK_FENCE_GATE);
            helper.setBlock(trapdoor, Blocks.OAK_TRAPDOOR);
            Method begin = BrassDiverEntity.class.getDeclaredMethod(
                    "beginAttack", BrassDiverEntity.AttackType.class);
            Method perform = BrassDiverEntity.class.getDeclaredMethod(
                    "performAttack", BrassDiverEntity.AttackType.class, LivingEntity.class);
            Method breakBlocks = CorruptedBrassDiverEntity.class.getDeclaredMethod("breakDashObstacles");
            begin.setAccessible(true);
            perform.setAccessible(true);
            breakBlocks.setAccessible(true);
            begin.invoke(diver, BrassDiverEntity.AttackType.OVERPRESSURE_SLAM);
            breakBlocks.invoke(diver);
            if (!check(helper, diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.WINDUP
                            && helper.getBlockState(glass).is(Blocks.GLASS)
                            && helper.getBlockState(fence).is(Blocks.OAK_FENCE),
                    "Dash destruction ran outside the DASH phase", diver)) {
                return;
            }
            perform.invoke(diver, BrassDiverEntity.AttackType.OVERPRESSURE_SLAM, target);
            Vec3 motion = new Vec3(0.2D, 0.0D, 0.3D);
            diver.setDeltaMovement(motion);
            breakBlocks.invoke(diver);
            if (!check(helper, diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.DASH
                            && helper.getBlockState(glass).isAir()
                            && helper.getBlockState(leaves).isAir()
                            && helper.getBlockState(fence).isAir()
                            && helper.getBlockState(door).isAir()
                            && helper.getBlockState(gate).isAir()
                            && helper.getBlockState(trapdoor).isAir()
                            && helper.getBlockState(planks).is(Blocks.OAK_PLANKS)
                            && helper.getBlockState(stone).is(Blocks.STONE)
                            && vecClose(diver.getDeltaMovement(), motion)
                            && CorruptedBrassDiverEntity.SLAM_DASH_SPEED == 1.35D,
                    "Dash destruction changed its default filters or motion", diver)) {
                return;
            }

            BrassDiverCommonConfig.CORRUPTED_BREAKS_PLANKS.set(true);
            helper.setBlock(planks, Blocks.OAK_PLANKS);
            breakBlocks.invoke(diver);
            if (!check(helper, helper.getBlockState(planks).isAir()
                            && helper.getBlockState(stone).is(Blocks.STONE)
                            && vecClose(diver.getDeltaMovement(), motion),
                    "corruptedBreaksPlanks=true did not break only the enabled planks", diver)) {
                return;
            }

            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(false, level.getServer());
            helper.setBlock(glass, Blocks.GLASS);
            helper.setBlock(fence, Blocks.OAK_FENCE);
            breakBlocks.invoke(diver);
            if (!check(helper, helper.getBlockState(glass).is(Blocks.GLASS)
                            && helper.getBlockState(fence).is(Blocks.OAK_FENCE)
                            && vecClose(diver.getDeltaMovement(), motion),
                    "Corrupted dash ignored mobGriefing=false or changed motion", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise corrupted dash destruction: " + exception, diver);
            return;
        } finally {
            BrassDiverCommonConfig.CORRUPTED_BREAKS_PLANKS.set(previous);
            level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING).set(previousGriefing, level.getServer());
            diver.discard();
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 60)
    public static void pressureBurstDamage(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 19));
        float before = target.getHealth();
        try {
            invoke(diver, "performPressureBurst");
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not invoke pressure burst: " + exception, diver);
            return;
        }
        if (!check(helper, target.getHealth() < before, "Pressure burst did not damage its target", target)
                || !check(helper, target.hasEffect(MobEffects.WEAKNESS),
                        "Pressure burst did not apply weakness", target)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zPressureBatch", timeoutTicks = 60)
    public static void pressureResetWallGasIsOptInAndNonDamaging(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Difficulty previousDifficulty = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.NORMAL, false);
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 19), Blocks.STONE);
                helper.setBlock(new BlockPos(x, y, 20), Blocks.AIR);
                helper.setBlock(new BlockPos(x, y, 21), Blocks.AIR);
            }
        }
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        ServerPlayer player = spawnServerPlayer(helper, helper.absolutePos(new BlockPos(15, 2, 21)));
        player.getAbilities().invulnerable = false;
        float initialHealth = player.getHealth();
        try {
            setInt(diver, "globalCooldown", 0);
            setInt(diver, "crushCooldown", 0);
            setInt(diver, "harpoonCooldown", 0);
            setInt(diver, "burstCooldown", 0);
            diver.setTarget(player);
            Method tick = BrassDiverEntity.class.getDeclaredMethod("tickPressureReset");
            tick.setAccessible(true);

            if (!check(helper, !BrassDiverCommonConfig.enableWallGas(),
                    "Wall gas must be opt-in by default", null)) {
                return;
            }
            for (int i = 0; i <= BrassDiverEntity.PRESSURE_RESET_BLOCKED_TICKS; i++) {
                tickPressure(tick, diver, player);
            }
            if (!check(helper, !diver.isPressureVenting() && player.getHealth() == initialHealth
                            && !player.hasEffect(MobEffects.DARKNESS),
                    "Disabled wall gas crossed an intact solid wall", diver)) {
                return;
            }

            // Exercise the enabled payload without writing the live TOML: the
            // production gate above is what makes this method opt-in.
            Method start = BrassDiverEntity.class.getDeclaredMethod("startPressureVent");
            start.setAccessible(true);
            start.invoke(diver);
            MobEffectInstance darkness = player.getEffect(MobEffects.DARKNESS);
            String state = "vent=" + diver.isPressureVenting() + ", health=" + player.getHealth()
                    + ", darkness=" + (darkness == null ? "null" : darkness.getDuration())
                    + ", confusion=" + player.hasEffect(MobEffects.CONFUSION);
            if (!check(helper, diver.isPressureVenting() && player.getHealth() == initialHealth
                            && darkness != null && darkness.getDuration() == 60
                            && !player.hasEffect(MobEffects.CONFUSION),
                    "Wall-gas payload was not smoke/Darkness-only for three seconds: " + state, player)) {
                return;
            }
            Method affect = BrassDiverEntity.class.getDeclaredMethod("affectPressureVentPlayers", boolean.class);
            affect.setAccessible(true);
            for (int i = 0; i < BrassDiverEntity.PRESSURE_VENT_DAMAGE_INTERVAL_TICKS; i++) {
                affect.invoke(diver, true);
            }
            if (!check(helper, player.getHealth() == initialHealth && !player.hasEffect(MobEffects.CONFUSION),
                    "Wall gas dealt suffocation damage or confusion", player)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise pressure reset: " + exception, diver);
            return;
        } finally {
            diver.discard();
            if (!player.isRemoved()) {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            level.getServer().setDifficulty(previousDifficulty, false);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zTunnelBatch", timeoutTicks = 60)
    public static void tunnelGrabHoldsFor20TicksThenThrows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Difficulty previousDifficulty = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.NORMAL, false);
        prepareTunnel(helper);
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        BlockPos diverWorld = helper.absolutePos(DIVER_POS);
        diver.setPos(diverWorld.getX() + 0.5D, diverWorld.getY(), diverWorld.getZ() + 0.5D);
        diver.setYRot(0.0F);
        diver.setXRot(0.0F);
        BlockPos playerWorld = helper.absolutePos(new BlockPos(15, 2, 20));
        ServerPlayer player = spawnServerPlayer(helper, playerWorld);
        player.setPos(playerWorld.getX() + 2.5D, playerWorld.getY(), playerWorld.getZ() + 0.5D);
        player.getAbilities().invulnerable = false;
        player.setHealth(20.0F);
        Object goal = null;
        try {
            diver.setTarget(player);
            // A three-block-high opening also blocks the diver's 3.85-block
            // box at y+3; it must not require the old exact two-block ceiling.
            for (int z = 20; z <= 22; z++) {
                helper.setBlock(new BlockPos(17, 4, z), Blocks.AIR);
                helper.setBlock(new BlockPos(17, 5, z), Blocks.STONE);
            }
            boolean threeBlockCeiling = diver.canTunnelGrab(player);
            for (int z = 20; z <= 22; z++) {
                helper.setBlock(new BlockPos(17, 4, z), Blocks.STONE);
                helper.setBlock(new BlockPos(17, 5, z), Blocks.AIR);
            }
            if (!check(helper, threeBlockCeiling,
                    "A low y+3 ceiling was not recognized as a tunnel grab opening", diver)) {
                return;
            }
            BlockPos rayBlock = new BlockPos(17, 3, 19);
            helper.setBlock(rayBlock, Blocks.STONE);
            boolean blockedChestRay = diver.canTunnelGrab(player);
            helper.setBlock(rayBlock, Blocks.AIR);
            if (!check(helper, !blockedChestRay,
                    "Tunnel grab ignored a solid block on its chest-to-chest ray", diver)
                    || !check(helper, diver.canTunnelGrab(player),
                    "A confined two-block tunnel with chest access was not recognized", diver)) {
                return;
            }
            Vec3 originalPlayerPos = player.position();
            player.setPos(originalPlayerPos.x, originalPlayerPos.y, originalPlayerPos.z + 1.0D);
            Method chooseAttack = BrassDiverEntity.class.getDeclaredMethod("chooseAttack", double.class);
            chooseAttack.setAccessible(true);
            Object selected = chooseAttack.invoke(diver, diver.distanceTo(player));
            boolean extendedRange = diver.canTunnelGrab(player);
            player.setPos(originalPlayerPos.x, originalPlayerPos.y, originalPlayerPos.z);
            if (!check(helper, extendedRange && selected == BrassDiverEntity.AttackType.TUNNEL_GRAB
                            && BrassDiverEntity.TUNNEL_GRAB_MAX_RANGE == 4.5D,
                    "Tunnel grab did not take first priority at the extended 4.5-block range", diver)) {
                return;
            }
            Class<?> goalClass = Class.forName(BrassDiverEntity.class.getName() + "$DiverTunnelGrabGoal");
            Constructor<?> constructor = goalClass.getDeclaredConstructor(BrassDiverEntity.class);
            constructor.setAccessible(true);
            goal = constructor.newInstance(diver);
            Method canUse = goalClass.getDeclaredMethod("canUse");
            Method canContinue = goalClass.getDeclaredMethod("canContinueToUse");
            Method start = goalClass.getDeclaredMethod("start");
            Method tick = goalClass.getDeclaredMethod("tick");
            Method stop = goalClass.getDeclaredMethod("stop");
            canUse.setAccessible(true);
            canContinue.setAccessible(true);
            start.setAccessible(true);
            tick.setAccessible(true);
            stop.setAccessible(true);
            if (!check(helper, (Boolean) canUse.invoke(goal), "Tunnel grab goal refused a valid target", diver)) {
                return;
            }
            start.invoke(goal);
            if (!check(helper, diver.getAttackType() == BrassDiverEntity.AttackType.TUNNEL_GRAB
                            && diver.getGrabbedTargetId() == player.getId(),
                    "Tunnel grab did not synchronize its attack and player ID", diver)) {
                return;
            }
            for (int i = 1; i < BrassDiverEntity.TUNNEL_GRAB_HIT_TICK; i++) {
                tick.invoke(goal);
            }
            float healthBeforeHold = player.getHealth();
            for (int i = BrassDiverEntity.TUNNEL_GRAB_HIT_TICK;
                 i < BrassDiverEntity.TUNNEL_GRAB_THROW_TICK; i++) {
                tick.invoke(goal);
            }
            Vec3 heldCenter = player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
            double holdDistance = heldCenter.distanceTo(diver.getEyePosition());
            if (!check(helper, diver.getAttackTick() == BrassDiverEntity.TUNNEL_GRAB_THROW_TICK - 1
                            && diver.getGrabbedTargetId() == player.getId()
                            && player.getHealth() == healthBeforeHold
                            && Math.abs(holdDistance - BrassDiverEntity.TUNNEL_GRAB_HOLD_DISTANCE) < 0.15D
                            && player.hurtMarked && (Boolean) canContinue.invoke(goal),
                    "Tunnel grab did not hold the player smoothly for exactly 20 ticks", player)) {
                return;
            }

            float healthBeforeThrow = player.getHealth();
            tick.invoke(goal);
            float throwDamage = healthBeforeThrow - player.getHealth();
            Vec3 throwMotion = player.getDeltaMovement();
            String throwState = "tick=" + diver.getAttackTick() + ", damage=" + throwDamage
                    + ", motion=" + throwMotion + ", hurtMarked=" + player.hurtMarked
                    + ", grabbedId=" + diver.getGrabbedTargetId();
            if (!check(helper, diver.getAttackTick() == BrassDiverEntity.TUNNEL_GRAB_THROW_TICK
                            && BrassDiverEntity.TUNNEL_GRAB_DAMAGE == 8.0F
                            && throwDamage > 0.0F && throwDamage <= 8.01F
                            && throwMotion.z < -0.35D && throwMotion.y >= 0.55D
                            && player.hurtMarked && diver.getGrabbedTargetId() == -1,
                    "Tunnel grab throw did not apply damage and out-of-cover knockback: " + throwState,
                    player)) {
                return;
            }
            for (int i = BrassDiverEntity.TUNNEL_GRAB_THROW_TICK + 1;
                 i <= BrassDiverEntity.TUNNEL_GRAB_DURATION_TICKS; i++) {
                tick.invoke(goal);
            }
            stop.invoke(goal);
            goal = null;
            if (!check(helper, diver.getAttackRecoveryTick() >= 0 && diver.getGrabbedTargetId() == -1
                            && (Integer) getField(diver, "globalCooldown")
                            == BrassDiverEntity.TUNNEL_GRAB_COOLDOWN_TICKS
                            && BrassDiverEntity.TUNNEL_GRAB_COOLDOWN_TICKS == 45,
                    "Tunnel grab did not finish with its 45-tick cooldown and release its target", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise tunnel grab: " + exception, diver);
            return;
        } finally {
            if (goal != null) {
                try {
                    Method stop = goal.getClass().getDeclaredMethod("stop");
                    stop.setAccessible(true);
                    stop.invoke(goal);
                } catch (ReflectiveOperationException ignored) {
                    // The original test failure is more useful than cleanup reflection noise.
                }
            }
            diver.discard();
            if (!player.isRemoved()) {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            level.getServer().setDifficulty(previousDifficulty, false);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zTunnelBatch", timeoutTicks = 60)
    public static void tunnelGrabRevalidatesBeforeImpact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Difficulty previousDifficulty = level.getDifficulty();
        level.getServer().setDifficulty(Difficulty.NORMAL, false);
        prepareTunnel(helper);
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        BlockPos diverWorld = helper.absolutePos(DIVER_POS);
        diver.setPos(diverWorld.getX() + 0.5D, diverWorld.getY(), diverWorld.getZ() + 0.5D);
        diver.setYRot(0.0F);
        diver.setXRot(0.0F);
        ServerPlayer player = spawnServerPlayer(helper, helper.absolutePos(new BlockPos(15, 2, 20)));
        Object goal = null;
        try {
            diver.setTarget(player);
            Class<?> goalClass = Class.forName(BrassDiverEntity.class.getName() + "$DiverTunnelGrabGoal");
            Constructor<?> constructor = goalClass.getDeclaredConstructor(BrassDiverEntity.class);
            constructor.setAccessible(true);
            goal = constructor.newInstance(diver);
            Method canUse = goalClass.getDeclaredMethod("canUse");
            Method canContinue = goalClass.getDeclaredMethod("canContinueToUse");
            Method start = goalClass.getDeclaredMethod("start");
            Method tick = goalClass.getDeclaredMethod("tick");
            Method stop = goalClass.getDeclaredMethod("stop");
            canUse.setAccessible(true);
            canContinue.setAccessible(true);
            start.setAccessible(true);
            tick.setAccessible(true);
            stop.setAccessible(true);
            if (!check(helper, (Boolean) canUse.invoke(goal), "Tunnel revalidation test lost its valid setup", diver)) {
                return;
            }
            start.invoke(goal);
            for (int i = 0; i < 5; i++) {
                tick.invoke(goal);
            }
            if (!check(helper, (Boolean) canContinue.invoke(goal),
                    "A valid pre-impact tunnel grab was canceled early", diver)) {
                return;
            }

            // Keep the player alive and targeted, but remove the opening's
            // clearance. The goal must revalidate before the hand closes.
            helper.setBlock(new BlockPos(17, 3, 20), Blocks.STONE);
            if (!check(helper, !(Boolean) canContinue.invoke(goal),
                    "Tunnel grab continued after its pre-impact opening was blocked", diver)) {
                return;
            }
            stop.invoke(goal);
            goal = null;
            if (!check(helper, diver.getGrabbedTargetId() == -1 && diver.getAttackRecoveryTick() >= 0,
                    "Interrupted tunnel grab did not release and enter recovery", diver)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise pre-impact tunnel revalidation: " + exception, diver);
            return;
        } finally {
            if (goal != null) {
                try {
                    Method stop = goal.getClass().getDeclaredMethod("stop");
                    stop.setAccessible(true);
                    stop.invoke(goal);
                } catch (ReflectiveOperationException ignored) {
                    // Preserve the original test failure.
                }
            }
            diver.discard();
            if (!player.isRemoved()) {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            level.getServer().setDifficulty(previousDifficulty, false);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void combatGoalUsesCrush(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawn(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 19));
        float before = target.getHealth();
        AtomicBoolean sawCrush = new AtomicBoolean();
        try {
            setInt(diver, "globalCooldown", 0);
            setInt(diver, "crushCooldown", 0);
            setInt(diver, "harpoonCooldown", 10000);
            setInt(diver, "burstCooldown", 10000);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not configure combat cooldowns: " + exception, diver);
            return;
        }
        diver.setTarget(target);
        helper.onEachTick(() -> {
            if (diver.getAttackType() == BrassDiverEntity.AttackType.CRUSH) {
                sawCrush.set(true);
            }
        });
        helper.succeedWhen(() -> {
            if (!sawCrush.get()) {
                helper.fail("The combat goal never started CRUSH", diver);
            }
            if (target.getHealth() >= before) {
                helper.fail("The combat goal did not land CRUSH", target);
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "zCorruptedBatch", timeoutTicks = 60)
    public static void corruptedVariantBoundariesAndRegistry(GameTestHelper helper) {
        BrassDiverEntity ordinary = BrassDiverDirectorSpawner.createDiver(helper.getLevel(), 0.0F);
        BrassDiverEntity corrupted = BrassDiverDirectorSpawner.createDiver(helper.getLevel(), 1.0F);
        try {
            if (!check(helper, ordinary.getClass() == BrassDiverEntity.class,
                    "A zero roll must retain the ordinary forced-spawn variant", ordinary)
                    || !check(helper, corrupted instanceof CorruptedBrassDiverEntity,
                            "A maximum roll must create the Corrupted variant", corrupted)
                    || !check(helper, corrupted.getType() == ModEntities.BROKEN_SPEAR.get(),
                            "Broken Spear has the wrong entity type", corrupted)
                    || !check(helper, !BrassDiverDirectorSpawner.isCorruptedVariantRoll(0.0F)
                            && !BrassDiverDirectorSpawner.isCorruptedVariantRoll(0.849999F)
                            && BrassDiverDirectorSpawner.isCorruptedVariantRoll(0.85F)
                            && BrassDiverDirectorSpawner.isCorruptedVariantRoll(1.0F),
                            "The variant roll is not the upper 15% boundary", null)
                    || !check(helper, ModItems.BROKEN_SPEAR_SPAWN_EGG.get() != null
                            && ModItems.BROKEN_SPOOL.get() != null,
                            "Broken Spear egg or spool is not registered", null)) {
                return;
            }
        } finally {
            ordinary.discard();
            corrupted.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zCorruptedBatch", timeoutTicks = 60)
    public static void corruptedChainShockAndSharpImpulse(GameTestHelper helper) {
        CorruptedBrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 7));
        try {
            // Match HarpoonEntity's real sequence: physical damage first,
            // then attachChain's effects-only discharge.
            target.hurt(DamageSource.mobAttack(diver), diver.getHarpoonDamage());
            float beforeAttach = target.getHealth();
            target.setDeltaMovement(Vec3.ZERO);
            if (!check(helper, diver.attachChain(target), "Could not attach the corrupted chain", diver)
                    || !check(helper, Float.compare(target.getHealth(), beforeAttach) == 0,
                            "Chain attachment applied separate shock damage", target)
                    || !check(helper, vecClose(target.getDeltaMovement(), Vec3.ZERO),
                            "Chain attachment applied shock knockback", target)
                    || !check(helper, target.getRemainingFireTicks()
                                    == CorruptedBrassDiverEntity.CHAIN_SHOCK_FIRE_SECONDS * 20,
                            "Chain attachment did not ignite the target for two seconds", target)) {
                return;
            }
            Method pull = CorruptedBrassDiverEntity.class.getDeclaredMethod(
                    "applyChainPull", LivingEntity.class, Vec3.class);
            pull.setAccessible(true);
            pull.invoke(diver, target, new Vec3(3.0D, 0.0D, 4.0D));
            Vec3 motion = target.getDeltaMovement();
            if (!check(helper, Math.abs(motion.x - 0.81D) < 1.0E-6D
                            && Math.abs(motion.y - CorruptedBrassDiverEntity.CHAIN_IMPULSE_Y_CAP) < 1.0E-6D
                            && Math.abs(motion.z - 1.08D) < 1.0E-6D,
                    "Corrupted chain impulse is not 1.35/0.35/1.35: " + motion, target)) {
                return;
            }
            // A repeated pull may retain the capped lift, but may not add a
            // second upward impulse on top of it.
            pull.invoke(diver, target, new Vec3(3.0D, 0.0D, 4.0D));
            Vec3 repeated = target.getDeltaMovement();
            if (!check(helper, Math.abs(repeated.y - CorruptedBrassDiverEntity.CHAIN_IMPULSE_Y_CAP) < 1.0E-6D
                            && Math.abs(repeated.x - 0.81D) < 1.0E-6D
                            && Math.abs(repeated.z - 1.08D) < 1.0E-6D,
                    "Repeated corrupted pull added vertical impulse: " + repeated, target)) {
                return;
            }
            // Even an externally supplied, already excessive Y is clamped.
            target.setDeltaMovement(new Vec3(0.0D, 4.0D, 0.0D));
            pull.invoke(diver, target, new Vec3(3.0D, 0.0D, 4.0D));
            if (!check(helper, Math.abs(target.getDeltaMovement().y
                            - CorruptedBrassDiverEntity.CHAIN_IMPULSE_Y_CAP) < 1.0E-6D,
                    "Corrupted pull did not clamp incoming Y", target)) {
                return;
            }
            float beforeRelease = target.getHealth();
            Vec3 beforeReleaseMotion = new Vec3(0.25D, 0.10D, -0.25D);
            target.setDeltaMovement(beforeReleaseMotion);
            Method release = BrassDiverEntity.class.getDeclaredMethod("releaseChain", boolean.class);
            release.setAccessible(true);
            release.invoke(diver, true);
            if (!check(helper, !diver.isChaining(), "Corrupted chain did not release", diver)
                    || !check(helper, Float.compare(target.getHealth(), beforeRelease) == 0,
                            "Chain rupture applied separate shock damage", target)
                    || !check(helper, vecClose(target.getDeltaMovement(), beforeReleaseMotion),
                            "Chain rupture applied shock knockback", target)
                    || !check(helper, target.getRemainingFireTicks() > 0,
                            "Chain rupture did not refresh fire", target)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise corrupted chain hooks: " + exception, diver);
            return;
        } finally {
            diver.discard();
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zCorruptedBatch", timeoutTicks = 80)
    public static void corruptedOverpressureSlamTimeline(GameTestHelper helper) {
        CorruptedBrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 9));
        try {
            Method begin = BrassDiverEntity.class.getDeclaredMethod(
                    "beginAttack", BrassDiverEntity.AttackType.class);
            Method perform = BrassDiverEntity.class.getDeclaredMethod(
                    "performAttack", BrassDiverEntity.AttackType.class, LivingEntity.class);
            begin.setAccessible(true);
            perform.setAccessible(true);
            begin.invoke(diver, BrassDiverEntity.AttackType.OVERPRESSURE_SLAM);
            if (!check(helper, diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.WINDUP,
                    "Overpressure Slam did not start with windup", diver)) {
                return;
            }
            float before = target.getHealth();
            perform.invoke(diver, BrassDiverEntity.AttackType.OVERPRESSURE_SLAM, target);
            if (!check(helper, diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.DASH,
                    "Windup did not transition to dash", diver)) {
                return;
            }
            for (int i = 0; i < CorruptedBrassDiverEntity.SLAM_MAX_DASH_TICKS
                    && diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.DASH; i++) {
                diver.aiStep();
            }
            MobEffectInstance blindness = target.getEffect(MobEffects.BLINDNESS);
            if (!check(helper, diver.getSlamPhase() == CorruptedBrassDiverEntity.SlamPhase.SLAM,
                    "Dash did not reach its slam impact within ten ticks", diver)
                    || !check(helper, target.getHealth() < before,
                            "Overpressure Slam did not damage its target", target)
                    || !check(helper, blindness != null && blindness.getDuration() > 0
                            && blindness.getDuration() <= CorruptedBrassDiverEntity.SLAM_BLINDNESS_TICKS,
                            "Overpressure Slam did not apply three seconds of Blindness", target)
                    || !check(helper, Math.abs(target.getDeltaMovement().y
                            - CorruptedBrassDiverEntity.SLAM_LIFT) < 1.0E-6D,
                            "Overpressure Slam did not launch its target at 0.45", target)) {
                return;
            }
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise Overpressure Slam: " + exception, diver);
            return;
        } finally {
            diver.discard();
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zCorruptedBatch", timeoutTicks = 60)
    public static void corruptedLightFollowsAndCleansUp(GameTestHelper helper) {
        CorruptedBrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        ServerLevel level = helper.getLevel();
        try {
            diver.setXRot(0.0F);
            diver.setYRot(0.0F);
            diver.tick();
            BlockPos first = diver.getCorruptedLightPos();
            if (!check(helper, first != null && level.getBlockState(first).is(Blocks.LIGHT),
                    "Corrupted tick did not place its light block", diver)) {
                return;
            }
            int lightLevel = level.getBlockState(first).getValue(LightBlock.LEVEL);
            if (!check(helper, lightLevel >= 7 && lightLevel <= 9,
                    "Corrupted light level is outside 7–9: " + lightLevel, diver)) {
                return;
            }
            diver.setPos(diver.getX() + 2.0D, diver.getY(), diver.getZ());
            diver.tick();
            BlockPos second = diver.getCorruptedLightPos();
            if (!check(helper, second != null && !first.equals(second)
                            && !level.getBlockState(first).is(Blocks.LIGHT)
                            && level.getBlockState(second).is(Blocks.LIGHT),
                    "Moving Corrupted did not move and clean its light", diver)) {
                return;
            }
            diver.discard();
            if (!check(helper, level.getBlockState(second).isAir(),
                    "Removing Corrupted left its light block behind", diver)) {
                return;
            }
        } finally {
            diver.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zCorruptedBatch", timeoutTicks = 60)
    public static void corruptedSpoolDropsWithoutPlayer(GameTestHelper helper) {
        CorruptedBrassDiverEntity diver = helper.spawnWithNoFreeWill(
                ModEntities.BROKEN_SPEAR.get(), DIVER_POS);
        try {
            ResourceLocation lootId = new ResourceLocation(BrassDiverMod.MOD_ID, "entities/broken_spear");
            LootTable table = helper.getLevel().getServer().getLootTables().get(lootId);
            if (!check(helper, lootId.equals(diver.getLootTable()) && table != LootTable.EMPTY,
                    "Broken Spear loot table is not linked and loaded", diver)) {
                return;
            }
            List<ItemStack> drops = table.getRandomItems(lootContext(helper, diver,
                    DamageSource.GENERIC, null));
            if (!check(helper, count(drops, ModItems.BROKEN_SPOOL.get()) == 1,
                    "Broken Spear must drop exactly one spool without a player kill", diver)) {
                return;
            }
        } finally {
            diver.discard();
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzPlayerHarpoon01Batch", timeoutTicks = 60)
    public static void harpoonGunRegistryShotAndCooldown(GameTestHelper helper) {
        clearHarpoonTestEntities(helper);
        Item item = ModItems.HARPOON_GUN.get();
        ItemStack stack = new ItemStack(item);
        Player player = helper.makeMockPlayer();
        BlockPos pos = helper.absolutePos(DIVER_POS);
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        player.setXRot(0.0F);
        player.setYRot(0.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        try {
            if (!check(helper, item instanceof HarpoonGunItem
                            && stack.getMaxDamage() == 250 && stack.getMaxStackSize() == 1
                            && HarpoonGunItem.COOLDOWN_TICKS == 40
                            && PlayerHarpoonEntity.DAMAGE == 8.0F,
                    "Harpoon gun registry, durability, stack size, cooldown or damage is wrong", null)
                    || !check(helper, ModEntities.PLAYER_HARPOON.get() != null,
                            "Player harpoon entity is not registered", null)) {
                return;
            }

            item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            List<PlayerHarpoonEntity> hooks = harpoonsOwnedBy(helper.getLevel(), player);
            if (!check(helper, hooks.size() == 1
                            && hooks.get(0).getState() == PlayerHarpoonEntity.HarpoonState.FLYING
                            && player.getCooldowns().isOnCooldown(item),
                    "Right click did not spawn one flying harpoon and start its cooldown", player)) {
                return;
            }

            item.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            if (!check(helper, harpoonsOwnedBy(helper.getLevel(), player).size() == 1,
                    "The 40-tick cooldown allowed an immediate second shot", player)) {
                return;
            }
        } finally {
            for (PlayerHarpoonEntity hook : harpoonsOwnedBy(helper.getLevel(), player)) {
                hook.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "zzPlayerHarpoon02Batch", timeoutTicks = 80)
    public static void harpoonGunDamagesAndPullsEntity(GameTestHelper helper) {
        clearHarpoonTestEntities(helper);
        Player player = helper.makeMockPlayer();
        BlockPos pos = helper.absolutePos(DIVER_POS);
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        player.setXRot(0.0F);
        player.setYRot(0.0F);
        ItemStack stack = new ItemStack(ModItems.HARPOON_GUN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        IronGolem target = target(helper, new BlockPos(17, 2, 21));
        float before = target.getHealth();
        AtomicBoolean attached = new AtomicBoolean();
        AtomicBoolean pulled = new AtomicBoolean();
        helper.onEachTick(() -> {
            for (PlayerHarpoonEntity hook : harpoonsOwnedBy(helper.getLevel(), player)) {
                if (hook.getState() == PlayerHarpoonEntity.HarpoonState.ENTITY
                        && hook.getAttachedTarget() == target) {
                    attached.set(true);
                    Vec3 motion = target.getDeltaMovement();
                    if (Math.hypot(motion.x, motion.z) > 0.40D && target.hurtMarked) {
                        pulled.set(true);
                    }
                }
            }
        });

        ModItems.HARPOON_GUN.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.runAtTickTime(18, () -> {
            try {
                float damage = before - target.getHealth();
                if (!check(helper, attached.get(),
                        "The player harpoon did not attach to the real entity hit", target)
                        || !check(helper, pulled.get(),
                                "The entity hit did not apply a strong synchronized pull", target)
                        || !check(helper, damage > 0.0F && damage <= PlayerHarpoonEntity.DAMAGE + 0.01F,
                                "Player harpoon damage was outside the 8.0F physical hit: " + damage, target)
                        || !check(helper, target.isAlive(), "The 8.0F test hit killed the healthy target", target)) {
                    return;
                }
                helper.succeed();
            } finally {
                for (PlayerHarpoonEntity hook : harpoonsOwnedBy(helper.getLevel(), player)) {
                    hook.discard();
                }
                target.discard();
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "zzPlayerHarpoon03Batch", timeoutTicks = 80)
    public static void harpoonGunGrapplesSolidBlock(GameTestHelper helper) {
        clearHarpoonTestEntities(helper);
        Player player = helper.makeMockPlayer();
        BlockPos pos = helper.absolutePos(DIVER_POS);
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        player.setXRot(0.0F);
        player.setYRot(0.0F);
        double startZ = player.getZ();
        ItemStack stack = new ItemStack(ModItems.HARPOON_GUN.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Map<BlockPos, BlockState> originalBlocks = new HashMap<>();
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 5; y++) {
                BlockPos wall = helper.absolutePos(new BlockPos(x, y, 21));
                setWorldBlock(helper.getLevel(), wall, Blocks.STONE.defaultBlockState(), originalBlocks);
            }
        }

        AtomicBoolean blockAttached = new AtomicBoolean();
        AtomicBoolean pulled = new AtomicBoolean();
        helper.onEachTick(() -> {
            for (PlayerHarpoonEntity hook : harpoonsOwnedBy(helper.getLevel(), player)) {
                if (hook.getState() == PlayerHarpoonEntity.HarpoonState.BLOCK) {
                    blockAttached.set(true);
                    Vec3 motion = player.getDeltaMovement();
                    if (motion.z > 0.35D && player.hurtMarked) {
                        pulled.set(true);
                    }
                    // The mock player is not in the level's player list, so
                    // apply its synced velocity here to exercise release range.
                    player.setPos(player.getX() + motion.x, player.getY() + motion.y,
                            player.getZ() + motion.z);
                }
            }
        });

        ModItems.HARPOON_GUN.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.runAtTickTime(14, () -> {
            try {
                if (!check(helper, blockAttached.get(),
                        "The player harpoon did not latch onto the solid wall", player)
                        || !check(helper, pulled.get(),
                                "The block anchor did not pull the player toward the wall", player)
                        || !check(helper, player.getZ() > startZ + 0.35D,
                                "The grappled player did not move toward the impact point", player)) {
                    return;
                }
                helper.succeed();
            } finally {
                for (PlayerHarpoonEntity hook : harpoonsOwnedBy(helper.getLevel(), player)) {
                    hook.discard();
                }
                player.setDeltaMovement(Vec3.ZERO);
                for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
                    helper.getLevel().setBlock(entry.getKey(), entry.getValue(), 3);
                }
            }
        });
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingTankStorageAndMenu(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        ItemStack chest = new ItemStack(ModItems.DIVING_CHESTPLATE.get());
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        DivingTankMenu menu = new DivingTankMenu(1, player.getInventory(), chest);
        ItemStack looseTank = new ItemStack(ModItems.AIR_TANK.get());
        DivingArmorData.setAir(looseTank, 300);
        player.getInventory().setItem(9, looseTank);

        ItemStack moved = menu.quickMoveStack(player, DivingTankMenu.PLAYER_SLOT_START);
        int installedAir = DivingArmorData.getAir(DivingArmorData.getTank(chest, 0));
        ItemStack removed = menu.quickMoveStack(player, 0);
        if (!check(helper, !moved.isEmpty() && installedAir == 300,
                "Shift-click did not install a tank in the first chest slot", player)
                || !check(helper, !removed.isEmpty() && DivingArmorData.getTank(chest, 0).isEmpty(),
                        "Shift-click did not remove the installed tank", player)) {
            return;
        }
        player.getInventory().setItem(9, new ItemStack(Items.COPPER_INGOT));
        if (!check(helper, menu.quickMoveStack(player, DivingTankMenu.PLAYER_SLOT_START).isEmpty()
                        && DivingArmorData.getTank(chest, 0).isEmpty(),
                "The tank menu accepted a non-tank item", player)) {
            return;
        }

        ItemStack full = new ItemStack(ModItems.AIR_TANK.get());
        ItemStack partial = new ItemStack(ModItems.AIR_TANK.get());
        DivingArmorData.setAir(full, DivingArmorData.TANK_CAPACITY_TICKS + 50);
        DivingArmorData.setAir(partial, 600);
        DivingArmorData.setTank(chest, 0, full);
        DivingArmorData.setTank(chest, 1, partial);
        if (!check(helper, DivingArmorData.getAir(full) == 1200
                        && DivingArmorData.getTotalAir(chest) == 1800,
                "Tank charge was not clamped or both slots were not read", player)
                || !check(helper, DivingArmorData.consumeAir(chest, 1300) == 1300
                        && DivingArmorData.getAir(DivingArmorData.getTank(chest, 0)) == 0
                        && DivingArmorData.getAir(DivingArmorData.getTank(chest, 1)) == 500,
                        "Air did not consume from slot 0 and then slot 1", player)
                || !check(helper, DivingArmorData.consumeAir(chest, 501) == 500
                        && DivingArmorData.getTotalAir(chest) == 0
                        && DivingArmorData.consumeAir(chest, 1) == 0,
                        "An empty tank created air or allowed over-consumption", player)) {
            return;
        }
        DivingArmorData.setTank(chest, 0, ItemStack.EMPTY);
        DivingArmorData.setTank(chest, 1, ItemStack.EMPTY);
        DivingArmorData.setTank(chest, 0, new ItemStack(Items.COPPER_INGOT));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.DIVING_HELMET.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.DIVING_LEGGINGS.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.DIVING_BOOTS.get()));
        int fourPieces = DivingArmorData.countEquippedPieces(player);
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        if (!check(helper, DivingArmorData.getTank(chest, 0).isEmpty(),
                "Direct NBT writes bypassed the tank item validation", player)
                || !check(helper, fourPieces == 4 && DivingArmorData.countEquippedPieces(player) == 3,
                        "Sinking piece count did not follow equipped armor", player)
                || !check(helper, menu.stillValid(player),
                        "The tank menu rejected its equipped chestplate", player)) {
            return;
        }
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        if (!check(helper, !menu.stillValid(player),
                "The tank menu stayed open after its chestplate was removed", player)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingSinkingAndTankRefill(GameTestHelper helper) {
        Player player = helper.makeMockPlayer();
        player.getAbilities().instabuild = false;
        ItemStack tank = new ItemStack(ModItems.AIR_TANK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, tank);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WATER_BUCKET));
        ModItems.AIR_TANK.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (!check(helper, DivingArmorData.getAir(tank) == DivingArmorData.TANK_CAPACITY_TICKS
                        && player.getItemInHand(InteractionHand.OFF_HAND).is(Items.BUCKET),
                "A water bucket did not refill the tank and return an empty bucket", player)) {
            return;
        }
        DivingArmorData.setAir(tank, 0);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WATER_BUCKET));
        ModItems.AIR_TANK.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WATER_BUCKET));
        ModItems.AIR_TANK.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        if (!check(helper, DivingArmorData.getAir(tank) == 1200
                        && player.getItemInHand(InteractionHand.OFF_HAND).is(Items.WATER_BUCKET),
                "Refilling a full tank consumed an extra water bucket", player)
                || !check(helper, DivingArmorService.nextSinkingY(0.0D, 0) == 0.0D
                        && Math.abs(DivingArmorService.nextSinkingY(0.0D, 1)
                        - -DivingArmorService.SINK_PER_PIECE) < 1.0E-9D
                        && Math.abs(DivingArmorService.nextSinkingY(0.0D, 4)
                        - -4.0D * DivingArmorService.SINK_PER_PIECE) < 1.0E-9D
                        && DivingArmorService.nextSinkingY(-0.31D, 4)
                        == -DivingArmorService.MAX_SINK_SPEED,
                        "Sinking did not scale per piece or respect its speed cap", player)) {
            return;
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingTankAirPreservesVanillaSupply(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = null;
        Map<BlockPos, BlockState> originalBlocks = new HashMap<>();
        try {
            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
            player = spawnServerPlayer(helper, base);
            player.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    setWorldBlock(level, base.offset(x, 1, z),
                            Blocks.WATER.defaultBlockState(), originalBlocks);
                }
            }
            ItemStack chest = new ItemStack(ModItems.DIVING_CHESTPLATE.get());
            ItemStack tank = new ItemStack(ModItems.AIR_TANK.get());
            DivingArmorData.setAir(tank, DivingArmorData.TANK_CAPACITY_TICKS);
            DivingArmorData.setTank(chest, 0, tank);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            player.setAirSupply(250);
            if (!check(helper, DivingArmorService.needsTankAir(player),
                    "The submerged survival player did not qualify for tank air", player)) {
                return;
            }
            DivingArmorService.beforeLivingTick(player);
            int compensatedAir = player.getAirSupply();
            player.setAirSupply(compensatedAir - 1); // Ordinary vanilla decrease.
            DivingArmorService.afterPlayerTick(player);
            if (!check(helper, player.getAirSupply() == 250
                            && DivingArmorData.getTotalAir(chest) == 1199,
                    "A normal vanilla air tick was not compensated exactly once", player)) {
                return;
            }
            DivingArmorService.beforeLivingTick(player);
            DivingArmorService.afterPlayerTick(player); // Respiration/no-decrease branch.
            if (!check(helper, player.getAirSupply() == 250
                            && DivingArmorData.getTotalAir(chest) == 1198,
                    "A no-decrease tick refilled air or consumed the wrong charge", player)) {
                return;
            }
            DivingArmorData.consumeAir(chest, DivingArmorData.TANK_CAPACITY_TICKS);
            player.setAirSupply(240);
            DivingArmorService.beforeLivingTick(player);
            DivingArmorService.afterPlayerTick(player);
            if (!check(helper, player.getAirSupply() == 240
                            && DivingArmorData.getTotalAir(chest) == 0,
                    "An empty tank altered the vanilla air supply", player)) {
                return;
            }
        } finally {
            if (player != null) {
                DivingArmorService.clearPlayer(player);
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingRecipesAreLoaded(GameTestHelper helper) {
        Map<ResourceLocation, Item> recipes = new HashMap<>();
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "air_tank"), ModItems.AIR_TANK.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "helmet_spotlight"),
                ModItems.HELMET_SPOTLIGHT.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "diving_helmet"),
                ModItems.DIVING_HELMET.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "diving_chestplate"),
                ModItems.DIVING_CHESTPLATE.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "diving_leggings"),
                ModItems.DIVING_LEGGINGS.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "diving_boots"),
                ModItems.DIVING_BOOTS.get());
        for (Map.Entry<ResourceLocation, Item> entry : recipes.entrySet()) {
            var recipe = helper.getLevel().getServer().getRecipeManager().byKey(entry.getKey()).orElse(null);
            if (!check(helper, recipe != null && recipe.getResultItem().is(entry.getValue()),
                    "Diving recipe was not loaded or has the wrong result: " + entry.getKey(), null)) {
                return;
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingSpotlightPlacesAndRestoresLight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = null;
        Map<BlockPos, BlockState> originalBlocks = new HashMap<>();
        try {
            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
            player = spawnServerPlayer(helper, base);
            player.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
            player.setYRot(0.0F);
            player.setXRot(0.0F);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 13; z++) {
                    setWorldBlock(level, base.offset(x, 1, z), Blocks.WATER.defaultBlockState(), originalBlocks);
                }
            }
            ItemStack helmet = new ItemStack(ModItems.DIVING_HELMET.get());
            player.setItemSlot(EquipmentSlot.HEAD, helmet);
            Map<BlockPos, Integer> beam = DivingSpotlight.computeBeam(level,
                    player.getEyePosition(), player.getViewVector(1.0F), player);
            if (!check(helper, !beam.isEmpty(), "The spotlight beam had no valid light positions", player)) {
                return;
            }
            BlockPos expected = beam.keySet().iterator().next();
            BlockState original = level.getBlockState(expected);
            DivingSpotlight.toggle(player);
            BlockState lit = level.getBlockState(expected);
            if (!check(helper, DivingArmorData.isSpotlightEnabled(helmet)
                            && expected.equals(DivingSpotlight.getTrackedPosition(player))
                            && lit.is(Blocks.LIGHT) && lit.getValue(LightBlock.WATERLOGGED)
                            && lit.getValue(LightBlock.LEVEL) >= 8,
                    "The enabled helmet did not place a waterlogged directional light", player)) {
                return;
            }
            DivingSpotlight.toggle(player);
            if (!check(helper, !DivingArmorData.isSpotlightEnabled(helmet)
                            && DivingSpotlight.getTrackedPosition(player) == null
                            && level.getBlockState(expected).equals(original),
                    "Disabling the spotlight did not restore the original water block", player)) {
                return;
            }
        } finally {
            if (player != null) {
                DivingSpotlight.clear(player);
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
                level.setBlock(entry.getKey(), entry.getValue(), 3);
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void playerKillLoot(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        ResourceLocation lootId = new ResourceLocation(BrassDiverMod.MOD_ID, "entities/brass_diver");
        if (!check(helper, lootId.equals(diver.getLootTable()), "Entity loot table ID is not linked", diver)) {
            return;
        }
        LootTable table = helper.getLevel().getServer().getLootTables().get(lootId);
        if (!check(helper, table != LootTable.EMPTY, "Brass Diver loot table was not loaded", diver)) {
            return;
        }

        Player player = helper.makeMockPlayer();
        DamageSource playerKill = DamageSource.playerAttack(player);
        List<ItemStack> nonPlayerDrops = table.getRandomItems(lootContext(helper, diver,
                DamageSource.GENERIC, null));
        if (!check(helper, nonPlayerDrops.isEmpty(),
                "killed_by_player loot dropped without a player", diver)) {
            return;
        }
        final int samples = 400;
        int tanks = 0;
        int fullTanks = 0;
        int chargeMask = 0;
        for (int sample = 0; sample < samples; sample++) {
            List<ItemStack> drops = table.getRandomItems(lootContext(helper, diver,
                    playerKill, player, 123456789L + sample));
            if (!check(helper, count(drops, ModItems.HELMET_SPOTLIGHT.get()) == 1,
                    "A player kill did not guarantee exactly one spotlight", diver)) {
                return;
            }
            int tankDrops = count(drops, ModItems.AIR_TANK.get());
            if (!check(helper, tankDrops <= 1, "A player kill dropped duplicate tanks", diver)) {
                return;
            }
            if (sample == 0) {
                int copper = count(drops, Items.COPPER_INGOT);
                int crystals = count(drops, Items.PRISMARINE_CRYSTALS);
                if (!check(helper, copper >= 2 && copper <= 5 && crystals >= 1 && crystals <= 3,
                        "The original copper/prismarine player-kill pools changed", diver)) {
                    return;
                }
            }
            if (tankDrops == 0) {
                continue;
            }
            tanks++;
            for (ItemStack stack : drops) {
                if (!stack.is(ModItems.AIR_TANK.get())) {
                    continue;
                }
                int air = DivingArmorData.getAir(stack);
                if (air == 1200) {
                    fullTanks++;
                    chargeMask |= 1;
                } else if (air == 900) {
                    chargeMask |= 2;
                } else if (air == 600) {
                    chargeMask |= 4;
                } else if (air == 300) {
                    chargeMask |= 8;
                } else {
                    helper.fail("A dropped tank had an unexpected charge: " + air, diver);
                    return;
                }
            }
        }
        double tankChance = tanks / (double) samples;
        double fullShare = tanks == 0 ? 0.0D : fullTanks / (double) tanks;
        if (!check(helper, tankChance >= 0.35D && tankChance <= 0.65D,
                "Tank drop chance strayed from 50%: " + tankChance, diver)
                || !check(helper, fullShare >= 0.15D && fullShare <= 0.35D
                        && chargeMask == 15,
                        "Dropped tanks were not 25% full/75% partial with all charge variants: "
                                + fullShare + ", mask=" + chargeMask, diver)) {
            return;
        }
        helper.succeed();
    }

    private static LootContext lootContext(GameTestHelper helper, BrassDiverEntity diver,
                                           DamageSource source, Player player) {
        return lootContext(helper, diver, source, player, 123456789L);
    }

    private static LootContext lootContext(GameTestHelper helper, BrassDiverEntity diver,
                                           DamageSource source, Player player, long seed) {
        return new LootContext.Builder(helper.getLevel())
                .withOptionalRandomSeed(seed)
                .withParameter(LootContextParams.ORIGIN, diver.position())
                .withParameter(LootContextParams.THIS_ENTITY, diver)
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.KILLER_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, source.getDirectEntity())
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, player)
                .create(LootContextParamSets.ENTITY);
    }

    private static int count(List<ItemStack> stacks, Item item) {
        int count = 0;
        for (ItemStack stack : stacks) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static List<PlayerHarpoonEntity> harpoonsOwnedBy(ServerLevel level, Player player) {
        List<PlayerHarpoonEntity> result = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof PlayerHarpoonEntity
                    && ((PlayerHarpoonEntity) entity).getPlayerOwner() == player) {
                result.add((PlayerHarpoonEntity) entity);
            }
        }
        return result;
    }

    /** Later batches share a level with finished tests, so remove only old local test mobs. */
    private static void clearHarpoonTestEntities(GameTestHelper helper) {
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(DIVER_POS));
        List<Entity> leftovers = new ArrayList<>();
        for (Entity entity : helper.getLevel().getAllEntities()) {
            if ((entity instanceof BrassDiverEntity || entity instanceof IronGolem
                    || entity instanceof HarpoonEntity || entity instanceof PlayerHarpoonEntity)
                    && entity.distanceToSqr(center) < 32.0D * 32.0D) {
                leftovers.add(entity);
            }
        }
        for (Entity entity : leftovers) {
            entity.discard();
        }
    }

    private static List<BrassDiverEntity> livingDivers(ServerLevel level) {
        List<BrassDiverEntity> divers = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof BrassDiverEntity && entity.isAlive()) {
                divers.add((BrassDiverEntity) entity);
            }
        }
        return divers;
    }

    private static void setWorldBlock(ServerLevel level, BlockPos pos, BlockState state,
                                      Map<BlockPos, BlockState> originalBlocks) {
        originalBlocks.putIfAbsent(pos, level.getBlockState(pos));
        level.setBlock(pos, state, 3);
    }

    private static void prepareTunnel(GameTestHelper helper) {
        // Clear the approach, then make a two-block-high tunnel along +Z.
        for (int x = 16; x <= 18; x++) {
            for (int y = 2; y <= 5; y++) {
                for (int z = 18; z <= 22; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        for (int z = 20; z <= 22; z++) {
            helper.setBlock(new BlockPos(17, 1, z), Blocks.STONE);
            helper.setBlock(new BlockPos(17, 4, z), Blocks.STONE);
            for (int y = 2; y <= 3; y++) {
                helper.setBlock(new BlockPos(16, y, z), Blocks.STONE);
                helper.setBlock(new BlockPos(18, y, z), Blocks.STONE);
            }
        }
    }

    private static boolean verifyDoorBashGoal(GameTestHelper helper, boolean noiseOnly) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = noiseOnly ? null : target(helper, new BlockPos(17, 2, 21));
        BlockPos glass = new BlockPos(17, 2, 19);
        Object goal = null;
        try {
            helper.setBlock(glass, Blocks.GLASS);
            if (noiseOnly) {
                Field noise = BrassDiverEntity.class.getDeclaredField("heardNoise");
                noise.setAccessible(true);
                noise.set(diver, Vec3.atCenterOf(helper.absolutePos(new BlockPos(17, 2, 21))));
            } else {
                diver.setTarget(target);
            }
            Class<?> goalClass = Class.forName(BrassDiverEntity.class.getName() + "$DiverDoorBashGoal");
            Constructor<?> constructor = goalClass.getDeclaredConstructor(BrassDiverEntity.class);
            constructor.setAccessible(true);
            goal = constructor.newInstance(diver);
            Method canUse = goalClass.getDeclaredMethod("canUse");
            Method start = goalClass.getDeclaredMethod("start");
            Method tick = goalClass.getDeclaredMethod("tick");
            Method stop = goalClass.getDeclaredMethod("stop");
            canUse.setAccessible(true);
            start.setAccessible(true);
            tick.setAccessible(true);
            stop.setAccessible(true);
            if (noiseOnly) {
                if (!check(helper, !(Boolean) canUse.invoke(goal),
                        "Door-bash goal accepted a saved noise without a living target", diver)) {
                    return false;
                }
                // Direct invocation must not bypass the goal's target gate.
                invoke(diver, "performAttack", new Class<?>[]{
                        BrassDiverEntity.AttackType.class, LivingEntity.class
                }, BrassDiverEntity.AttackType.DOOR_BASH, null);
                invoke(diver, "performDoorBash");
                return check(helper, helper.getBlockState(glass).is(Blocks.GLASS)
                                && diver.getTarget() == null && getField(diver, "heardNoise") != null,
                        "Noise-only door bashing destroyed a block or cleared investigation", diver);
            }
            if (!check(helper, (Boolean) canUse.invoke(goal),
                    "Door-bash goal did not find its living-target path", diver)) {
                return false;
            }
            start.invoke(goal);
            for (int i = 0; i < BrassDiverEntity.AttackType.DOOR_BASH.getDuration(); i++) {
                tick.invoke(goal);
                if (i == 11 && !check(helper, helper.getBlockState(glass).isAir()
                                && diver.getAttackType() == BrassDiverEntity.AttackType.DOOR_BASH,
                        "Door-bash goal missed its impact tick", diver)) {
                    return false;
                }
            }
            stop.invoke(goal);
            goal = null;
            return check(helper, diver.getAttackRecoveryTick() >= 0 && diver.getTarget() == target,
                    "Door-bash goal did not finish its target pursuit cleanly", diver);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise door-bash goal: " + exception, diver);
            return false;
        } finally {
            if (goal != null) {
                try {
                    Method stop = goal.getClass().getDeclaredMethod("stop");
                    stop.setAccessible(true);
                    stop.invoke(goal);
                } catch (ReflectiveOperationException ignored) {
                    // Preserve the original test failure.
                }
            }
            diver.discard();
            if (target != null) {
                target.discard();
            }
        }
    }

    private static boolean verifyDoorBashTargetLoss(GameTestHelper helper) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(ModEntities.BRASS_DIVER.get(), DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 21));
        BlockPos glass = new BlockPos(17, 2, 19);
        Object goal = null;
        try {
            helper.setBlock(glass, Blocks.GLASS);
            diver.setTarget(target);
            Class<?> goalClass = Class.forName(BrassDiverEntity.class.getName() + "$DiverDoorBashGoal");
            Constructor<?> constructor = goalClass.getDeclaredConstructor(BrassDiverEntity.class);
            constructor.setAccessible(true);
            goal = constructor.newInstance(diver);
            Method canUse = goalClass.getDeclaredMethod("canUse");
            Method canContinue = goalClass.getDeclaredMethod("canContinueToUse");
            Method start = goalClass.getDeclaredMethod("start");
            Method tick = goalClass.getDeclaredMethod("tick");
            Method stop = goalClass.getDeclaredMethod("stop");
            canUse.setAccessible(true);
            canContinue.setAccessible(true);
            start.setAccessible(true);
            tick.setAccessible(true);
            stop.setAccessible(true);
            if (!check(helper, (Boolean) canUse.invoke(goal),
                    "Target-loss test could not start a valid door bash", diver)) {
                return false;
            }
            start.invoke(goal);
            for (int i = 0; i < 5; i++) {
                tick.invoke(goal);
            }
            diver.setTarget(null);
            if (!check(helper, !(Boolean) canContinue.invoke(goal),
                    "Door bash continued after its living target was lost", diver)) {
                return false;
            }
            // Simulate the impact callback even though the goal is no longer valid.
            invoke(diver, "performAttack", new Class<?>[]{
                    BrassDiverEntity.AttackType.class, LivingEntity.class
            }, BrassDiverEntity.AttackType.DOOR_BASH, target);
            tick.invoke(goal);
            if (!check(helper, helper.getBlockState(glass).is(Blocks.GLASS),
                    "Door bash destroyed a block after target loss", diver)) {
                return false;
            }
            stop.invoke(goal);
            goal = null;
            return check(helper, diver.getAttackRecoveryTick() >= 0,
                    "Interrupted door bash did not enter recovery", diver);
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise door-bash target loss: " + exception, diver);
            return false;
        } finally {
            if (goal != null) {
                try {
                    Method stop = goal.getClass().getDeclaredMethod("stop");
                    stop.setAccessible(true);
                    stop.invoke(goal);
                } catch (ReflectiveOperationException ignored) {
                    // Preserve the original test failure.
                }
            }
            diver.discard();
            target.discard();
        }
    }

    private static boolean verifyDoorBash(GameTestHelper helper,
                                          EntityType<? extends BrassDiverEntity> type) {
        BrassDiverEntity diver = helper.spawnWithNoFreeWill(type, DIVER_POS);
        IronGolem target = target(helper, new BlockPos(17, 2, 21));
        BlockPos path = new BlockPos(17, 2, 19);
        BlockPos upper = path.above();
        BlockPos belowPath = new BlockPos(17, 1, 19);
        BlockPos stone = new BlockPos(16, 2, 19);
        BlockState[] obstructions = {
                Blocks.OAK_FENCE_GATE.defaultBlockState(),
                Blocks.OAK_TRAPDOOR.defaultBlockState(),
                Blocks.GLASS.defaultBlockState(),
                Blocks.GLASS_PANE.defaultBlockState()
        };
        try {
            diver.setTarget(target);
            // Use a real double-high door. A lower-only door can be removed by
            // vanilla neighbor updates before the attack is even invoked.
            clearDoorFixture(helper, path);
            setDoorFixture(helper, path, false);
            helper.setBlock(belowPath, Blocks.GLASS);
            helper.setBlock(stone, Blocks.STONE);
            invoke(diver, "performAttack", new Class<?>[]{
                    BrassDiverEntity.AttackType.class, LivingEntity.class
            }, BrassDiverEntity.AttackType.DOOR_BASH, target);
            if (!check(helper, helper.getBlockState(path).isAir() && helper.getBlockState(upper).isAir(),
                    "Door bash left a closed double-door obstruction for " + type, diver)
                    || !check(helper, helper.getBlockState(belowPath).is(Blocks.GLASS)
                                    && helper.getBlockState(stone).is(Blocks.STONE),
                            "Door bash destroyed below-path glass or unlisted stone for " + type, diver)) {
                return false;
            }

            for (BlockState obstruction : obstructions) {
                clearDoorFixture(helper, path);
                helper.setBlock(path, obstruction);
                // This block is inside the legacy broad scan, but below the
                // diver's collision box and therefore not a route obstruction.
                helper.setBlock(belowPath, Blocks.GLASS);
                helper.setBlock(stone, Blocks.STONE);
                invoke(diver, "performAttack", new Class<?>[]{
                        BrassDiverEntity.AttackType.class, LivingEntity.class
                }, BrassDiverEntity.AttackType.DOOR_BASH, target);
                if (!check(helper, helper.getBlockState(path).isAir() && helper.getBlockState(upper).isAir(),
                        "Door bash left a genuine path obstruction at " + path + " for " + type, diver)
                        || !check(helper, helper.getBlockState(belowPath).is(Blocks.GLASS),
                                "Door bash destroyed non-obstructing glass below the path for " + type, diver)
                        || !check(helper, helper.getBlockState(stone).is(Blocks.STONE),
                                "Door bash destroyed an unlisted stone block for " + type, diver)) {
                    return false;
                }
            }

            // Open doors retain a thin panel shape in vanilla, but are still
            // passable and must not be destroyed. Check both halves explicitly.
            clearDoorFixture(helper, path);
            setDoorFixture(helper, path, true);
            helper.setBlock(belowPath, Blocks.GLASS);
            invoke(diver, "performAttack", new Class<?>[]{
                    BrassDiverEntity.AttackType.class, LivingEntity.class
            }, BrassDiverEntity.AttackType.DOOR_BASH, target);
            if (!check(helper, helper.getBlockState(path).is(Blocks.OAK_DOOR)
                            && helper.getBlockState(upper).is(Blocks.OAK_DOOR)
                            && helper.getBlockState(path).getValue(DoorBlock.OPEN)
                            && helper.getBlockState(upper).getValue(DoorBlock.OPEN)
                            && helper.getBlockState(belowPath).is(Blocks.GLASS),
                    "Door bash destroyed an open double door or nearby decoration for " + type, diver)) {
                return false;
            }

            BlockState[] passable = {
                    Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.OPEN, true),
                    Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true)
            };
            for (BlockState state : passable) {
                clearDoorFixture(helper, path);
                helper.setBlock(path, state);
                helper.setBlock(belowPath, Blocks.GLASS);
                invoke(diver, "performAttack", new Class<?>[]{
                        BrassDiverEntity.AttackType.class, LivingEntity.class
                }, BrassDiverEntity.AttackType.DOOR_BASH, target);
                if (!check(helper, helper.getBlockState(path).is(state.getBlock())
                                && helper.getBlockState(path).getValue(BlockStateProperties.OPEN)
                                && helper.getBlockState(belowPath).is(Blocks.GLASS),
                        "Door bash destroyed an open/passable block for " + type, diver)) {
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException exception) {
            helper.fail("Could not exercise door bashing for " + type + ": " + exception, diver);
            return false;
        } finally {
            diver.discard();
            target.discard();
        }
    }

    private static void clearDoorFixture(GameTestHelper helper, BlockPos lower) {
        helper.getLevel().setBlock(helper.absolutePos(lower), Blocks.AIR.defaultBlockState(), 2);
        helper.getLevel().setBlock(helper.absolutePos(lower.above()), Blocks.AIR.defaultBlockState(), 2);
    }

    private static void setDoorFixture(GameTestHelper helper, BlockPos lower, boolean open) {
        BlockState lowerState = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.OPEN, open)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upperState = lowerState.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        // Flag 2 avoids neighbor updates while assembling the two halves.
        helper.getLevel().setBlock(helper.absolutePos(lower.above()), upperState, 2);
        helper.getLevel().setBlock(helper.absolutePos(lower), lowerState, 2);
    }

    private static IronGolem target(GameTestHelper helper, BlockPos pos) {
        IronGolem target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, pos);
        // 1.19.2 clamps MAX_HEALTH to 1024; 1000 is enough for every attack check.
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0D);
        target.setHealth(1000.0F);
        return target;
    }

    private static boolean vecClose(Vec3 actual, Vec3 expected) {
        return actual.distanceToSqr(expected) < 1.0E-9D;
    }

    private static boolean check(GameTestHelper helper, boolean condition, String message, Entity entity) {
        if (!condition) {
            if (entity == null) {
                helper.fail(message);
            } else {
                helper.fail(message, entity);
            }
            return false;
        }
        return true;
    }

    private static void invoke(BrassDiverEntity diver, String name) throws ReflectiveOperationException {
        invoke(diver, name, new Class<?>[0]);
    }

    private static void invoke(BrassDiverEntity diver, String name, Class<?>[] types, Object... args)
            throws ReflectiveOperationException {
        Method method = BrassDiverEntity.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(diver, args);
    }

    private static void tickPressure(Method tick, BrassDiverEntity diver, ServerPlayer player)
            throws ReflectiveOperationException {
        tick.invoke(diver);
        // ServerPlayer normally decrements this in its own tick. The test
        // advances the diver directly, so advance the hurt cooldown as well.
        if (player.invulnerableTime > 0) {
            player.invulnerableTime--;
        }
    }

    private static void setInt(BrassDiverEntity diver, String name, int value) throws ReflectiveOperationException {
        Field field = BrassDiverEntity.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(diver, value);
    }

    private static Object getField(BrassDiverEntity diver, String name) throws ReflectiveOperationException {
        Field field = BrassDiverEntity.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(diver);
    }

    /** Stateless deterministic random: angle 0, distance offset 0, chance roll 0. */
    private static final class FixedRandom implements RandomSource {
        @Override
        public RandomSource fork() {
            return this;
        }

        @Override
        public PositionalRandomFactory forkPositional() {
            return null;
        }

        @Override
        public void setSeed(long seed) {
        }

        @Override
        public int nextInt() {
            return 0;
        }

        @Override
        public int nextInt(int bound) {
            if (bound <= 0) {
                throw new IllegalArgumentException("bound must be positive");
            }
            return 0;
        }

        @Override
        public long nextLong() {
            return 0L;
        }

        @Override
        public boolean nextBoolean() {
            return false;
        }

        @Override
        public float nextFloat() {
            return 0.0F;
        }

        @Override
        public double nextDouble() {
            return 0.0D;
        }

        @Override
        public double nextGaussian() {
            return 0.0D;
        }
    }

    private BrassDiverGameTests() {
    }
}
