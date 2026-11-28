package dev.skyliners.fixtures;

import dev.ryanhcode.sable.SableConfig;

public final class SableOutsideItsDoors {
    private SableOutsideItsDoors() {
    }

    public static String named(SableConfig config) {
        return String.valueOf(config);
    }
}
