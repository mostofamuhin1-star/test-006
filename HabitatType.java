package com.example.dimmobspawners.spawner;

/**
 * Habitat classification bitflags used by the GUI and spawn position validator.
 */
public enum HabitatType {
    LAND(1 << 0, "Land"),
    WATER(1 << 1, "Water"),
    AIR(1 << 2, "Air");

    public static final int ALL_MASK = LAND.bit | WATER.bit | AIR.bit;

    private final int bit;
    private final String displayName;

    HabitatType(int bit, String displayName) {
        this.bit = bit;
        this.displayName = displayName;
    }

    public int getBit() {
        return bit;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isSelected(int mask) {
        return (mask & bit) != 0;
    }

    public int toggle(int mask) {
        return mask ^ bit;
    }

    public static HabitatType fromOrdinal(int ordinal) {
        HabitatType[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return LAND;
        return values[ordinal];
    }
}
