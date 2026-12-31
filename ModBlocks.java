package com.example.dimmobspawners.registry;

import com.example.dimmobspawners.DimensionMobSpawners;
import com.example.dimmobspawners.block.MobSpawnerAllBlock;
import com.example.dimmobspawners.block.MobSpawnerCustomBlock;
import com.example.dimmobspawners.block.MobSpawnerNormalBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DimensionMobSpawners.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(DimensionMobSpawners.MOD_ID);

    public static final DeferredBlock<Block> MOB_SPAWNER_NORMAL = registerBlock("mob_spawner_normal",
            () -> new MobSpawnerNormalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(MobSpawnerNormalBlock.POWERED) ? 10 : 3)));

    public static final DeferredBlock<Block> MOB_SPAWNER_CUSTOM = registerBlock("mob_spawner_custom",
            () -> new MobSpawnerCustomBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(MobSpawnerCustomBlock.POWERED) ? 11 : 4)));

    public static final DeferredBlock<Block> MOB_SPAWNER_ALL = registerBlock("mob_spawner_all",
            () -> new MobSpawnerAllBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(5.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(MobSpawnerAllBlock.POWERED) ? 13 : 5)));

    private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> supplier) {
        DeferredBlock<T> block = BLOCKS.register(name, supplier);
        DeferredItem<BlockItem> ignored = ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
        ITEMS.register(eventBus);
    }

    private ModBlocks() {}
}
