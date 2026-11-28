package dev.skyliners.upship;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.BallastValveBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

public final class UpShip {
    private static final double ON_GROUND = 4;

    private UpShip() {
    }

    public static boolean holds(ServerLevel level, AutopilotBlockEntity autopilot, double radio, boolean first) {
        BallastValveBlockEntity valve = valve(level, autopilot);
        if (valve == null) {
            return false;
        }
        long now = level.getGameTime();
        if (first) {
            if (!SkylinersConfig.UP_SHIP.get() || radio > ON_GROUND) {
                return false;
            }
            valve.ask(now);
            return true;
        }
        return valve.hold(now);
    }

    @Nullable
    private static BallastValveBlockEntity valve(ServerLevel level, AutopilotBlockEntity autopilot) {
        for (BallastValveBlockEntity valve : BallastValveBlockEntity.loaded(level)) {
            if (valve.rigged() && AutopilotBlockEntity.zeppelinFraming(level, valve.getBlockPos()) == autopilot) {
                return valve;
            }
        }
        return null;
    }
}
