package com.example.dimmobspawners.network;

import com.example.dimmobspawners.menu.SpawnerMenu;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Isolated client-only handler to avoid loading client classes on dedicated servers.
 */
public final class ClientPacketHandler {
    public static void handleSpawnerState(SpawnerStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.containerMenu instanceof SpawnerMenu menu
                    && menu.getBlockPos().equals(payload.pos())) {
                menu.applyClientSync(
                        payload.dimensionId(),
                        payload.spawnSize(),
                        payload.habitatMask(),
                        payload.useBlacklist(),
                        payload.spawnDelayTicks(),
                        payload.mobsPerWave(),
                        payload.warmupConfigTicks(),
                        payload.maxSizeConfig(),
                        payload.minDelayConfig(),
                        payload.maxPerWaveConfig(),
                        payload.availableMobs(),
                        payload.selectedMobs()
                );
            }
        });
    }

    private ClientPacketHandler() {}
}
