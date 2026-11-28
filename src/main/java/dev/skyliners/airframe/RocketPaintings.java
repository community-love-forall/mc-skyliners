package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SpacePoster;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketPaintings implements RocketPiece {
    private static final int UP = 3;
    private static final List<Integer> STORIES = List.of(RocketEntry.STORY, RocketCargoHold.STORY);
    private static final List<Hung> HUNG = List.of(
        new Hung(SpacePoster.AIRLINER, Direction.EAST, STORIES),
        new Hung(SpacePoster.ZEPPELIN, Direction.WEST, STORIES),
        new Hung(SpacePoster.FREIGHTER, Direction.EAST, List.of(RocketPool.STORY)));

    private record Hung(SpacePoster painting, Direction face, List<Integer> stories) {
    }

    private final RocketLayout layout;

    RocketPaintings(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.FLEET_PAINTINGS.get();
    }

    @Override
    public void build() {
        HUNG.forEach(this::hang);
    }

    private void hang(Hung hung) {
        List<Integer> floors = layout.floors();
        for (int story : hung.stories()) {
            if (story < floors.size() && hangOver(hung.painting(), hung.face(), floors.get(story))) {
                return;
            }
        }
    }

    private boolean hangOver(SpacePoster painting, Direction face, int floor) {
        int out = RocketLayout.SHAFT + 1;
        int row = floor + UP + painting.rowsUnderMiddle();
        BlockPos middle = new BlockPos(face.getStepX() * out, row, face.getStepZ() * out);
        Map<BlockPos, BlockState> pieces = SkylinersRegistry.SPACE_POSTER.get().pieces(painting, middle, face);
        boolean fits = RocketPosters.inView(layout, face, row) && pieces.keySet().stream().allMatch(at -> RocketPosters.fits(layout, at, face));
        if (fits) {
            pieces.forEach((at, piece) -> layout.set(at.getX(), at.getY(), at.getZ(), piece));
        }
        return fits;
    }
}
