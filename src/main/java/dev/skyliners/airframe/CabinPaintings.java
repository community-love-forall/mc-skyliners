package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SpacePoster;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class CabinPaintings {
    private static final double BULKHEAD_REACH = 2.5;
    private static final List<Direction> ROUND = List.of(Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST);

    private final AirframeLayout layout;
    private final int floor;

    CabinPaintings(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    void apply() {
        if (!SkylinersConfig.FLEET_PAINTINGS.get()) {
            return;
        }
        hang(SpacePoster.ROCKET, divider(CabinFitOut.BUSINESS, -1));
        hang(SpacePoster.ZEPPELIN, divider(CabinFitOut.POOL, 1));
        hang(SpacePoster.FREIGHTER, divider(CabinFitOut.LOUNGE, -1));
    }

    private int divider(double[] room, int way) {
        int middle = (int) Math.round((room[0] + room[1]) / 2 * layout.scale());
        int reach = (int) Math.ceil(((room[1] - room[0]) / 2 + BULKHEAD_REACH) * layout.scale());
        for (int along = 0; along <= reach; along++) {
            if (CabinDividers.standsAt(layout, middle + way * along)) {
                return middle + way * along;
            }
        }
        return -1;
    }

    private void hang(SpacePoster painting, int bulkhead) {
        if (bulkhead < 0) {
            return;
        }
        for (int lowest = floor + 1; layout.inFuselage(0, lowest, bulkhead - 1); lowest++) {
            if (hangAt(painting, lowest, bulkhead)) {
                return;
            }
        }
    }

    private boolean hangAt(SpacePoster painting, int lowest, int bulkhead) {
        BlockPos middle = new BlockPos(0, lowest + painting.rowsUnderMiddle(), bulkhead - 1);
        Map<BlockPos, BlockState> pieces = SkylinersRegistry.SPACE_POSTER.get().pieces(painting, middle, Direction.NORTH);
        boolean fits = pieces.keySet().stream().allMatch(at -> layout.isOpen(at.getX(), at.getY(), at.getZ())
            && isBulkhead(at.getX(), at.getY(), bulkhead) && bulkheadRound(at, pieces.keySet(), bulkhead));
        if (fits) {
            pieces.forEach((at, piece) -> layout.set(at.getX(), at.getY(), at.getZ(), piece));
        }
        return fits;
    }

    private boolean bulkheadRound(BlockPos at, Set<BlockPos> painting, int bulkhead) {
        return ROUND.stream().map(at::relative).allMatch(next -> painting.contains(next) || isBulkhead(next.getX(), next.getY(), bulkhead));
    }

    private boolean isBulkhead(int x, int y, int z) {
        BlockState state = layout.stateAt(x, y, z);
        return state.is(SkylinersRegistry.CABIN_PARTITION.get()) || state.is(SkylinersRegistry.BULKHEAD_SIGN.get());
    }
}
