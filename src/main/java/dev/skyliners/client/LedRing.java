package dev.skyliners.client;

import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.LedStripBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class LedRing {
    record Strip(BlockPos at, int walls, int glows, boolean ceiling, double along) {
        boolean runsAlong(Direction side) {
            return (walls & 1 << side.get2DDataValue()) != 0;
        }

        boolean glowsOn(Direction side) {
            return (glows & 1 << side.get2DDataValue()) != 0;
        }
    }

    private static final int RESCAN_TICKS = 100;
    private static final Map<LedPanelBlockEntity, LedRing> RINGS = new WeakHashMap<>();

    private final BoundingBox box;
    private final long found;
    private final List<Strip> strips;

    private LedRing(BoundingBox box, long found, List<Strip> strips) {
        this.box = box;
        this.found = found;
        this.strips = strips;
    }

    List<Strip> strips() {
        return strips;
    }

    static LedRing of(LedPanelBlockEntity panel, Level level, BoundingBox box) {
        LedRing ring = RINGS.get(panel);
        long now = level.getGameTime();
        if (ring == null || !ring.box.equals(box) || now - ring.found >= RESCAN_TICKS || now < ring.found) {
            ring = find(panel.getBlockPos(), level, box, panel.wedge(), now);
            RINGS.put(panel, ring);
        }
        return ring;
    }

    private static LedRing find(BlockPos panel, Level level, BoundingBox box, @Nullable LedPanelBlockEntity.Wedge wedge, long now) {
        List<BlockPos> found = new ArrayList<>();
        row(level, box, box.minY(), wedge, found);
        if (box.maxY() != box.minY()) {
            row(level, box, box.maxY(), wedge, found);
        }
        double middleX = wedge != null ? wedge.axis().getX() + 0.5 : (box.minX() + box.maxX() + 1) / 2.0;
        double middleZ = wedge != null ? wedge.axis().getZ() + 0.5 : (box.minZ() + box.maxZ() + 1) / 2.0;
        double radius = found.stream().mapToDouble(at -> Math.hypot(at.getX() + 0.5 - middleX, at.getZ() + 0.5 - middleZ)).average().orElse(1);
        int period = 2 * LedLights.CHASE_BAND;
        double length = Math.max(1, Math.round(2 * Math.PI * radius / period)) * period;
        List<Strip> strips = new ArrayList<>();
        for (BlockPos at : found) {
            double angle = Math.atan2(at.getZ() + 0.5 - middleZ, at.getX() + 0.5 - middleX) + Math.PI;
            strips.add(strip(level, at, panel, angle / (2 * Math.PI) * length));
        }
        return new LedRing(box, now, List.copyOf(strips));
    }

    private static void row(Level level, BoundingBox box, int y, @Nullable LedPanelBlockEntity.Wedge wedge, List<BlockPos> found) {
        for (BlockPos at : BlockPos.betweenClosed(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ())) {
            boolean ours = wedge == null || wedge.contains(at);
            if (ours && level.getBlockState(at).getBlock() instanceof LedStripBlock) {
                found.add(at.immutable());
            }
        }
    }

    private static Strip strip(Level level, BlockPos at, BlockPos panel, double along) {
        BlockState state = level.getBlockState(at);
        int walls = 0;
        int glows = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (LedStripBlock.runsAlong(state, side)) {
                walls |= 1 << side.get2DDataValue();
                BlockPos wall = at.relative(side);
                glows |= level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite()) ? 1 << side.get2DDataValue() : 0;
            }
        }
        return new Strip(at.subtract(panel), walls, glows, state.getValue(LedStripBlock.CEILING), along);
    }
}
