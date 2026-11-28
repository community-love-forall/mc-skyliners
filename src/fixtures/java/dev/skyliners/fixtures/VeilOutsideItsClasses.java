package dev.skyliners.fixtures;

import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;

public final class VeilOutsideItsClasses {
    private VeilOutsideItsClasses() {
    }

    public static String named(DynamicBufferType type) {
        return String.valueOf(type);
    }
}
