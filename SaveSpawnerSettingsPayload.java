package com.example.dimmobspawners.network;

import com.example.dimmobspawners.DimensionMobSpawners;
import com.example.dimmobspawners.blockentity.AbstractDimensionSpawnerBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * C2S payload sent when the player clicks Done in the GUI.
 * Persists size, habitat selections, checked mob list, delay, per-wave count, and starts the 5s warmup.
 */
public record SaveSpawnerSettingsPayload(
        BlockPos pos,
        int spawnSize,
        int habitatMask,
        boolean useBlacklist,
        int spawnDelayTicks,
        int mobsPerWave,
        int warmupConfigTicks,
        List<ResourceLocation> selectedMobs
) implements CustomPacketPayload {

    public static final Type<SaveSpawnerSettingsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DimensionMobSpawners.MOD_ID, "save_spawner_settings"));

    public static final StreamCodec<ByteBuf, SaveSpawnerSettingsPayload> STREAM_CODEC = StreamCodec.of(
            SaveSpawnerSettingsPayload::encode,
            SaveSpawnerSettingsPayload::decode
    );

    private static void encode(ByteBuf buf, SaveSpawnerSettingsPayload p) {
        BlockPos.STREAM_CODEC.encode(buf, p.pos);
        ByteBufCodecs.VAR_INT.encode(buf, p.spawnSize);
        ByteBufCodecs.VAR_INT.encode(buf, p.habitatMask);
        ByteBufCodecs.BOOL.encode(buf, p.useBlacklist);
        ByteBufCodecs.VAR_INT.encode(buf, p.spawnDelayTicks);
        ByteBufCodecs.VAR_INT.encode(buf, p.mobsPerWave);
        ByteBufCodecs.VAR_INT.encode(buf, p.warmupConfigTicks);
        ByteBufCodecs.VAR_INT.encode(buf, p.selectedMobs.size());
        for (ResourceLocation id : p.selectedMobs) {
            ResourceLocation.STREAM_CODEC.encode(buf, id);
        }
    }

    private static SaveSpawnerSettingsPayload decode(ByteBuf buf) {
        BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
        int size = ByteBufCodecs.VAR_INT.decode(buf);
        int mask = ByteBufCodecs.VAR_INT.decode(buf);
        boolean blacklist = ByteBufCodecs.BOOL.decode(buf);
        int delay = ByteBufCodecs.VAR_INT.decode(buf);
        int perWave = ByteBufCodecs.VAR_INT.decode(buf);
        int warmupCfg = ByteBufCodecs.VAR_INT.decode(buf);
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        List<ResourceLocation> selected = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            selected.add(ResourceLocation.STREAM_CODEC.decode(buf));
        }
        return new SaveSpawnerSettingsPayload(pos, size, mask, blacklist, delay, perWave, warmupCfg, selected);
    }

    public static void handleServer(SaveSpawnerSettingsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            // Distance safety check
            if (player.distanceToSqr(payload.pos.getX() + 0.5, payload.pos.getY() + 0.5, payload.pos.getZ() + 0.5) > 64.0) {
                return;
            }
            BlockEntity be = player.level().getBlockEntity(payload.pos);
            if (be instanceof AbstractDimensionSpawnerBlockEntity spawner) {
                spawner.applySettingsAndArmWarmup(
                        payload.spawnSize,
                        payload.habitatMask,
                        payload.selectedMobs,
                        payload.useBlacklist,
                        payload.spawnDelayTicks,
                        payload.mobsPerWave,
                        payload.warmupConfigTicks
                );
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
