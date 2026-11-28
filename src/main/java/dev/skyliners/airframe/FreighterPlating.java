package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ShellBlock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterPlating {
    private static final double PAST_BULKHEAD = 1;
    private static final double CLEAR_OF_PASSAGES = 2;
    private static final int SEAM_EVERY = 30;
    private static final double SEAM_WIDTH = 1;
    private static final Set<Integer> DARK_SECTORS = Set.of(1, 4, 7, 10);
    private static final int PATCHED_ONE_IN = 17;
    private static final int ENGINES_FROM = 150;
    private static final int ENGINES_TO = 210;
    private static final int[] MIXING = {73856093, 19349663, 83492791};

    private FreighterPlating() {
    }

    static void build(FreighterLayout layout) {
        if (!SkylinersConfig.FREIGHTER_PLATING.get()) {
            return;
        }
        BlockState cover = SkylinersRegistry.FREIGHTER_COVER.get().defaultBlockState();
        for (Map.Entry<BlockPos, BlockState> cell : List.copyOf(layout.cells.entrySet())) {
            BlockState plate = cell.getValue().is(cover.getBlock()) && unseen(cell.getKey()) ? plate(cell.getKey()) : null;
            if (plate != null) {
                BlockPos at = cell.getKey();
                layout.set(at.getX(), at.getY(), at.getZ(), ShellBlock.withShape(plate, ShellBlock.shape(cell.getValue())));
            }
        }
    }

    static boolean unseen(BlockPos at) {
        double bulkhead = FreighterLayout.BULKHEAD * FreighterLayout.SCALE;
        return Math.hypot(at.getX(), at.getZ()) > bulkhead + PAST_BULKHEAD && passageDepth(at) > CLEAR_OF_PASSAGES;
    }

    private static double passageDepth(BlockPos at) {
        double scale = FreighterLayout.SCALE;
        double least = Double.MAX_VALUE;
        for (FreighterShape.Part part : List.of(FreighterShape.Part.TUBE, FreighterShape.Part.POD, FreighterShape.Part.PRONG)) {
            least = Math.min(least, FreighterShape.depth(part, at.getX() / scale, (at.getY() + 0.5) / scale, at.getZ() / scale) * scale);
        }
        return least;
    }

    @Nullable
    private static BlockState plate(BlockPos at) {
        double scale = FreighterLayout.SCALE;
        FreighterShape.Part part = FreighterShape.nearest(at.getX() / scale, (at.getY() + 0.5) / scale, at.getZ() / scale);
        double bearing = Math.toDegrees(Math.atan2(at.getX(), -at.getZ()));
        double round = (bearing + 360) % 360;
        int rimFoot = (int) Math.round((FreighterShape.MIDDLE - FreighterShape.RIM_HALF) * scale);
        boolean underEngines = at.getY() == rimFoot && round >= ENGINES_FROM && round <= ENGINES_TO;
        if (part == FreighterShape.Part.COLLAR || underEngines) {
            return SkylinersRegistry.HAZARD_PLATE.get().defaultBlockState();
        }
        double offSeam = Math.abs(round - SEAM_EVERY * Math.round(round / SEAM_EVERY));
        if (Math.toRadians(offSeam) * Math.hypot(at.getX(), at.getZ()) < SEAM_WIDTH / 2) {
            return SkylinersRegistry.HULL_PLATE_RIVETED.get().defaultBlockState();
        }
        if (DARK_SECTORS.contains((int) (round / SEAM_EVERY))) {
            return SkylinersRegistry.HULL_PLATE_DARK.get().defaultBlockState();
        }
        int mixed = at.getX() * MIXING[0] ^ at.getY() * MIXING[1] ^ at.getZ() * MIXING[2];
        return Math.floorMod(mixed, PATCHED_ONE_IN) == 0 ? SkylinersRegistry.HULL_PLATE_PATCHED.get().defaultBlockState() : null;
    }
}
