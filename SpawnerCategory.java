package com.example.dimmobspawners.spawner;

import net.minecraft.resources.ResourceLocation;

/**
 * Defines which namespaces a spawner block is allowed to pull mobs from.
 */
public enum SpawnerCategory {
    NORMAL("normal", "Normal", 0x55FF88),
    CUSTOM("custom", "Custom", 0xDD66FF),
    ALL("all", "All", 0x55EEFF);

    private final String serializedName;
    private final String displayName;
    private final int accentColor;

    SpawnerCategory(String serializedName, String displayName, int accentColor) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.accentColor = accentColor;
    }

    public String getSerializedName() {
        return serializedName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public boolean allowsNamespace(ResourceLocation mobId) {
        boolean isVanilla = "minecraft".equals(mobId.getNamespace());
        return switch (this) {
            case NORMAL -> isVanilla;
            case CUSTOM -> !isVanilla;
            case ALL -> true;
        };
    }

    public static SpawnerCategory fromOrdinal(int ordinal) {
        SpawnerCategory[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return NORMAL;
        return values[ordinal];
    }
}
