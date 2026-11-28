package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

final class RocketGirders implements RocketPiece {
    private static final List<Integer> BARE = List.of(RocketObservationDeck.STORY);
    private static final int SHORTEST = 2;

    private final RocketLayout layout;

    RocketGirders(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return layout.rooms();
    }

    @Override
    public void build() {
        for (int story = 0; story < layout.floors().size(); story++) {
            if (!BARE.contains(story)) {
                ceiling(layout.storyTop(story));
            }
        }
    }

    private void ceiling(int y) {
        for (Direction way : Direction.Plane.HORIZONTAL) {
            List<BlockPos> run = run(way, y);
            BlockState girder = SkylinersRegistry.STEEL_GIRDER.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis());
            if (run.size() >= SHORTEST) {
                run.forEach(at -> layout.set(at.getX(), at.getY(), at.getZ(), girder));
            }
        }
    }

    private List<BlockPos> run(Direction way, int y) {
        List<BlockPos> run = new ArrayList<>();
        for (int out = RocketLayout.SHAFT + 1; out <= layout.reach(); out++) {
            BlockPos at = new BlockPos(0, y, 0).relative(way, out);
            if (!layout.isOpen(at.getX(), at.getY(), at.getZ())) {
                return skin(at) ? run : List.of();
            }
            run.add(at);
        }
        return List.of();
    }

    private boolean skin(BlockPos at) {
        return RocketLayout.skin(layout.stateAt(at.getX(), at.getY(), at.getZ()));
    }
}
