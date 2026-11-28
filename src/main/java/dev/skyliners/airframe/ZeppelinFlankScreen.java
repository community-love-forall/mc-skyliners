package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FlankScreenBlock;
import dev.skyliners.block.PictureBoardBlock;
import dev.skyliners.block.PictureBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinFlankScreen implements ZeppelinPiece {
    private static final int PORT = 3;
    private static final int SOLID_IN = 3;
    private static final int SOLID_OUT = 1;

    private final ZeppelinLayout layout;

    ZeppelinFlankScreen(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.FLANK_SCREEN.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = layout.deckBack();
        int y = layout.upperDeckRow() + 1;
        BlockPos board = new BlockPos(-PORT, y, z);
        if (!layout.isOpen(board.getX(), y, z) || layout.isOpen(board.getX(), y - 1, z)) {
            return;
        }
        layout.set(board.getX(), y, z, SkylinersRegistry.PICTURE_BOARD.get().defaultBlockState().setValue(PictureBoardBlock.FACING, Direction.NORTH));
        BlockPos screens = new BlockPos(0, layout.axis(), FlankScreen.of(layout.hullSize()).front()).subtract(board);
        ZeppelinSize size = layout.hullSize();
        layout.fit(board, (blockEntity, rotation) -> {
            if (blockEntity instanceof PictureBoardBlockEntity picture) {
                picture.placeScreens(screens.rotate(rotation), rotation.rotate(Direction.SOUTH), size);
            }
        });
        solid(FlankScreen.of(size));
    }

    private void solid(FlankScreen place) {
        int reach = (int) Math.ceil(place.radius()) + SOLID_OUT;
        int axis = layout.axis();
        for (BlockPos at : BlockPos.betweenClosed(-reach, axis - reach, place.front(), reach, axis, place.front() + place.length())) {
            solidAt(at.getX(), at.getY(), at.getZ(), place);
        }
    }

    private void solidAt(int x, int y, int z, FlankScreen place) {
        double out = Math.abs(x);
        double up = y + 0.5 - layout.axis();
        double from = Math.hypot(out, up);
        if (x == 0 || from > place.radius() + SOLID_OUT || from < place.radius() - SOLID_IN || !place.covers(z + 0.5, out, up)
            || !layout.isOpen(x, y, z) || layout.inHull(x, y, z)) {
            return;
        }
        BlockState solid = FlankScreenBlock.under(SkylinersRegistry.FLANK_SCREEN.get().defaultBlockState(),
            x < 0 ? Direction.WEST : Direction.EAST, Math.atan2(-up, out), place.radius(), out - 0.5, y - layout.axis());
        if (solid != null) {
            layout.set(x, y, z, solid);
        }
    }
}
