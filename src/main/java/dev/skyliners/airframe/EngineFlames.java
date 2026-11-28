package dev.skyliners.airframe;

public enum EngineFlames {
    LIGHTWEIGHT_FLAME, PROPULSION_PLUME, NONE;

    private static final int PLASMA = 0;
    private static final int NO_PLUME = 3;

    int thrusterPlume() {
        return this == PROPULSION_PLUME ? PLASMA : NO_PLUME;
    }
}
