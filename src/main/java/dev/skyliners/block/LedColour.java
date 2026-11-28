package dev.skyliners.block;

public enum LedColour {
    CHERRY(0xFF2D3C),
    TANGERINE(0xFF8A1F),
    SUNSHINE(0xFFD93B),
    LIME(0x7CFF4F),
    MINT(0x2EE6A0),
    SKY(0x3CC8FF),
    OCEAN(0x3A6BFF),
    GRAPE(0xA24BFF),
    PINK(0xFF5FC8),
    SNOW(0xF4F8FF);

    private final int rgb;

    LedColour(int rgb) {
        this.rgb = rgb;
    }

    public int rgb() {
        return rgb;
    }

    public LedColour partner() {
        return switch (this) {
            case CHERRY, SNOW -> SKY;
            case TANGERINE, MINT -> GRAPE;
            case SUNSHINE, PINK -> OCEAN;
            case LIME, OCEAN -> PINK;
            case SKY -> CHERRY;
            case GRAPE -> MINT;
        };
    }

    public static LedColour byName(String name, LedColour fallback) {
        for (LedColour colour : values()) {
            if (colour.name().equals(name)) {
                return colour;
            }
        }
        return fallback;
    }
}
