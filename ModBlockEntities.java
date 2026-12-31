package com.example.dimmobspawners.registry;

import com.example.dimmobspawners.DimensionMobSpawners;
import com.example.dimmobspawners.blockentity.MobSpawnerAllBlockEntity;
import com.example.dimmobspawners.blockentity.MobSpawnerCustomBlockEntity;
import com.example.dimmobspawners.blockentity.MobSpawnerNormalBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, DimensionMobSpawners.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobSpawnerNormalBlockEntity>> MOB_SPAWNER_NORMAL =
            BLOCK_ENTITIES.register("mob_spawner_normal",
                    () -> BlockEntityType.Builder.of(
                            MobSpawnerNormalBlockEntity::new,
                            ModBlocks.MOB_SPAWNER_NORMAL.get()
                    ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobSpawnerCustomBlockEntity>> MOB_SPAWNER_CUSTOM =
            BLOCK_ENTITIES.register("mob_spawner_custom",
                    () -> BlockEntityType.Builder.of(
                            MobSpawnerCustomBlockEntity::new,
                            ModBlocks.MOB_SPAWNER_CUSTOM.get()
                    ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobSpawnerAllBlockEntity>> MOB_SPAWNER_ALL =
            BLOCK_ENTITIES.register("mob_spawner_all",
                    () -> BlockEntityType.Builder.of(
                            MobSpawnerAllBlockEntity::new,
                            ModBlocks.MOB_SPAWNER_ALL.get()
                    ).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }

    private ModBlockEntities() {}
}
