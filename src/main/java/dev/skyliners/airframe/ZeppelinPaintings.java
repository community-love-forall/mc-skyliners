package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SpacePoster;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinPaintings implements ZeppelinPiece {
    private static final int UP = 2;
    private static final int WIDE_WALL_REACH = 11;
    private static final int NARROW_WALL_REACH = 7;
    private static final List<Wall> WALLS = List.of(
        new Wall(WIDE_WALL_REACH, List.of(new Hung(SpacePoster.AIRLINER, -8), new Hung(SpacePoster.FREIGHTER, 0), new Hung(SpacePoster.ROCKET, 8))),
        new Wall(NARROW_WALL_REACH, List.of(new Hung(SpacePoster.AIRLINER, -4), new Hung(SpacePoster.ROCKET, 4))));

    private record Wall(int reach, List<Hung> hung) {
    }

    private record Hung(SpacePoster painting, int across) {
    }

    private final ZeppelinLayout layout;

    ZeppelinPaintings(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return options.furnished() && SkylinersConfig.FLEET_PAINTINGS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        for (Wall wall : WALLS) {
            if (put(wall)) {
                return;
            }
        }
    }

    private boolean put(Wall wall) {
        int front = layout.deckFront();
        int floor = layout.upperDeckRow();
        List<BlockPos> panels = panels(wall.reach(), front - 1, floor, ceiling(floor, front));
        List<Map<BlockPos, BlockState>> paintings = wall.hung().stream().map(hung -> pieces(hung, front, floor)).toList();
        if (!panels.stream().allMatch(this::open) || !paintings.stream().allMatch(pieces -> pieces.keySet().stream().allMatch(this::open))) {
            return false;
        }
        BlockState panel = SkylinersRegistry.CABIN_PARTITION.get().defaultBlockState();
        panels.forEach(at -> layout.set(at.getX(), at.getY(), at.getZ(), panel));
        paintings.forEach(pieces -> pieces.forEach((at, piece) -> layout.set(at.getX(), at.getY(), at.getZ(), piece)));
        return true;
    }

    private static List<BlockPos> panels(int reach, int z, int floor, int ceiling) {
        return BlockPos.betweenClosedStream(-reach, floor, z, reach, ceiling, z).map(BlockPos::immutable).toList();
    }

    private int ceiling(int floor, int z) {
        int row = floor + 1;
        while (open(new BlockPos(0, row, z))) {
            row++;
        }
        return row;
    }

    private static Map<BlockPos, BlockState> pieces(Hung hung, int z, int floor) {
        BlockPos middle = new BlockPos(hung.across(), floor + UP + hung.painting().rowsUnderMiddle(), z);
        return SkylinersRegistry.SPACE_POSTER.get().pieces(hung.painting(), middle, Direction.SOUTH);
    }

    private boolean open(BlockPos at) {
        return layout.isOpen(at.getX(), at.getY(), at.getZ()) && layout.inHull(at.getX(), at.getY(), at.getZ());
    }
}
