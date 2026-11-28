package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.beam.BeamPadBlock;
import dev.skyliners.beam.TractorBeamBlock;
import dev.skyliners.block.Mount;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterTractorBeam {
    private static final int CARGO_HOLD = 330;
    private static final int PAD_RIGHT = -2;
    private static final int PAD_ASTERN = -17;
    private static final int NUDGE = 3;
    private static final int CLEAR_OF_LEGS = 3;
    private static final int HEADROOM = 2;

    private FreighterTractorBeam() {
    }

    static void build(FreighterLayout layout, int deck) {
        if (!SkylinersConfig.FREIGHTER_TRACTOR_BEAM.get()) {
            return;
        }
        BlockPos meant = new BlockPos(PAD_RIGHT, deck, PAD_ASTERN);
        Iterable<BlockPos> near = BlockPos.betweenClosed(meant.offset(-NUDGE, 0, -NUDGE), meant.offset(NUDGE, 0, NUDGE));
        List<BlockPos> spots = StreamSupport.stream(near.spliterator(), false).map(BlockPos::immutable)
            .sorted(Comparator.comparingDouble(at -> at.distSqr(meant))).toList();
        for (BlockPos pad : spots) {
            BlockPos beam = padFits(layout, deck, pad) ? hangsUnder(layout, pad) : null;
            if (beam != null) {
                lay(layout, deck, pad, beam);
                return;
            }
        }
    }

    private static void lay(FreighterLayout layout, int deck, BlockPos pad, BlockPos beam) {
        layout.set(pad.getX(), deck, pad.getZ(), SkylinersRegistry.BEAM_PAD.get().defaultBlockState());
        for (int row = 1; row <= HEADROOM; row++) {
            layout.keepClear(pad.getX(), deck + row, pad.getZ());
        }
        BlockState hung = SkylinersRegistry.TRACTOR_BEAM.get().defaultBlockState().setValue(TractorBeamBlock.MOUNT, Mount.CEILING);
        layout.set(beam.getX(), beam.getY(), beam.getZ(), hung);
        FreighterExterior.pad(layout, beam, Direction.UP);
    }

    private static boolean padFits(HullLayout layout, int deck, BlockPos at) {
        boolean holdFloor = FreighterFloors.isRoomFloor(layout.stateAt(at.getX(), deck, at.getZ()));
        if (!holdFloor || !FreighterFurnishings.inRoom(CARGO_HOLD, at.above())) {
            return false;
        }
        for (int row = 1; row <= HEADROOM; row++) {
            if (!layout.isOpen(at.getX(), deck + row, at.getZ())) {
                return false;
            }
        }
        return clearToBelly(layout, deck, at);
    }

    private static boolean clearToBelly(HullLayout layout, int deck, BlockPos at) {
        for (int y = deck - 1; y >= 0; y--) {
            BlockState there = layout.stateAt(at.getX(), y, at.getZ());
            if (HullLayout.skin(there)) {
                return true;
            }
            if (!there.isAir()) {
                return false;
            }
        }
        return false;
    }

    @Nullable
    private static BlockPos hangsUnder(FreighterLayout layout, BlockPos pad) {
        boolean clear = FreighterLayout.feet().stream()
            .allMatch(foot -> Math.max(Math.abs(foot.right() - pad.getX()), Math.abs(foot.astern() - pad.getZ())) >= CLEAR_OF_LEGS);
        return clear ? FreighterExterior.underneath(layout, pad.getX(), pad.getZ()) : null;
    }
}
