package com.example.dimmobspawners.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
    public static void register(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");

        // Server -> Client: Initial spawner settings + dimension-wide categorized mob pool
        registrar.playToClient(
                SpawnerStatePayload.TYPE,
                SpawnerStatePayload.STREAM_CODEC,
                ClientPacketHandler::handleSpawnerState
        );

        // Client -> Server: Save updated settings and arm/re-arm the 5-second warmup timer
        registrar.playToServer(
                SaveSpawnerSettingsPayload.TYPE,
                SaveSpawnerSettingsPayload.STREAM_CODEC,
                SaveSpawnerSettingsPayload::handleServer
        );
    }

    private ModNetworking() {}
}
