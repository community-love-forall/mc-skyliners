package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ShaftDecorBlock;
import dev.skyliners.block.ShaftDecorBlock.Along;
import dev.skyliners.block.ShaftDecorBlock.Kind;
import dev.skyliners.block.ShaftDecorBlock.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketShaftDecor implements RocketPiece {
    private static final int OUT = RocketLayout.SHAFT + 1;
    private static final int CORNER = RocketLayout.SHAFT;
    private static final int GLASS = CORNER - 1;
    private static final int LIFT_HALF = 1;
    private static final int BOARD_UP = 2;
    private static final int RING_UP = 2;
    private static final int GUARD_ROWS = 2;
    private static final int STRING_UP = 6;
    private static final int STRING_UNDER = 3;
    private static final int IVY_UNDER = 1;
    private static final int SHORTEST = 4;
    private static final double TIEBACK = 1.0 / 3;
    private static final int[] CORNERS = {-CORNER, CORNER};
    private static final int[] TUBES = {-CORNER, -GLASS, GLASS, CORNER};
    private static final Map<Integer, Kind> BY_STORY = Map.of(
        RocketEntry.STORY, Kind.ENTRY,
        RocketCargoHold.STORY, Kind.CARGO,
        RocketMess.STORY, Kind.MESS,
        RocketBunks.STORY, Kind.BUNKS,
        RocketGreenhouse.STORY, Kind.GREENHOUSE,
        RocketPool.STORY, Kind.POOL,
        RocketClub.STORY, Kind.CLUB,
        RocketLab.STORY, Kind.LAB,
        RocketObservationDeck.STORY, Kind.OBSERVATION);

    private final RocketLayout layout;

    RocketShaftDecor(RocketLayout layout) {
        this.layout = layout;
    }

    private record Face(Direction facing, int floor, int ceiling) {
    }

    private record Piece(int along, int y, Row row) {
    }

    @Override
    public boolean wanted() {
        return layout.rooms();
    }

    @Override
    public void build() {
        List<Integer> floors = layout.floors();
        for (int story = 0; story < floors.size(); story++) {
            Kind kind = BY_STORY.get(story);
            if (kind != null) {
                story(kind, story, floors.get(story));
            }
        }
    }

    private void story(Kind kind, int story, int floor) {
        int ceiling = RocketObservationDeck.ceilingOf(layout, story, floor, layout.storyTop(story) + 1);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            dress(new Face(facing, floor, ceiling), kind);
        }
    }

    private void dress(Face face, Kind kind) {
        switch (kind) {
            case ENTRY, MESS, LAB -> board(face, kind);
            case CARGO -> {
                guards(face);
                board(face, kind);
            }
            case BUNKS -> fairyLights(face);
            case GREENHOUSE -> ivy(face);
            case POOL -> lifeRing(face);
            case CLUB -> neon(face);
            case OBSERVATION -> curtains(face);
        }
    }

    private void board(Face face, Kind kind) {
        int low = face.floor() + BOARD_UP;
        if (!RocketPosters.inView(layout, face.facing(), low)) {
            return;
        }
        List<Piece> pieces = new ArrayList<>();
        for (int along = -GLASS; along <= GLASS; along++) {
            pieces.add(new Piece(along, low, Row.BOTTOM));
            pieces.add(new Piece(along, low + 1, Row.TOP));
        }
        lay(face, kind, pieces);
    }

    private void guards(Face face) {
        for (int along : CORNERS) {
            if (reach(face, along, face.floor() + GUARD_ROWS) == GUARD_ROWS) {
                column(face, Kind.CARGO, along, new Row[]{Row.BOTTOM, Row.TOP});
            }
        }
    }

    private void fairyLights(Face face) {
        int y = Math.min(face.floor() + STRING_UP, face.ceiling() - STRING_UNDER);
        List<Piece> pieces = new ArrayList<>();
        for (int along = -CORNER; along <= CORNER; along++) {
            pieces.add(new Piece(along, y, Row.TOP));
            pieces.add(new Piece(along, y - 1, Row.UPPER));
        }
        lay(face, Kind.BUNKS, pieces);
    }

    private void lifeRing(Face face) {
        int y = face.floor() + RING_UP;
        if (RocketPosters.inView(layout, face.facing(), y)) {
            lay(face, Kind.POOL, List.of(new Piece(0, y, Row.MIDDLE)));
        }
    }

    private void neon(Face face) {
        for (int along : TUBES) {
            int rows = reach(face, along, face.ceiling() - 1);
            if (rows >= SHORTEST) {
                column(face, Kind.CLUB, along, upRows(rows));
            }
        }
    }

    private void ivy(Face face) {
        int headed = framed(face, Kind.GREENHOUSE, face.ceiling() - 1 - IVY_UNDER, RocketShaftDecor::upRows);
        int y = face.floor() + headed - 1;
        for (int along = -GLASS; along <= GLASS && headed > 0; along++) {
            if (free(face, along, y)) {
                put(face, Kind.GREENHOUSE, new Piece(along, y, Row.UPPER));
            }
        }
    }

    private void curtains(Face face) {
        framed(face, Kind.OBSERVATION, face.ceiling() - 1, RocketShaftDecor::curtainRows);
    }

    private int framed(Face face, Kind kind, int highest, IntFunction<Row[]> named) {
        int rows = Math.min(reach(face, -CORNER, highest), reach(face, CORNER, highest));
        if (rows < SHORTEST) {
            return 0;
        }
        int headed = headed(face, rows);
        for (int along : CORNERS) {
            column(face, kind, along, named.apply(headed > 0 ? headed : rows));
        }
        for (int along = -GLASS; along <= GLASS && headed > 0; along++) {
            put(face, kind, new Piece(along, face.floor() + headed, Row.TOP));
        }
        return headed;
    }

    private int headed(Face face, int rows) {
        for (int tall = rows; tall >= SHORTEST; tall--) {
            if (acrossFree(face, face.floor() + tall)) {
                return tall;
            }
        }
        return 0;
    }

    private boolean acrossFree(Face face, int y) {
        for (int along = -GLASS; along <= GLASS; along++) {
            if (!free(face, along, y)) {
                return false;
            }
        }
        return true;
    }

    private static Row[] upRows(int rows) {
        Row[] named = new Row[rows];
        for (int row = 0; row < named.length; row++) {
            named[row] = row == 0 ? Row.BOTTOM : row == named.length - 1 ? Row.TOP : Row.MIDDLE;
        }
        return named;
    }

    private static Row[] curtainRows(int rows) {
        Row[] named = upRows(rows);
        int tie = (int) Math.max(1, Math.round((rows - 1) * TIEBACK));
        for (int row = 1; row < named.length - 1; row++) {
            named[row] = row < tie ? Row.LOWER : row == tie ? Row.MIDDLE : Row.UPPER;
        }
        return named;
    }

    private void column(Face face, Kind kind, int along, Row[] rows) {
        for (int row = 0; row < rows.length; row++) {
            put(face, kind, new Piece(along, face.floor() + 1 + row, rows[row]));
        }
    }

    private boolean lay(Face face, Kind kind, List<Piece> pieces) {
        if (!pieces.stream().allMatch(piece -> free(face, piece.along(), piece.y()))) {
            return false;
        }
        pieces.forEach(piece -> put(face, kind, piece));
        return true;
    }

    private void put(Face face, Kind kind, Piece piece) {
        BlockPos at = at(face, piece.along(), piece.y());
        BlockState state = SkylinersRegistry.SHAFT_DECOR.get().piece(kind, face.facing(), Along.of(piece.along()), piece.row());
        layout.set(at.getX(), at.getY(), at.getZ(), state);
    }

    private int reach(Face face, int along, int highest) {
        int rows = 0;
        while (face.floor() + 1 + rows <= highest && free(face, along, face.floor() + 1 + rows)) {
            rows++;
        }
        return rows;
    }

    private boolean free(Face face, int along, int y) {
        if (face.facing() == Direction.NORTH && Math.abs(along) <= LIFT_HALF) {
            return false;
        }
        BlockPos at = at(face, along, y);
        BlockPos behind = at.relative(face.facing().getOpposite());
        BlockState wall = layout.stateAt(behind.getX(), behind.getY(), behind.getZ());
        return layout.isOpen(at.getX(), y, at.getZ()) && layout.inside(at.getX(), y, at.getZ())
            && (wall.is(SkylinersRegistry.LIFT_GLASS.get()) || wall.is(SkylinersRegistry.STEEL_GIRDER.get()));
    }

    private static BlockPos at(Face face, int along, int y) {
        Direction facing = face.facing();
        Direction right = ShaftDecorBlock.right(facing);
        return new BlockPos(facing.getStepX() * OUT + right.getStepX() * along, y, facing.getStepZ() * OUT + right.getStepZ() * along);
    }
}
