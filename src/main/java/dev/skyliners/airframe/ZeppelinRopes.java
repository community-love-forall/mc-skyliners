package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ClimbingRopeBlock;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinRopes {
    private static final int CAGE_FROM = 3;

    private ZeppelinRopes() {
    }

    static void foot(ZeppelinLayout layout, int x, int z) {
        BlockState catwalk = SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState();
        int walkway = layout.gangwayRow();
        layout.clear(x - 1, walkway + 1, z);
        layout.set(x, walkway, z, catwalk);
        layout.set(x + 1, walkway, z, catwalk);
    }

    static void cageRow(ZeppelinLayout layout, int x, int y, int z) {
        for (int across = x; across <= x + 1; across++) {
            cage(layout, across, y, z - 1);
            cage(layout, across, y, z + 1);
        }
        cage(layout, x + 1, y, z);
        if (y >= layout.gangwayRow() + CAGE_FROM) {
            cage(layout, x - 1, y, z);
        }
    }

    private static void cage(ZeppelinLayout layout, int x, int y, int z) {
        if (layout.isOpen(x, y, z) && layout.inHull(x, y, z)) {
            layout.set(x, y, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    static void rope(ZeppelinLayout layout, int x, int z, int top) {
        int foot = layout.gangwayRow() + 1;
        for (int y = foot; y <= top; y++) {
            layout.set(x, y, z, SkylinersRegistry.CLIMBING_ROPE.get().defaultBlockState().setValue(ClimbingRopeBlock.UP, y < top)
                .setValue(ClimbingRopeBlock.DOWN, y > foot));
        }
    }
}
