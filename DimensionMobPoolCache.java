package com.example.dimmobspawners.spawner;

import com.example.dimmobspawners.DimensionMobSpawners;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Aggregates and caches the natural mob spawn pool across EVERY biome in a dimension
 * ({@code BiomeSource.possibleBiomes()}) keyed by {@link ResourceKey<Level>}.
 */
public final class DimensionMobPoolCache {
    private static final Map<ResourceKey<Level>, DimensionPool> CACHE = new ConcurrentHashMap<>();

    // Explicit vanilla flying/avian entity IDs that may use MONSTER/CREATURE categories
    private static final Set<String> KNOWN_FLYING_IDS = Set.of(
            "minecraft:bat",
            "minecraft:parrot",
            "minecraft:bee",
            "minecraft:phantom",
            "minecraft:ghast",
            "minecraft:blaze",
            "minecraft:vex",
            "minecraft:allay",
            "minecraft:ender_dragon",
            "minecraft:wither",
            "minecraft:breeze"
    );

    private DimensionMobPoolCache() {}

    public static void clear() {
        CACHE.clear();
    }

    public static DimensionPool getOrBuild(ServerLevel level) {
        return CACHE.computeIfAbsent(level.dimension(), key -> buildPool(level));
    }

    private static DimensionPool buildPool(ServerLevel level) {
        Map<ResourceLocation, HabitatType> classified = new LinkedHashMap<>();

        Set<Holder<Biome>> biomes = level.getChunkSource()
                .getGenerator()
                .getBiomeSource()
                .possibleBiomes();

        for (Holder<Biome> biomeHolder : biomes) {
            Biome biome = biomeHolder.value();
            MobSpawnSettings settings = biome.getMobSettings();

            for (MobCategory category : MobCategory.values()) {
                for (MobSpawnSettings.SpawnerData spawnerData : settings.getMobs(category).unwrap()) {
                    EntityType<?> entityType = spawnerData.type;
                    ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
                    if (id == null || classified.containsKey(id)) {
                        continue;
                    }
                    classified.put(id, classifyHabitat(entityType, category, id));
                }
            }
        }

        // Sort deterministically by mob ResourceLocation string
        List<MobEntry> entries = new ArrayList<>();
        for (Map.Entry<ResourceLocation, HabitatType> e : classified.entrySet()) {
            entries.add(new MobEntry(e.getKey(), e.getValue()));
        }
        entries.sort(Comparator.comparing(m -> m.id().toString()));

        DimensionMobSpawners.LOGGER.info("Cached {} dimension-wide mobs for {} across {} biomes.",
                entries.size(), level.dimension().location(), biomes.size());

        return new DimensionPool(Collections.unmodifiableList(entries));
    }

    /**
     * Classifies an EntityType into LAND, WATER, or AIR using MobCategory + entity heuristics.
     */
    public static HabitatType classifyHabitat(EntityType<?> type, MobCategory category, ResourceLocation id) {
        if (category == MobCategory.WATER_AMBIENT
                || category == MobCategory.WATER_CREATURE
                || category == MobCategory.UNDERGROUND_WATER_CREATURE
                || category == MobCategory.AXOLOTLS) {
            return HabitatType.WATER;
        }

        if (category == MobCategory.AMBIENT || KNOWN_FLYING_IDS.contains(id.toString())) {
            return HabitatType.AIR;
        }

        // Modded flying/water entity heuristic based on registry path
        String path = id.getPath().toLowerCase(Locale.ROOT);
        if (path.contains("fish") || path.contains("squid") || path.contains("dolphin")
                || path.contains("shark") || path.contains("whale") || path.contains("jelly")) {
            return HabitatType.WATER;
        }
        if (path.contains("bird") || path.contains("hawk") || path.contains("eagle")
                || path.contains("bat") || path.contains("wyvern") || path.contains("butterfly")) {
            return HabitatType.AIR;
        }

        return HabitatType.LAND;
    }

    public record MobEntry(ResourceLocation id, HabitatType habitat) {}

    public record DimensionPool(List<MobEntry> allMobs) {
        public List<MobEntry> getFilteredForCategory(SpawnerCategory category) {
            List<MobEntry> out = new ArrayList<>();
            for (MobEntry entry : allMobs) {
                if (category.allowsNamespace(entry.id())) {
                    out.add(entry);
                }
            }
            return out;
        }
    }
}
