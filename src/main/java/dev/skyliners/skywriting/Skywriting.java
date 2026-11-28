package dev.skyliners.skywriting;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Course;
import dev.skyliners.block.SkywritingBoardBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class Skywriting {
    private Skywriting() {
    }

    @Nullable
    public static Course.Steer steer(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, double heading) {
        if (!SkylinersConfig.SKYWRITING.get()) {
            return null;
        }
        for (SkywritingBoardBlockEntity board : SkywritingBoardBlockEntity.loaded(level)) {
            if (board.shape() != null && AutopilotBlockEntity.zeppelinFraming(level, board.getBlockPos()) == autopilot) {
                return board.steer(level, autopilot, middle, heading);
            }
        }
        return null;
    }
}
