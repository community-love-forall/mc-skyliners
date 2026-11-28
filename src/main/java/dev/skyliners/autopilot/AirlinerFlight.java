package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.compat.SableFlight;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

final class AirlinerFlight extends CraftFlight {
    @Override
    boolean followsLevers() {
        return true;
    }

    @Override
    public Craft craft() {
        return Craft.AIRLINER;
    }

    @Override
    boolean assembledThroughSable() {
        return false;
    }

    @Override
    String unwiredKey() {
        return "message.skyliners.autopilot.not_assembled";
    }

    @Override
    String assemblingKey() {
        return "message.skyliners.autopilot.assembling";
    }

    @Override
    String offKey() {
        return "message.skyliners.autopilot.off";
    }

    @Override
    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        autopilot.airlinerTick(level, flight);
    }

    @Override
    int climb() {
        return SkylinersConfig.AUTOPILOT_CLIMB.get();
    }

    @Override
    double cruise() {
        return SkylinersConfig.AUTOPILOT_CRUISE_SPEED.get();
    }

    @Override
    double radio(Level level, AutopilotBlockEntity autopilot, double radio) {
        return autopilot.gearRadio(level, radio);
    }
}
