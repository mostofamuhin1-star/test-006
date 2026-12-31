package com.example.dimmobspawners.registry;

import com.example.dimmobspawners.DimensionMobSpawners;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DimensionMobSpawners.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN_TAB = TABS.register("main_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.dimmobspawners"))
                    .icon(() -> new ItemStack(ModBlocks.MOB_SPAWNER_ALL.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModBlocks.MOB_SPAWNER_NORMAL.get());
                        output.accept(ModBlocks.MOB_SPAWNER_CUSTOM.get());
                        output.accept(ModBlocks.MOB_SPAWNER_ALL.get());
                    })
                    .build());

    public static void register(IEventBus eventBus) {
        TABS.register(eventBus);
    }

    private ModCreativeTabs() {}
}
