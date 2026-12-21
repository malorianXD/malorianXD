package com.malorianxd.brassdiver;

import net.minecraftforge.common.ForgeConfigSpec;

/** Common, file-backed tuning for the director and both diver variants. */
public final class BrassDiverCommonConfig {
    public static final int DEFAULT_MIN_SPAWN_INTERVAL_TICKS = 12000;
    public static final int DEFAULT_MAX_SPAWN_INTERVAL_TICKS = 24000;
    public static final int DEFAULT_SERVER_SPAWN_COOLDOWN_TICKS = 18000;
    public static final double DEFAULT_ATTACK_DAMAGE = 17.0D;
    public static final double DEFAULT_DAY_SPAWN_CHANCE = 0.05D;
    public static final double DEFAULT_NIGHT_SPAWN_CHANCE = 0.45D;
    public static final double DEFAULT_RAIN_SPAWN_CHANCE = 0.60D;
    public static final double DEFAULT_NIGHT_RAIN_SPAWN_CHANCE = 0.75D;
    public static final double DEFAULT_THUNDER_SPAWN_CHANCE = 0.85D;
    public static final double DEFAULT_CORRUPTED_VARIANT_CHANCE = 0.15D;
    public static final double DEFAULT_MAX_HEALTH = 300.0D;
    public static final double DEFAULT_HARPOON_DAMAGE = 7.0D;

    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MIN_SPAWN_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue MAX_SPAWN_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue SERVER_SPAWN_COOLDOWN_TICKS;
    public static final ForgeConfigSpec.DoubleValue ATTACK_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue DAY_SPAWN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue NIGHT_SPAWN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue RAIN_SPAWN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue NIGHT_RAIN_SPAWN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue THUNDER_SPAWN_CHANCE;
    public static final ForgeConfigSpec.DoubleValue CORRUPTED_VARIANT_CHANCE;
    public static final ForgeConfigSpec.DoubleValue MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue HARPOON_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue CORRUPTED_MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue CORRUPTED_HARPOON_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue CORRUPTED_BREAKS_PLANKS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_WALL_GAS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment("Director Spawner timing and weather probabilities").push("spawning");
        MIN_SPAWN_INTERVAL_TICKS = builder
                .comment("Minimum ticks between director spawn attempts")
                .defineInRange("minSpawnIntervalTicks", DEFAULT_MIN_SPAWN_INTERVAL_TICKS, 1, 1_000_000);
        MAX_SPAWN_INTERVAL_TICKS = builder
                .comment("Maximum ticks between director spawn attempts")
                .defineInRange("maxSpawnIntervalTicks", DEFAULT_MAX_SPAWN_INTERVAL_TICKS, 1, 1_000_000);
        SERVER_SPAWN_COOLDOWN_TICKS = builder
                .comment("Global server cooldown after a director spawn or a diver killing a player")
                .defineInRange("serverSpawnCooldownTicks", DEFAULT_SERVER_SPAWN_COOLDOWN_TICKS,
                        DEFAULT_SERVER_SPAWN_COOLDOWN_TICKS, 1_000_000);
        DAY_SPAWN_CHANCE = chance(builder, "daySpawnChance", DEFAULT_DAY_SPAWN_CHANCE,
                "Clear-day spawn probability");
        NIGHT_SPAWN_CHANCE = chance(builder, "nightSpawnChance", DEFAULT_NIGHT_SPAWN_CHANCE,
                "Clear-night spawn probability");
        RAIN_SPAWN_CHANCE = chance(builder, "rainSpawnChance", DEFAULT_RAIN_SPAWN_CHANCE,
                "Daytime rain spawn probability");
        NIGHT_RAIN_SPAWN_CHANCE = chance(builder, "nightRainSpawnChance", DEFAULT_NIGHT_RAIN_SPAWN_CHANCE,
                "Nighttime rain spawn probability");
        THUNDER_SPAWN_CHANCE = chance(builder, "thunderSpawnChance", DEFAULT_THUNDER_SPAWN_CHANCE,
                "Thunderstorm spawn probability");
        CORRUPTED_VARIANT_CHANCE = chance(builder, "corruptedVariantChance", DEFAULT_CORRUPTED_VARIANT_CHANCE,
                "Probability that a successful director spawn is Broken Spear");
        builder.pop();

