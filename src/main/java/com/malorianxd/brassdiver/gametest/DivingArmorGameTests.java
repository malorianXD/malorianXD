package com.malorianxd.brassdiver.gametest;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.entity.BrassDiverEntity;
import com.malorianxd.brassdiver.entity.CorruptedBrassDiverEntity;
import com.malorianxd.brassdiver.menu.DivingTankMenu;
import com.malorianxd.brassdiver.network.SonarPulsePacket;
import com.malorianxd.brassdiver.registry.ModEntities;
import com.malorianxd.brassdiver.registry.ModItems;
import com.malorianxd.brassdiver.util.DivingArmorData;
import com.malorianxd.brassdiver.util.DivingArmorService;
import com.malorianxd.brassdiver.util.DivingSpotlight;
import com.malorianxd.brassdiver.util.SonarService;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Armor checks are registered explicitly so their methods do not perturb the
 * legacy holder's HashSet registration order. Enable with -Dbrassdiver.armorTests=true.
 */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
@PrefixGameTestTemplate(false)
public final class DivingArmorGameTests {
    private static final String NAMESPACE = "brassdiver_armor";
    private static final String TEMPLATE = "brassdiver_test";
    private static final BlockPos DIVER_POS = new BlockPos(17, 2, 17);

    @SubscribeEvent
    public static void registerGameTests(RegisterGameTestsEvent event) {
        if (!Boolean.getBoolean("brassdiver.armorTests")) {
            return;
        }
        for (Method method : DivingArmorGameTests.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GameTest.class)) {
                event.register(method);
            }
        }
    }

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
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
        if (!check(helper, DivingArmorData.getAir(full) == DivingArmorData.TANK_CAPACITY_TICKS
                        && DivingArmorData.getTotalAir(chest)
                        == DivingArmorData.TANK_CAPACITY_TICKS + 600,
                "Tank charge was not clamped or both slots were not read", player)
                || !check(helper, DivingArmorData.consumeAir(chest,
                        DivingArmorData.TANK_CAPACITY_TICKS + 100)
                        == DivingArmorData.TANK_CAPACITY_TICKS + 100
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

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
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
        if (!check(helper, DivingArmorData.getAir(tank) == DivingArmorData.TANK_CAPACITY_TICKS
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

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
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
                            && DivingArmorData.getTotalAir(chest)
                            == DivingArmorData.TANK_CAPACITY_TICKS - 1,
                    "A normal vanilla air tick was not compensated exactly once", player)) {
                return;
            }
            DivingArmorService.beforeLivingTick(player);
            DivingArmorService.afterPlayerTick(player); // Respiration/no-decrease branch.
            if (!check(helper, player.getAirSupply() == 250
                            && DivingArmorData.getTotalAir(chest)
                            == DivingArmorData.TANK_CAPACITY_TICKS - 2,
                    "A no-decrease tick refilled air or consumed the wrong charge", player)) {
                return;
            }
            player.setSprinting(true);
            int beforeSprint = DivingArmorData.getTotalAir(chest);
            DivingArmorService.beforeLivingTick(player);
            int sprintCompensatedAir = player.getAirSupply();
            player.setAirSupply(sprintCompensatedAir - 1); // Ordinary vanilla decrease.
            DivingArmorService.afterPlayerTick(player);
            if (!check(helper, DivingArmorData.getTotalAir(chest)
                            == beforeSprint - DivingArmorService.SPRINT_AIR_PER_TICK
                            && DivingArmorService.airCostForTick(player)
                            == DivingArmorService.SPRINT_AIR_PER_TICK,
                    "Sprinting did not multiply the submerged reserve cost", player)) {
                return;
            }
            player.setSprinting(false);

            DivingArmorData.consumeAir(chest, DivingArmorData.TANK_CAPACITY_TICKS);
            player.setAirSupply(240);
            DivingArmorService.beforeLivingTick(player);
            DivingArmorService.afterPlayerTick(player);
            if (!check(helper, player.getAirSupply() == 240
                            && DivingArmorData.getTotalAir(chest) == 0,
                    "An empty tank altered the vanilla air supply", player)) {
                return;
            }

            // Exercise Forge's real pre/living/post player-tick path, not just
            // direct service calls. Position is reset because this is a synchronous
            // GameTest rather than a client-controlled movement sequence.
            DivingArmorData.setAir(tank, DivingArmorData.TANK_CAPACITY_TICKS);
            DivingArmorData.setTank(chest, 0, tank);
            player.setHealth(20.0F);
            player.setAirSupply(250);
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, player.getAirSupply() == 250
                            && DivingArmorData.getTotalAir(chest)
                            == DivingArmorData.TANK_CAPACITY_TICKS - 1
                            && player.getHealth() == 20.0F,
                    "A real submerged player tick did not preserve air exactly once", player)) {
                return;
            }
            tickRealPlayer(player, base, 1.0D); // Feet in water, eyes in air.
            if (!check(helper, player.getAirSupply() == 254
                            && DivingArmorData.getTotalAir(chest)
                            == DivingArmorData.TANK_CAPACITY_TICKS - 1,
                    "Leaving water consumed a tank tick or suppressed vanilla refill", player)) {
                return;
            }
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, player.getAirSupply() == 254
                            && DivingArmorData.getTotalAir(chest)
                            == DivingArmorData.TANK_CAPACITY_TICKS - 2,
                    "Entering water used a stale eye-fluid flag", player)) {
                return;
            }

            ItemStack respirationHelmet = new ItemStack(ModItems.DIVING_HELMET.get());
            respirationHelmet.enchant(Enchantments.RESPIRATION, 3);
            player.setItemSlot(EquipmentSlot.HEAD, respirationHelmet);
            player.setAirSupply(250);
            int beforeRespiration = DivingArmorData.getTotalAir(chest);
            for (int tick = 0; tick < 16; tick++) {
                tickRealPlayer(player, base, 0.0D);
            }
            if (!check(helper, player.getAirSupply() == 250
                            && DivingArmorData.getTotalAir(chest) == beforeRespiration - 16
                            && player.getHealth() == 20.0F,
                    "Real respiration ticks leaked air or consumed the wrong charge", player)) {
                return;
            }

            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setAirSupply(-19);
            player.setHealth(20.0F);
            player.invulnerableTime = 0;
            int beforeThreshold = DivingArmorData.getTotalAir(chest);
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, player.getAirSupply() == -19
                            && DivingArmorData.getTotalAir(chest) == beforeThreshold - 1
                            && player.getHealth() == 20.0F,
                    "A charged tank failed at vanilla's -19 to -20 threshold", player)) {
                return;
            }
            player.setAirSupply(-20);
            player.setHealth(20.0F);
            player.invulnerableTime = 0;
            beforeThreshold = DivingArmorData.getTotalAir(chest);
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, player.getAirSupply() == -20
                            && DivingArmorData.getTotalAir(chest) == beforeThreshold - 1
                            && player.getHealth() == 20.0F,
                    "Compensation at -20 caused a drowning-threshold crossing", player)) {
                return;
            }
            DivingArmorData.consumeAir(chest, DivingArmorData.TANK_CAPACITY_TICKS);
            player.setAirSupply(-19);
            player.setHealth(20.0F);
            player.invulnerableTime = 0;
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, player.getAirSupply() == 0
                            && DivingArmorData.getTotalAir(chest) == 0
                            && player.getHealth() == 18.0F,
                    "An empty tank prevented vanilla drowning damage", player)) {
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

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingDamageConsumesTankReserve(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = null;
        try {
            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
            player = spawnServerPlayer(helper, base);
            player.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
            player.getAbilities().instabuild = false;
            ItemStack chest = new ItemStack(ModItems.DIVING_CHESTPLATE.get());
            ItemStack tank = new ItemStack(ModItems.AIR_TANK.get());
            DivingArmorData.setAir(tank, DivingArmorData.TANK_CAPACITY_TICKS);
            DivingArmorData.setTank(chest, 0, tank);
            player.setItemSlot(EquipmentSlot.CHEST, chest);
            int before = DivingArmorData.getTotalAir(chest);
            MinecraftForge.EVENT_BUS.post(new LivingDamageEvent(player, DamageSource.GENERIC, 2.0F));
            int expectedCost = DivingArmorService.damageAirCost(2.0F);
            if (!check(helper, expectedCost == 40
                            && DivingArmorData.getTotalAir(chest) == before - expectedCost,
                    "Final damage did not consume the action-based tank reserve", player)) {
                return;
            }
            int afterHit = DivingArmorData.getTotalAir(chest);
            player.setPos(base.getX() + 0.5D, base.getY() + 4.0D, base.getZ() + 0.5D);
            player.setSprinting(true);
            int vanillaAir = player.getAirSupply();
            DivingArmorService.beforeLivingTick(player);
            DivingArmorService.afterPlayerTick(player);
            if (!check(helper, DivingArmorData.getTotalAir(chest)
                            == afterHit - DivingArmorService.SPRINT_AIR_PER_TICK
                            && player.getAirSupply() == vanillaAir,
                    "Sprinting above water bypassed its reserve cost or changed vanilla air", player)) {
                return;
            }
            player.setSprinting(false);
            afterHit = DivingArmorData.getTotalAir(chest);
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            MinecraftForge.EVENT_BUS.post(new LivingDamageEvent(player, DamageSource.GENERIC, 3.0F));
            if (!check(helper, DivingArmorData.getTotalAir(chest) == afterHit,
                    "Damage drained a tank that was no longer equipped", player)) {
                return;
            }
        } finally {
            if (player != null) {
                DivingArmorService.clearPlayer(player);
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingSonarPulseIsStandaloneAndDetectsAllEntities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = null;
        CorruptedBrassDiverEntity diver = null;
        Entity vanilla = null;
        ItemEntity drop = null;
        try {
            BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
            player = spawnServerPlayer(helper, base);
            player.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
            diver = helper.spawnWithNoFreeWill(ModEntities.BROKEN_SPEAR.get(), new BlockPos(8, 2, 2));
            vanilla = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 2, 5));
            ItemStack sonar = new ItemStack(ModItems.SONAR.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, sonar);
            Vec3 origin = player.position().add(0.0D, 0.35D, 0.0D);
            BlockPos dropPos = base.offset(5, 1, 5);
            drop = new ItemEntity(level, dropPos.getX() + 0.5D, dropPos.getY(), dropPos.getZ() + 0.5D,
                    new ItemStack(Items.COPPER_INGOT));
            level.addFreshEntity(drop);

            // No chestplate, tank, or air is installed. Both a vanilla living
            // entity and a non-living item entity must appear in the snapshot.
            List<SonarPulsePacket.Echo> echoes = SonarService.collectEchoes(level, origin, player);
            final CorruptedBrassDiverEntity targetDiver = diver;
            final Entity targetVanilla = vanilla;
            final ItemEntity targetDrop = drop;
            final Vec3 ownerPosition = player.position();
            boolean foundCorrupted = echoes.stream().anyMatch(echo -> echo.corrupted
                    && Math.abs(echo.x - targetDiver.getX()) < 0.001D
                    && Math.abs(echo.z - targetDiver.getZ()) < 0.001D);
            boolean foundVanilla = echoes.stream().anyMatch(echo -> !echo.corrupted
                    && Math.abs(echo.x - targetVanilla.getX()) < 0.001D
                    && Math.abs(echo.z - targetVanilla.getZ()) < 0.001D);
            boolean foundDrop = echoes.stream().anyMatch(echo -> !echo.corrupted
                    && Math.abs(echo.x - targetDrop.getX()) < 0.001D
                    && Math.abs(echo.z - targetDrop.getZ()) < 0.001D);
            boolean foundOwner = echoes.stream().anyMatch(echo ->
                    Math.abs(echo.x - ownerPosition.x) < 0.001D
                            && Math.abs(echo.z - ownerPosition.z) < 0.001D);
            if (!check(helper, foundCorrupted && foundVanilla && foundDrop && !foundOwner,
                    "Sonar did not snapshot every entity type or included its owner", diver)) {
                return;
            }
            SonarService.PingResult result = SonarService.ping(player, sonar);
            if (!check(helper, result == SonarService.PingResult.SUCCESS
                            && DivingArmorData.equippedChest(player) == null
                            && diver.getTarget() == null,
                    "Standalone sonar required equipment or tracked the source instead of the ping", diver)) {
                return;
            }
            if (!check(helper, SonarService.ping(player, sonar) == SonarService.PingResult.COOLDOWN,
                    "Sonar cooldown allowed a second impulse", diver)) {
                return;
            }
            player.getCooldowns().removeCooldown(ModItems.SONAR.get());
            if (!check(helper, SonarService.ping(player, sonar) == SonarService.PingResult.SUCCESS
                            && DivingArmorData.equippedChest(player) == null,
                    "Sonar stopped working without a tank or suit after cooldown", diver)) {
                return;
            }
        } finally {
            if (player != null) {
                DivingArmorService.clearPlayer(player);
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            if (diver != null) {
                diver.discard();
            }
            if (vanilla != null) {
                vanilla.discard();
            }
            if (drop != null) {
                drop.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingRecipesAreLoaded(GameTestHelper helper) {
        Map<ResourceLocation, Item> recipes = new HashMap<>();
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "air_tank"), ModItems.AIR_TANK.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "sonar"), ModItems.SONAR.get());
        recipes.put(new ResourceLocation(BrassDiverMod.MOD_ID, "harpoon_gun"), ModItems.HARPOON_GUN.get());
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

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingSpotlightPlacesAndRestoresLight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = null;
        Map<BlockPos, BlockState> originalBlocks = new HashMap<>(); // Restored after the test.
        Map<BlockPos, BlockState> preLightBlocks = new HashMap<>(); // Water before any spotlight.
        try {
            BlockPos base = helper.absolutePos(new BlockPos(17, 2, 17));
            player = spawnServerPlayer(helper, base);
            player.setPos(base.getX() + 0.5D, base.getY(), base.getZ() + 0.5D);
            player.setYRot(0.0F);
            player.setXRot(0.0F);
            for (int x = -1; x <= 1; x++) {
                for (int z = -13; z <= 13; z++) {
                    setWorldBlock(level, base.offset(x, 1, z), Blocks.WATER.defaultBlockState(), originalBlocks);
                }
            }
            for (BlockPos pos : originalBlocks.keySet()) {
                preLightBlocks.put(pos, level.getBlockState(pos));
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
            player.setYRot(180.0F);
            player.tickCount = 2; // The next real tick is divisible by three.
            tickRealPlayer(player, base, 0.0D);
            // The service intentionally computes from the post-tick eye position.
            Map<BlockPos, Integer> turnedBeam = DivingSpotlight.computeBeam(level,
                    player.getEyePosition(), player.getViewVector(1.0F), player);
            BlockPos turned = DivingSpotlight.getTrackedPosition(player);
            BlockState turnedOriginal = preLightBlocks.get(turned);
            if (!check(helper, turned != null && turnedOriginal != null && !turned.equals(expected)
                            && !turnedBeam.isEmpty() && turned.equals(turnedBeam.keySet().iterator().next())
                            && level.getBlockState(turned).is(Blocks.LIGHT)
                            && level.getBlockState(expected).equals(original),
                    "A real player tick did not move the beam and restore its old light: tracked="
                            + turned + ", expected=" + turnedBeam.keySet(), player)) {
                return;
            }
            DivingSpotlight.toggle(player);
            if (!check(helper, !DivingArmorData.isSpotlightEnabled(helmet)
                            && DivingSpotlight.getTrackedPosition(player) == null
                            && level.getBlockState(expected).equals(original)
                            && level.getBlockState(turned).equals(turnedOriginal)
                            && blocksMatch(level, preLightBlocks),
                    "Disabling the spotlight did not restore the original water blocks; enabled="
                            + DivingArmorData.isSpotlightEnabled(helmet) + ", tracked="
                            + DivingSpotlight.getTrackedPosition(player) + ", differences="
                            + blockDifferences(level, preLightBlocks), player)) {
                return;
            }

            DivingSpotlight.toggle(player);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.tickCount = 2;
            tickRealPlayer(player, base, 0.0D);
            if (!check(helper, DivingSpotlight.getTrackedPosition(player) == null
                            && level.getBlockState(turned).equals(turnedOriginal)
                            && blocksMatch(level, preLightBlocks),
                    "Removing the helmet did not clear its dynamic light: "
                            + blockDifferences(level, preLightBlocks), player)) {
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

    @GameTest(template = TEMPLATE, templateNamespace = NAMESPACE, batch = "divingArmorBatch", timeoutTicks = 60)
    public static void divingPlayerKillLoot(GameTestHelper helper) {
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
                if (air == DivingArmorData.TANK_CAPACITY_TICKS) {
                    fullTanks++;
                    chargeMask |= 1;
                } else if (air == DivingArmorData.TANK_CAPACITY_TICKS * 3 / 4) {
                    chargeMask |= 2;
                } else if (air == DivingArmorData.TANK_CAPACITY_TICKS / 2) {
                    chargeMask |= 4;
                } else if (air == DivingArmorData.TANK_CAPACITY_TICKS / 4) {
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

    private static void tickRealPlayer(ServerPlayer player, BlockPos base, double yOffset) {
        player.setPos(base.getX() + 0.5D, base.getY() + yOffset, base.getZ() + 0.5D);
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(true);
        player.setOldPosAndRot();
        player.tickCount++;
        player.doTick();
    }

    /** Adds a real ServerPlayer without opening a socket; disconnected packets simply queue. */
    private static ServerPlayer spawnServerPlayer(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "brassdiver-armor-gametest"), null);
        new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.CLIENTBOUND), player);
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

    private static void setWorldBlock(ServerLevel level, BlockPos pos, BlockState state,
                                      Map<BlockPos, BlockState> originalBlocks) {
        originalBlocks.putIfAbsent(pos, level.getBlockState(pos));
        level.setBlock(pos, state, 3);
    }

    private static boolean blocksMatch(ServerLevel level, Map<BlockPos, BlockState> expectedBlocks) {
        for (Map.Entry<BlockPos, BlockState> entry : expectedBlocks.entrySet()) {
            if (!level.getBlockState(entry.getKey()).equals(entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    private static String blockDifferences(ServerLevel level, Map<BlockPos, BlockState> originalBlocks) {
        StringBuilder differences = new StringBuilder();
        for (Map.Entry<BlockPos, BlockState> entry : originalBlocks.entrySet()) {
            BlockState current = level.getBlockState(entry.getKey());
            if (!current.equals(entry.getValue())) {
                if (differences.length() > 0) {
                    differences.append("; ");
                }
                differences.append(entry.getKey()).append(" actual=").append(current)
                        .append(" expected=").append(entry.getValue());
            }
        }
        return differences.length() == 0 ? "none" : differences.toString();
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

    private DivingArmorGameTests() {
    }
}
