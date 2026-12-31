package com.example.dimmobspawners.blockentity;

import com.example.dimmobspawners.config.ModConfig;
import com.example.dimmobspawners.menu.SpawnerMenu;
import com.example.dimmobspawners.spawner.DimensionMobPoolCache;
import com.example.dimmobspawners.spawner.HabitatType;
import com.example.dimmobspawners.spawner.SpawnerCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Core BlockEntity handling:
 * - Dimension-wide all-biome pool filtering (Pool -> Category -> Habitat -> Checklist)
 * - 0.5-second (10-tick) startup warmup when redstone turns ON or after clicking Done
 * - Continuous spawning with 0 delay by default (or player-configured seconds/minutes)
 * - Day AND night spawning together while redstone is ON
 * - Safe habitat placement (Land, Water, Air) + anti-lag nearby entity cap
 * - Full NBT persistence
 */
public abstract class AbstractDimensionSpawnerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int DATA_COUNT = 9;
    public static final int MAX_DELAY_TICKS = 72000; // 60 minutes

    private int spawnSize = 10;              // Default 10x10 horizontal area (+/-5)
    private int habitatMask = HabitatType.ALL_MASK;
    private final Set<ResourceLocation> checkedMobs = new LinkedHashSet<>();
    private boolean useBlacklist = false;
    private int spawnDelayTicks = 0;         // Default 0 = continuous, no delay
    private int mobsPerWave = 2;             // Default 2 mobs per selected type
    private int warmupConfigTicks = 10;      // Configurable startup delay after redstone ON (default 0.5s = 10 ticks)
    private int warmupRemainingTicks = 0;    // Active countdown ticks
    private int cooldownTicks = 0;
    private boolean powered = false;
    private boolean configured = false;
    private boolean stopped = false;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> getCategory().ordinal();
                case 1 -> spawnSize;
                case 2 -> habitatMask;
                case 3 -> powered ? 1 : 0;
                case 4 -> warmupRemainingTicks;
                case 5 -> spawnDelayTicks;
                case 6 -> mobsPerWave;
                case 7 -> useBlacklist ? 1 : 0;
                case 8 -> warmupConfigTicks;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 1 -> spawnSize = value;
                case 2 -> habitatMask = value;
                case 3 -> powered = value != 0;
                case 4 -> warmupRemainingTicks = value;
                case 5 -> spawnDelayTicks = value;
                case 6 -> mobsPerWave = value;
                case 7 -> useBlacklist = value != 0;
                case 8 -> warmupConfigTicks = value;
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    protected AbstractDimensionSpawnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract SpawnerCategory getCategory();

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.dimmobspawners.mob_spawner_" + getCategory().getSerializedName());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SpawnerMenu(containerId, playerInventory, this, this.dataAccess);
    }

    // --- Settings Getters & Server-Authoritative Update ---

    public int getSpawnSize() { return spawnSize; }
    public int getHabitatMask() { return habitatMask; }
    public Set<ResourceLocation> getCheckedMobs() { return Collections.unmodifiableSet(checkedMobs); }
    public boolean isUseBlacklist() { return useBlacklist; }
    public int getSpawnDelayTicks() { return spawnDelayTicks; }
    public int getMobsPerWave() { return mobsPerWave; }
    public int getWarmupConfigTicks() { return warmupConfigTicks; }
    public int getWarmupRemainingTicks() { return warmupRemainingTicks; }
    public boolean isPowered() { return powered; }
    public boolean isConfigured() { return configured; }

    public void setPowered(boolean powered) {
        if (this.powered != powered) {
            this.powered = powered;
            if (powered) {
                // Start 0.5-second (10-tick) warmup whenever redstone turns ON
                this.warmupRemainingTicks = this.warmupConfigTicks;
                this.cooldownTicks = 0;
            }
            setChanged();
        }
    }

    /**
     * Called when the player clicks Done in the GUI. Validates/clamps values against server config,
     * persists them, and arms/re-arms the 0.5-second (10-tick) startup warmup.
     */
    public void applySettingsAndArmWarmup(int size, int habitatMask, List<ResourceLocation> mobIds,
                                          boolean useBlacklist, int delayTicks, int perWave, int warmupTicks) {
        int maxSize = ModConfig.MAX_SPAWN_SIZE.get();
        int minDelay = ModConfig.MIN_SPAWN_DELAY_TICKS.get();
        int maxPerWave = ModConfig.MAX_MOBS_PER_WAVE.get();

        this.spawnSize = Mth.clamp(size, 1, maxSize);
        this.habitatMask = habitatMask & HabitatType.ALL_MASK;
        this.checkedMobs.clear();
        this.checkedMobs.addAll(mobIds);
        this.useBlacklist = useBlacklist;
        this.spawnDelayTicks = Mth.clamp(delayTicks, minDelay, MAX_DELAY_TICKS);
        this.mobsPerWave = Mth.clamp(perWave, 1, maxPerWave);
        this.warmupRemainingTicks = this.warmupConfigTicks; // Default 10 ticks (0.5 seconds)
        this.cooldownTicks = 0;
        this.configured = true;
        setChanged();
    }

    public void onSpawnerBroken() {
        this.stopped = true;
        this.warmupRemainingTicks = 0;
        this.cooldownTicks = 0;
    }

    // --- Core Server Tick ---

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbstractDimensionSpawnerBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || be.stopped) {
            return;
        }
        // Sync redstone signal periodically as a safety net alongside neighborChanged
        if (level.getGameTime() % 10 == 0) {
            boolean hasSignal = level.hasNeighborSignal(pos);
            if (be.powered != hasSignal) {
                be.setPowered(hasSignal);
            }
        }
        // Only count down warmup and spawn when powered ON via redstone / Lever
        if (!be.powered || !be.configured) {
            return;
        }

        if (be.warmupRemainingTicks > 0) {
            be.warmupRemainingTicks--;
            be.setChanged();
            return;
        }

        if (be.cooldownTicks > 0) {
            be.cooldownTicks--;
            return;
        }

        int effectiveDelay = Math.max(be.spawnDelayTicks, ModConfig.MIN_SPAWN_DELAY_TICKS.get());
        be.cooldownTicks = effectiveDelay;
        be.performSpawnWave(serverLevel);
    }

    private void performSpawnWave(ServerLevel level) {
        if (habitatMask == 0) {
            return;
        }

        // Anti-lag safety cap: check living mobs near this spawner
        int radius = Math.max(2, (spawnSize / 2) + 2);
        AABB scanBox = new AABB(worldPosition).inflate(radius, 8, radius);
        int nearbyCount = level.getEntitiesOfClass(Mob.class, scanBox).size();
        int maxNearby = ModConfig.MAX_NEARBY_MOBS.get();
        if (nearbyCount >= maxNearby) {
            return;
        }

        // Filter Evaluation Order:
        // 1. Current dimension's all-biome aggregated spawn pool
        // 2. Block category rule (Normal / Custom / All)
        // 3. Selected habitat filter(s) (Land / Water / Air)
        // 4. Checked/selected mob checklist (Whitelist or Blacklist)
        DimensionMobPoolCache.DimensionPool pool = DimensionMobPoolCache.getOrBuild(level);
        List<DimensionMobPoolCache.MobEntry> candidates = new ArrayList<>();

        for (DimensionMobPoolCache.MobEntry entry : pool.getFilteredForCategory(getCategory())) {
            if (!entry.habitat().isSelected(habitatMask)) {
                continue;
            }
            boolean inList = checkedMobs.contains(entry.id());
            if (useBlacklist ? inList : !inList) {
                continue;
            }
            candidates.add(entry);
        }

        if (candidates.isEmpty()) {
            return;
        }

        RandomSource random = level.random;
        int remainingBudget = maxNearby - nearbyCount;

        for (DimensionMobPoolCache.MobEntry entry : candidates) {
            if (remainingBudget <= 0) break;

            Optional<EntityType<?>> optType = BuiltInRegistries.ENTITY_TYPE.getOptional(entry.id());
            if (optType.isEmpty()) continue;
            EntityType<?> entityType = optType.get();

            int toSpawn = Math.min(mobsPerWave, remainingBudget);
            for (int i = 0; i < toSpawn; i++) {
                BlockPos spawnPos = findSafePosition(level, random, entry.habitat());
                if (spawnPos != null) {
                    // EntityType.spawn(...) spawns BOTH day and night mobs regardless of light level or time of day,
                    // while preserving standard AI and natural despawning rules.
                    var spawned = entityType.spawn(level, spawnPos, MobSpawnType.NATURAL);
                    if (spawned != null) {
                        remainingBudget--;
                    }
                }
            }
        }
    }

    /**
     * Picks a random X/Z within the configured horizontal area (default 10x10, +/-5)
     * and searches vertically for a safe, non-solid position matching the mob's habitat.
     * Ignores light level and time of day so both day and night mobs spawn together.
     */
    @Nullable
    private BlockPos findSafePosition(ServerLevel level, RandomSource random, HabitatType habitat) {
        int half = Math.max(1, spawnSize / 2);
        int baseX = worldPosition.getX();
        int baseY = worldPosition.getY();
        int baseZ = worldPosition.getZ();

        for (int attempt = 0; attempt < 10; attempt++) {
            int x = baseX + random.nextInt(spawnSize) - half;
            int z = baseZ + random.nextInt(spawnSize) - half;

            for (int dy = -3; dy <= 5; dy++) {
                BlockPos candidate = new BlockPos(x, baseY + dy, z);
                if (!level.isInWorldBounds(candidate)) continue;

                switch (habitat) {
                    case WATER -> {
                        boolean inWater = level.getFluidState(candidate).is(Fluids.WATER);
                        boolean aboveClear = level.getFluidState(candidate.above()).is(Fluids.WATER)
                                || level.isEmptyBlock(candidate.above());
                        if (inWater && aboveClear) return candidate;
                    }
                    case AIR -> {
                        if (level.isEmptyBlock(candidate)
                                && level.isEmptyBlock(candidate.above())
                                && level.isEmptyBlock(candidate.above(2))) {
                            return candidate;
                        }
                    }
                    case LAND -> {
                        BlockPos below = candidate.below();
                        boolean solidFloor = level.getBlockState(below).isSolidRender(level, below);
                        boolean spaceClear = !level.getBlockState(candidate).blocksMotion()
                                && !level.getBlockState(candidate.above()).blocksMotion()
                                && level.getFluidState(candidate).isEmpty();
                        if (solidFloor && spaceClear) return candidate;
                    }
                }
            }
        }
        return null;
    }

    // --- NBT Persistence (NeoForge 1.21.1 HolderLookup.Provider API) ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("SpawnSize", spawnSize);
        tag.putInt("HabitatMask", habitatMask);
        tag.putBoolean("UseBlacklist", useBlacklist);
        tag.putInt("SpawnDelay", spawnDelayTicks);
        tag.putInt("MobsPerWave", mobsPerWave);
        tag.putInt("WarmupConfigTicks", warmupConfigTicks);
        tag.putInt("WarmupRemaining", warmupRemainingTicks);
        tag.putInt("Cooldown", cooldownTicks);
        tag.putBoolean("Powered", powered);
        tag.putBoolean("Configured", configured);

        ListTag mobList = new ListTag();
        for (ResourceLocation id : checkedMobs) {
            mobList.add(StringTag.valueOf(id.toString()));
        }
        tag.put("CheckedMobs", mobList);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("SpawnSize")) spawnSize = tag.getInt("SpawnSize");
        if (tag.contains("HabitatMask")) habitatMask = tag.getInt("HabitatMask");
        if (tag.contains("UseBlacklist")) useBlacklist = tag.getBoolean("UseBlacklist");
        if (tag.contains("SpawnDelay")) spawnDelayTicks = tag.getInt("SpawnDelay");
        if (tag.contains("MobsPerWave")) mobsPerWave = tag.getInt("MobsPerWave");
        if (tag.contains("WarmupConfigTicks")) warmupConfigTicks = tag.getInt("WarmupConfigTicks");
        if (tag.contains("WarmupRemaining")) warmupRemainingTicks = tag.getInt("WarmupRemaining");
        if (tag.contains("Cooldown")) cooldownTicks = tag.getInt("Cooldown");
        if (tag.contains("Powered")) powered = tag.getBoolean("Powered");
        if (tag.contains("Configured")) configured = tag.getBoolean("Configured");

        checkedMobs.clear();
        if (tag.contains("CheckedMobs", Tag.TAG_LIST)) {
            ListTag mobList = tag.getList("CheckedMobs", Tag.TAG_STRING);
            for (int i = 0; i < mobList.size(); i++) {
                ResourceLocation id = ResourceLocation.tryParse(mobList.getString(i));
                if (id != null) checkedMobs.add(id);
            }
        }
    }
}
