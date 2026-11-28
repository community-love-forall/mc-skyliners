package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SpacePoster;
import dev.skyliners.block.SpacePosterBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketPosters implements RocketPiece {
    private static final int UP = 2;
    private static final int IN_VIEW = 2;
    private static final Map<Integer, SpacePoster> BY_STORY = Map.of(
        0, SpacePoster.EARTHRISE,
        3, SpacePoster.SOLAR_SYSTEM,
        7, SpacePoster.BLACK_HOLE,
        8, SpacePoster.QUASAR);
    private static final List<Direction> FACES = List.of(Direction.SOUTH, Direction.EAST, Direction.WEST);

    private final RocketLayout layout;

    RocketPosters(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_POSTERS.get();
    }

    @Override
    public void build() {
        List<Integer> floors = layout.floors();
        for (Map.Entry<Integer, SpacePoster> hung : BY_STORY.entrySet()) {
            if (hung.getKey() < floors.size()) {
                hang(hung.getValue(), floors.get(hung.getKey()));
            }
        }
    }

    private void hang(SpacePoster poster, int floor) {
        for (Direction face : FACES) {
            Map<BlockPos, BlockState> pieces = pieces(poster, floor, face);
            if (pieces != null && inView(poster, floor, face)) {
                pieces.forEach((at, piece) -> layout.set(at.getX(), at.getY(), at.getZ(), piece));
                return;
            }
        }
    }

    private Map<BlockPos, BlockState> pieces(SpacePoster poster, int floor, Direction face) {
        Direction right = SpacePosterBlock.right(face);
        int out = RocketLayout.SHAFT + 1;
        int top = floor + UP + poster.rows() - 1;
        Map<BlockPos, BlockState> pieces = new HashMap<>();
        for (int piece = 0; piece < poster.columns() * poster.rows(); piece++) {
            int column = piece % poster.columns();
            int row = piece / poster.columns();
            int along = column - poster.columns() / 2;
            BlockPos at = new BlockPos(face.getStepX() * out + right.getStepX() * along, top - row, face.getStepZ() * out + right.getStepZ() * along);
            if (!fits(layout, at, face)) {
                return null;
            }
            pieces.put(at, SkylinersRegistry.SPACE_POSTER.get().piece(poster, face, column, row));
        }
        return pieces;
    }

    private boolean inView(SpacePoster poster, int floor, Direction face) {
        return inView(layout, face, floor + UP + poster.rows() / 2);
    }

    static boolean inView(RocketLayout layout, Direction face, int y) {
        for (int out = RocketLayout.SHAFT + 2; out <= RocketLayout.SHAFT + 1 + IN_VIEW; out++) {
            if (!layout.isOpen(face.getStepX() * out, y, face.getStepZ() * out)) {
                return false;
            }
        }
        return true;
    }

    static boolean fits(RocketLayout layout, BlockPos at, Direction face) {
        BlockPos behind = at.relative(face.getOpposite());
        return layout.isOpen(at.getX(), at.getY(), at.getZ()) && layout.inside(at.getX(), at.getY(), at.getZ())
            && !layout.isOpen(behind.getX(), behind.getY(), behind.getZ());
    }
}
