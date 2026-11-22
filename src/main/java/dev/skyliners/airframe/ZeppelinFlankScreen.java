package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FlankScreenBlock;
import dev.skyliners.block.PictureBoardBlock;
import dev.skyliners.block.PictureBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The flank screens (see {@link FlankScreen}) and the picture board that chooses what they show (see
 * {@link PictureBoardBlock}), standing on the upper deck's floor at its aft end, to port, looking forward along the
 * promenade. The board draws the screens, so it is told as it is built where they are from it. It stands on the floor
 * face to face, so it is assembled with the zeppelin, and holds nothing up. The screens are solid with invisible blocks
 * laid in the air between the cover and them (see {@link FlankScreenBlock}), each against the cover or another of
 * them face to face; laid before her lights and dress, they keep the places under the screens, so nothing outside her
 * stands through a screen.
 */
final class ZeppelinFlankScreen implements ZeppelinPiece {
    /** How far to port of the hull's middle the board stands, in blocks. */
    private static final int PORT = 3;
    /**
     * How far inside the screens' radius their solid blocks are looked for, in blocks: past the cover, cut back from
     * the hull's curve under them, and the block inward of the outermost that each reaches into.
     */
    private static final int SOLID_IN = 3;
    /** How far outside the screens' radius they are looked for, in blocks: those the screens' surface just touches. */
    private static final int SOLID_OUT = 1;

    private final ZeppelinLayout layout;

    ZeppelinFlankScreen(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.FLANK_SCREEN.get();
    }

    /** At every size, the screens laid where each size has room for them (see {@link FlankScreen}). */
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

    /** What the screens are solid with, on both flanks, wherever the air between the cover and them is open. */
    private void solid(FlankScreen place) {
        int reach = (int) Math.ceil(place.radius()) + SOLID_OUT;
        int axis = layout.axis();
        for (BlockPos at : BlockPos.betweenClosed(-reach, axis - reach, place.front(), reach, axis, place.front() + place.length())) {
            solidAt(at.getX(), at.getY(), at.getZ(), place);
        }
    }

    /** The solid block at a place outside the hull under a screen, where the screen's surface passes near it. */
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
