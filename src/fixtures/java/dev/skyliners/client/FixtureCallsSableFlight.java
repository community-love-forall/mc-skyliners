package dev.skyliners.client;

import dev.skyliners.compat.SableFlight;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

public final class FixtureCallsSableFlight {
    private FixtureCallsSableFlight() {
    }

    public static boolean inside(BlockEntity blockEntity, Vec3 point) {
        return SableFlight.withinHull(blockEntity, point);
    }
}
