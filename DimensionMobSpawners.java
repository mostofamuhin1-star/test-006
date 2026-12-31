package com.example.dimmobspawners;

import com.example.dimmobspawners.config.ModConfig;
import com.example.dimmobspawners.network.ModNetworking;
import com.example.dimmobspawners.registry.ModBlockEntities;
import com.example.dimmobspawners.registry.ModBlocks;
import com.example.dimmobspawners.registry.ModCreativeTabs;
import com.example.dimmobspawners.registry.ModMenus;
import com.example.dimmobspawners.spawner.DimensionMobPoolCache;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

/**
 * Main entrypoint for Dimension Mob Spawners (NeoForge 1.21.1).
 */
@Mod(DimensionMobSpawners.MOD_ID)
public class DimensionMobSpawners {
    public static final String MOD_ID = "dimmobspawners";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DimensionMobSpawners(IEventBus modEventBus, ModContainer modContainer) {
        // Register DeferredRegisters
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModMenus.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        // Register networking payloads
        modEventBus.addListener(ModNetworking::register);

        // Register common server/client config
        modContainer.registerConfig(Type.COMMON, ModConfig.SPEC);

        // Clear cached dimension mob pools cleanly on server shutdown
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);

        LOGGER.info("Dimension Mob Spawners initialized.");
    }

    private void onServerStopping(ServerStoppingEvent event) {
        DimensionMobPoolCache.clear();
    }
}
