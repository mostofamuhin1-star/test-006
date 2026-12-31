package com.example.dimmobspawners.client;

import com.example.dimmobspawners.DimensionMobSpawners;
import com.example.dimmobspawners.client.screen.SpawnerScreen;
import com.example.dimmobspawners.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = DimensionMobSpawners.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SPAWNER_MENU.get(), SpawnerScreen::new);
    }

    private ClientModEvents() {}
}
