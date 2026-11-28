package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.OrreryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class RocketDomeLimit implements RocketPiece {
    private static final double MARGIN = 0.5;
    private static final int LOOK_PAST = 2;
    private static final BlockState LIMIT = SkylinersRegistry.DOME_LIMIT.get().defaultBlockState();

    private final RocketLayout layout;

    RocketDomeLimit(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return layout.rooms() && SkylinersConfig.ROCKET_DOME.get();
    }

    @Override
    public void build() {
        int floor = layout.domeFloor();
        int mount = mountRow(floor);
        for (int y = floor + 1; y <= mount; y++) {
            row(y);
        }
    }

    private int mountRow(int floor) {
        for (int y = layout.height(); y > floor; y--) {
            if (layout.stateAt(0, y, 0).is(SkylinersRegistry.ORRERY.get())) {
                return y;
            }
        }
        return floor;
    }

    private void row(int y) {
        int out = (int) Math.ceil(layout.radius()) + LOOK_PAST;
        double sky = opening(y, out) - MARGIN;
        for (BlockPos at : BlockPos.betweenClosed(-out, y, -out, out, y, out)) {
            if (Math.hypot(at.getX(), at.getZ()) > sky && layout.isOpen(at.getX(), y, at.getZ()) && layout.inFrom(at.getX(), y, at.getZ(), 0)) {
                layout.set(at.getX(), y, at.getZ(), LIMIT);
            }
        }
    }

    private double opening(int y, int out) {
        double nearest = out;
        for (BlockPos at : BlockPos.betweenClosed(-out, y, -out, out, y, out)) {
            if (!layout.isOpen(at.getX(), y, at.getZ()) && !inTheOpen(layout.stateAt(at.getX(), y, at.getZ()))) {
                nearest = Math.min(nearest, OrreryBlockEntity.nearAxis(at.getX(), at.getZ()));
            }
        }
        return nearest;
    }

    private static boolean inTheOpen(BlockState state) {
        return state.is(SkylinersRegistry.ORRERY.get()) || state.is(Blocks.LIGHT);
    }
}
