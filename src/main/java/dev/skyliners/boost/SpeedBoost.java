package dev.skyliners.boost;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Course;
import dev.skyliners.block.BoostButtonBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class SpeedBoost {
    private SpeedBoost() {
    }

    @Nullable
    public static Course.Steer steer(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, double heading) {
        if (!SkylinersConfig.SPEED_BOOST.get()) {
            return null;
        }
        for (BoostButtonBlockEntity button : BoostButtonBlockEntity.loaded(level)) {
            Course.Steer steer = AutopilotBlockEntity.zeppelinFraming(level, button.getBlockPos()) == autopilot ? button.steer(level, autopilot, heading) : null;
            if (steer != null) {
                return steer;
            }
        }
        return null;
    }
}
