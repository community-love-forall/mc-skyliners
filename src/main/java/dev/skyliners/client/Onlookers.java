package dev.skyliners.client;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

final class Onlookers {
    private Onlookers() {
    }

    @Nullable
    static Player nearest(Level level, BlockPos pos, Vec3 from, double range) {
        Player nearest = null;
        double best = range * range;
        for (Player player : level.players()) {
            double distance = SableClient.toPlot(level, pos, player.getEyePosition(), false).distanceToSqr(from);
            if (!player.isSpectator() && distance < best) {
                nearest = player;
                best = distance;
            }
        }
        return nearest;
    }
}
