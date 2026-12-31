package com.example.dimmobspawners.menu;

import com.example.dimmobspawners.blockentity.AbstractDimensionSpawnerBlockEntity;
import com.example.dimmobspawners.registry.ModMenus;
import com.example.dimmobspawners.spawner.HabitatType;
import com.example.dimmobspawners.spawner.SpawnerCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Unified menu container for all three spawner blocks.
 * Syncs live integers via ContainerData and receives the dimension's mob pool via SpawnerStatePayload.
 */
public class SpawnerMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerData data;
    private final ContainerLevelAccess access;

    // Client-synced snapshot populated by SpawnerStatePayload
    private ResourceLocation dimensionId = ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
    private final List<ClientMobEntry> availableMobs = new ArrayList<>();
    private final Set<ResourceLocation> selectedMobs = new LinkedHashSet<>();
    private int maxSizeConfig = 10;
    private int minDelayConfig = 20;
    private int maxPerWaveConfig = 8;
    private Runnable onStateSynced;

    // Client constructor (IMenuTypeExtension)
    public SpawnerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readBlockPos(),
                new SimpleContainerData(AbstractDimensionSpawnerBlockEntity.DATA_COUNT),
                ContainerLevelAccess.NULL);
    }

    // Server constructor
    public SpawnerMenu(int containerId, Inventory playerInventory, AbstractDimensionSpawnerBlockEntity be,
                       ContainerData data) {
        this(containerId, playerInventory, be.getBlockPos(), data,
                ContainerLevelAccess.create(be.getLevel(), be.getBlockPos()));
    }

    private SpawnerMenu(int containerId, Inventory playerInventory, BlockPos blockPos,
                        ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.SPAWNER_MENU.get(), containerId);
        this.blockPos = blockPos;
        this.data = data;
        this.access = access;
        checkContainerDataCount(data, AbstractDimensionSpawnerBlockEntity.DATA_COUNT);
        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public SpawnerCategory getCategory() { return SpawnerCategory.fromOrdinal(data.get(0)); }
    public int getSpawnSize() { return data.get(1); }
    public int getHabitatMask() { return data.get(2); }
    public boolean isPowered() { return data.get(3) != 0; }
    public int getWarmupRemainingTicks() { return data.get(4); }
    public int getSpawnDelayTicks() { return data.get(5); }
    public int getMobsPerWave() { return data.get(6); }
    public boolean isUseBlacklist() { return data.get(7) != 0; }
    public int getWarmupConfigTicks() { return data.get(8); }

    public ResourceLocation getDimensionId() { return dimensionId; }
    public List<ClientMobEntry> getAvailableMobs() { return availableMobs; }
    public Set<ResourceLocation> getSelectedMobs() { return selectedMobs; }
    public int getMaxSizeConfig() { return maxSizeConfig; }
    public int getMinDelayConfig() { return minDelayConfig; }
    public int getMaxPerWaveConfig() { return maxPerWaveConfig; }

    public void setOnStateSynced(Runnable callback) {
        this.onStateSynced = callback;
    }

    public void applyClientSync(ResourceLocation dimensionId, int size, int habitatMask,
                                boolean useBlacklist, int delayTicks, int perWave, int warmupConfigTicks,
                                int maxSize, int minDelay, int maxPerWave,
                                List<ClientMobEntry> available, List<ResourceLocation> selected) {
        this.dimensionId = dimensionId;
        this.data.set(1, size);
        this.data.set(2, habitatMask);
        this.data.set(5, delayTicks);
        this.data.set(6, perWave);
        this.data.set(7, useBlacklist ? 1 : 0);
        this.data.set(8, warmupConfigTicks);
        this.maxSizeConfig = maxSize;
        this.minDelayConfig = minDelay;
        this.maxPerWaveConfig = maxPerWave;

        this.availableMobs.clear();
        this.availableMobs.addAll(available);
        this.selectedMobs.clear();
        this.selectedMobs.addAll(selected);

        if (this.onStateSynced != null) {
            this.onStateSynced.run();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.access.evaluate((Level level, BlockPos pos) -> {
            BlockEntity be = level.getBlockEntity(pos);
            return be instanceof AbstractDimensionSpawnerBlockEntity
                    && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
        }, true);
    }

    public record ClientMobEntry(ResourceLocation id, HabitatType habitat) {}
}
