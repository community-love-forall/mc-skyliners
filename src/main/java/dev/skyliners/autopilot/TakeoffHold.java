package dev.skyliners.autopilot;

import net.minecraft.server.level.ServerLevel;

@FunctionalInterface
public interface TakeoffHold {
    boolean holds(ServerLevel level, AutopilotBlockEntity autopilot, double radio, boolean first);
}
