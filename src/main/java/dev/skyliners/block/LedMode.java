package dev.skyliners.block;

public enum LedMode {
    STEADY,
    BREATHE,
    CHASE,
    CLUB;

    public boolean animated() {
        return this != STEADY;
    }

    public static LedMode byName(String name, LedMode fallback) {
        for (LedMode mode : values()) {
            if (mode.name().equals(name)) {
                return mode;
            }
        }
        return fallback;
    }
}
