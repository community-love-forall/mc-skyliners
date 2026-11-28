package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LightTone;
import dev.skyliners.block.SpacePoster;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterPaintings {
    private static final int UP = 2;
    private static final int IN_VIEW = 2;
    private static final int[] UPLIGHT_COLUMNS = {0, 1, -1, 2, -2};
    private static final List<Hung> HUNG = List.of(
        new Hung(SpacePoster.AIRLINER, Direction.NORTH, List.of(13, 16, 10, 19)),
        new Hung(SpacePoster.ZEPPELIN, Direction.NORTH, List.of(-18, -19, -17, -5)),
        new Hung(SpacePoster.ROCKET, Direction.SOUTH, List.of(-13, -16, -10, -19)));

    private record Hung(SpacePoster painting, Direction face, List<Integer> middles) {
    }

    private final HullLayout layout;
    private final int deck;

    private FreighterPaintings(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck) {
        if (SkylinersConfig.FLEET_PAINTINGS.get()) {
            FreighterPaintings paintings = new FreighterPaintings(layout, deck);
            HUNG.forEach(paintings::hang);
        }
    }

    private void hang(Hung hung) {
        for (int x : hung.middles()) {
            if (hangAt(hung.painting(), hung.face(), x)) {
                return;
            }
        }
    }

    private boolean hangAt(SpacePoster painting, Direction face, int x) {
        int row = deck + UP + painting.rowsUnderMiddle();
        return hangWhole(layout, deck, painting, new BlockPos(x, row, face.getStepZ()), face);
    }

    static boolean hangWhole(HullLayout layout, int deck, SpacePoster painting, BlockPos middle, Direction face) {
        Map<BlockPos, BlockState> pieces = SkylinersRegistry.SPACE_POSTER.get().pieces(painting, middle, face);
        boolean fits = inView(layout, middle, face)
            && pieces.keySet().stream().allMatch(at -> onWall(layout, at, face));
        if (fits) {
            pieces.forEach((at, piece) -> layout.set(at.getX(), at.getY(), at.getZ(), piece));
        }
        if (fits && middle.getY() - painting.rowsUnderMiddle() > deck + 1 && !uplight(layout, deck, middle, face)) {
            pictureLight(layout, middle.above(painting.rows() - painting.rowsUnderMiddle()), face);
        }
        return fits;
    }

    private static boolean uplight(HullLayout layout, int deck, BlockPos middle, Direction face) {
        Direction.Axis wall = face.getClockWise().getAxis();
        Direction along = Direction.fromAxisAndDirection(wall, Direction.AxisDirection.POSITIVE);
        for (int column : UPLIGHT_COLUMNS) {
            BlockPos at = middle.relative(along, column);
            if (layout.isOpen(at.getX(), deck + 1, at.getZ()) && !layout.isOpen(at.getX(), deck, at.getZ())) {
                layout.set(at.getX(), deck + 1, at.getZ(), SkylinersRegistry.FLOOR_LIGHT.get().defaultBlockState());
                return true;
            }
        }
        return false;
    }

    private static void pictureLight(HullLayout layout, BlockPos over, Direction face) {
        BlockPos behind = over.relative(face.getOpposite());
        if (layout.isOpen(over.getX(), over.getY(), over.getZ()) && !layout.isOpen(behind.getX(), behind.getY(), behind.getZ())) {
            layout.set(over.getX(), over.getY(), over.getZ(), SkylinersRegistry.WALL_LIGHT.get().shining(face, LightTone.WARM));
        }
    }

    private static boolean inView(HullLayout layout, BlockPos middle, Direction face) {
        for (int out = 1; out <= IN_VIEW; out++) {
            BlockPos before = middle.relative(face, out);
            if (!layout.isOpen(before.getX(), before.getY(), before.getZ())) {
                return false;
            }
        }
        return true;
    }

    private static boolean onWall(HullLayout layout, BlockPos at, Direction face) {
        BlockPos behind = at.relative(face.getOpposite());
        return layout.isOpen(at.getX(), at.getY(), at.getZ()) && !layout.isOpen(behind.getX(), behind.getY(), behind.getZ());
    }
}
