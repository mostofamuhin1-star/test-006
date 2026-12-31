package com.example.dimmobspawners.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common server-authoritative configuration for hard clamps and anti-lag safety limits.
 */
public final class ModConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue MAX_SPAWN_SIZE = BUILDER
            .comment("Maximum horizontal spawn area width/length (default 10 for 10x10 centered at +/-5).")
            .defineInRange("maxSpawnSize", 10, 1, 32);

    public static final ModConfigSpec.IntValue MIN_SPAWN_DELAY_TICKS = BUILDER
            .comment("Minimum allowed ticks between spawn waves (0 = continuous, 20 ticks = 1 second).")
            .defineInRange("minSpawnDelayTicks", 0, 0, 72000);

    public static final ModConfigSpec.IntValue DEFAULT_SPAWN_DELAY_TICKS = BUILDER
            .comment("Default ticks between spawn waves (0 = no delay, continuous spawning).")
            .defineInRange("defaultSpawnDelayTicks", 0, 0, 72000);

    public static final ModConfigSpec.IntValue WARMUP_TICKS = BUILDER
            .comment("Startup warmup delay in ticks after redstone ON or clicking Done (10 ticks = 0.5 seconds).")
            .defineInRange("warmupTicks", 10, 0, 2400);

    public static final ModConfigSpec.IntValue DEFAULT_MOBS_PER_WAVE = BUILDER
            .comment("Default number of mobs spawned per checked mob type in each wave.")
            .defineInRange("defaultMobsPerWave", 2, 1, 16);

    public static final ModConfigSpec.IntValue MAX_MOBS_PER_WAVE = BUILDER
            .comment("Hard cap on mobs spawned per checked mob type in each wave.")
            .defineInRange("maxMobsPerWave", 8, 1, 32);

    public static final ModConfigSpec.IntValue MAX_NEARBY_MOBS = BUILDER
            .comment("Anti-lag safety cap: max living mobs allowed near a spawner before it pauses spawning.")
            .defineInRange("maxNearbyMobs", 32, 4, 256);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ModConfig() {}
}
