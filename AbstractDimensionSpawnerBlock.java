package com.example.dimmobspawners.block;

import com.example.dimmobspawners.blockentity.AbstractDimensionSpawnerBlockEntity;
import com.example.dimmobspawners.network.SpawnerStatePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Shared BaseEntityBlock logic for Normal, Custom, and All Dimension Mob Spawners:
 * - Redstone (Lever) POWERED state handling
 * - Unified GUI opening + initial state sync packet
 * - Clean stop on block break (existing spawned mobs remain in the world)
 */
public abstract class AbstractDimensionSpawnerBlock extends BaseEntityBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    protected AbstractDimensionSpawnerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWERED, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !oldState.is(state.getBlock())) {
            updatePoweredState(state, level, pos);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            updatePoweredState(state, level, pos);
        }
    }

    private void updatePoweredState(BlockState state, Level level, BlockPos pos) {
        boolean isPowered = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != isPowered) {
            level.setBlock(pos, state.setValue(POWERED, isPowered), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(pos) instanceof AbstractDimensionSpawnerBlockEntity spawner) {
            spawner.setPowered(isPowered);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof AbstractDimensionSpawnerBlockEntity spawner && level instanceof ServerLevel serverLevel) {
                serverPlayer.openMenu(spawner, buf -> buf.writeBlockPos(pos));
                PacketDistributor.sendToPlayer(serverPlayer, SpawnerStatePayload.fromBlockEntity(spawner, serverLevel));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            // Stop spawning & cancel any pending 5s warmup; already-spawned mobs remain in the world.
            if (level.getBlockEntity(pos) instanceof AbstractDimensionSpawnerBlockEntity spawner) {
                spawner.onSpawnerBroken();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
