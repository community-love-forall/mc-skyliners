package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.EngineFlames;
import dev.skyliners.airframe.Thrusters;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

final class FreighterPlumes {
    private static final double SHOWN_UNDER = 16;
    private static final double LEFT_OUT_OVER = 20;
    private static final List<Direction> UP = List.of(Direction.UP);
    private static final int MAINS = 6;
    private static final List<Integer> MAINS_WITHOUT = List.of(1, 4);

    private boolean shown;
    private boolean known;

    void tick(ServerLevel level, BlockPos origin, List<List<BlockPos>> clusters, List<BlockPos> mains, double radio) {
        boolean hidden = known && !shown;
        boolean wanted = radio < (hidden ? SHOWN_UNDER : LEFT_OUT_OVER);
        if (known && shown == wanted) {
            return;
        }
        boolean every = SkylinersConfig.FREIGHTER_EVERY_PLUME.get();
        if (!known) {
            plumeMains(level, origin, mains, every);
        }
        known = true;
        shown = wanted;
        for (List<BlockPos> cluster : clusters) {
            for (int at = 0; at < cluster.size(); at++) {
                boolean trails = wanted && (every || at == 0);
                Thrusters.plume(level, origin.offset(cluster.get(at)), trails ? EngineFlames.PROPULSION_PLUME : EngineFlames.NONE, UP);
            }
        }
    }

    private static void plumeMains(ServerLevel level, BlockPos origin, List<BlockPos> mains, boolean every) {
        for (int main = 0; main < mains.size(); main++) {
            boolean trails = every || mains.size() != MAINS || !MAINS_WITHOUT.contains(main);
            Thrusters.plume(level, origin.offset(mains.get(main)), trails ? EngineFlames.PROPULSION_PLUME : EngineFlames.NONE,
                Direction.Plane.HORIZONTAL);
        }
    }
}
