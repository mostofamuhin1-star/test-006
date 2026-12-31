package com.example.dimmobspawners.blockentity;

import com.example.dimmobspawners.registry.ModBlockEntities;
import com.example.dimmobspawners.spawner.SpawnerCategory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class MobSpawnerNormalBlockEntity extends AbstractDimensionSpawnerBlockEntity {
    public MobSpawnerNormalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MOB_SPAWNER_NORMAL.get(), pos, state);
    }

    @Override
    public SpawnerCategory getCategory() {
        return SpawnerCategory.NORMAL;
    }
}
