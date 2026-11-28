package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LightStripBlock;
import dev.skyliners.block.OverheadBinBlock;
import java.util.function.DoublePredicate;
import net.minecraft.core.Direction;

final class CabinLining {
    private static final int LOCKERS = 5;
    private static final int STRIP = 6;
    private static final int MIN_HEADROOM = 8;
    private static final int MIN_HALF_WIDTH = 3;

    private final AirframeLayout layout;
    private final int floor;

    CabinLining(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    void apply(DoublePredicate lockersAt, int fromZ, int toZ) {
        for (int z = Math.max(fromZ, lastUnderFlightDeck(toZ) + 1); z <= toZ; z++) {
            int ceiling = layout.ceiling(0, z);
            if (ceiling >= floor + MIN_HEADROOM || layout.onDeck(0, ceiling + 1, z) && ceiling >= floor + LOCKERS) {
                line(z, lockersAt);
            }
        }
    }

    private int lastUnderFlightDeck(int toZ) {
        int last = -1;
        for (int z = 0; z <= toZ; z++) {
            int over = layout.ceiling(0, z) + 1;
            if (layout.isCabinFloor(0, over, z) && !layout.onDeck(0, over, z)) {
                last = z;
            }
        }
        return last;
    }

    void line(int z, DoublePredicate lockersAt) {
        double metres = (z + 0.5) / layout.scale();
        boolean lockers = metres <= AirframeShape.TAIL_START && lockersAt.test(metres);
        for (int side : new int[]{1, -1}) {
            int lockerX = layout.besideWall(side, floor + LOCKERS, z);
            if (Math.abs(lockerX) < MIN_HALF_WIDTH) {
                continue;
            }
            Direction wall = side > 0 ? Direction.EAST : Direction.WEST;
            if (lockers) {
                layout.furnish(lockerX, floor + LOCKERS, z,
                    SkylinersRegistry.OVERHEAD_BIN.get().defaultBlockState().setValue(OverheadBinBlock.FACING, wall.getOpposite()));
            }
            layout.furnish(layout.besideWall(side, floor + STRIP, z), floor + STRIP, z,
                SkylinersRegistry.LIGHT_STRIP.get().defaultBlockState().setValue(LightStripBlock.FACING, wall));
        }
    }
}