        builder.comment("Entity attributes; changes apply to newly created entities").push("entities");
        ATTACK_DAMAGE = builder
                .comment("Base melee attack damage of both diver variants")
                .defineInRange("attackDamage", DEFAULT_ATTACK_DAMAGE, 0.0D, 1024.0D);
        MAX_HEALTH = builder
                .comment("Maximum health of the ordinary Brass Diver")
                .defineInRange("maxHealth", DEFAULT_MAX_HEALTH, 1.0D, 1024.0D);
        HARPOON_DAMAGE = builder
                .comment("Base physical harpoon damage of the ordinary Brass Diver")
                .defineInRange("harpoonDamage", DEFAULT_HARPOON_DAMAGE, 0.0D, 1024.0D);
        CORRUPTED_MAX_HEALTH = builder
                .comment("Maximum health of Broken Spear")
                .defineInRange("corruptedMaxHealth", DEFAULT_MAX_HEALTH, 1.0D, 1024.0D);
        CORRUPTED_HARPOON_DAMAGE = builder
                .comment("Base physical harpoon damage of Broken Spear")
                .defineInRange("corruptedHarpoonDamage", DEFAULT_HARPOON_DAMAGE, 0.0D, 1024.0D);
        CORRUPTED_BREAKS_PLANKS = builder
                .comment("Allow Broken Spear's Overpressure Slam dash to destroy wooden planks")
                .define("corruptedBreaksPlanks", false);
        builder.pop();

        builder.comment("Pressure reset through cover").push("pressure");
        ENABLE_WALL_GAS = builder
                .comment("Enable wall-pressure smoke and 3-second Darkness; false keeps intact solid cover safe")
                .define("enableWallGas", false);
        builder.pop();
        SPEC = builder.build();
    }

    private static ForgeConfigSpec.DoubleValue chance(ForgeConfigSpec.Builder builder, String name,
                                                       double defaultValue, String comment) {
        return builder.comment(comment).defineInRange(name, defaultValue, 0.0D, 1.0D);
    }

    public static int minSpawnIntervalTicks() {
        return get(MIN_SPAWN_INTERVAL_TICKS);
    }

    public static int maxSpawnIntervalTicks() {
        return get(MAX_SPAWN_INTERVAL_TICKS);
    }

    public static int serverSpawnCooldownTicks() {
        return get(SERVER_SPAWN_COOLDOWN_TICKS);
    }

    public static double attackDamage() {
        return get(ATTACK_DAMAGE);
    }

    public static boolean enableWallGas() {
        return get(ENABLE_WALL_GAS);
    }

    public static float corruptedVariantChance() {
        return get(CORRUPTED_VARIANT_CHANCE).floatValue();
    }

    public static float spawnChance(boolean night, boolean raining, boolean thundering) {
        float chance = night ? get(NIGHT_SPAWN_CHANCE).floatValue() : get(DAY_SPAWN_CHANCE).floatValue();
        if (raining) {
            float rainChance = night ? get(NIGHT_RAIN_SPAWN_CHANCE).floatValue()
                    : get(RAIN_SPAWN_CHANCE).floatValue();
            chance = Math.max(chance, rainChance);
        }
        if (thundering) {
            chance = Math.max(chance, get(THUNDER_SPAWN_CHANCE).floatValue());
        }
        return chance;
    }

    public static double maxHealth(boolean corrupted) {
        return corrupted ? get(CORRUPTED_MAX_HEALTH) : get(MAX_HEALTH);
    }

    public static float harpoonDamage(boolean corrupted) {
        return (corrupted ? get(CORRUPTED_HARPOON_DAMAGE) : get(HARPOON_DAMAGE)).floatValue();
    }

    public static boolean corruptedBreaksPlanks() {
        return get(CORRUPTED_BREAKS_PLANKS);
    }

    /** Attribute registration happens before common configs are loaded in Forge 1.19.2. */
    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    private BrassDiverCommonConfig() {
    }
}
