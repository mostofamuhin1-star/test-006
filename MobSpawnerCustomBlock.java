package com.example.dimmobspawners.block;

import com.example.dimmobspawners.blockentity.AbstractDimensionSpawnerBlockEntity;
import com.example.dimmobspawners.blockentity.MobSpawnerCustomBlockEntity;
import com.example.dimmobspawners.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class MobSpawnerCustomBlock extends AbstractDimensionSpawnerBlock {
    public static final MapCodec<MobSpawnerCustomBlock> CODEC = simpleCodec(MobSpawnerCustomBlock::new);

    public MobSpawnerCustomBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MobSpawnerCustomBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(
                type, ModBlockEntities.MOB_SPAWNER_CUSTOM.get(), AbstractDimensionSpawnerBlockEntity::serverTick);
    }
}
