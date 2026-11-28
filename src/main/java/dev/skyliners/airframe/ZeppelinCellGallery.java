package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinCellGallery implements ZeppelinPiece {
    private static final int FULL_CELL = 7;
    private static final int HALF_CELL = 8;
    private static final int ROPE_OUT = 2;
    private static final int GALLERY_RISE = 4;
    private static final int GANTRY_HEIGHT = 4;

    private final ZeppelinLayout layout;
    private final int cell;

    ZeppelinCellGallery(ZeppelinLayout layout) {
        this.layout = layout;
        this.cell = switch (layout.hullSize()) {
            case HALF -> HALF_CELL;
            case FULL -> FULL_CELL;
        };
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = (int) Math.floor(layout.balloon(cell).middle() * layout.scale());
        int walkway = layout.gangwayRow();
        int gallery = gasFloor(z, walkway) + GALLERY_RISE;
        ZeppelinRopes.foot(layout, ROPE_OUT, z);
        for (int y = walkway + 1; !layout.inCell(cell, ROPE_OUT, y, z); y++) {
            ZeppelinRopes.cageRow(layout, ROPE_OUT, y, z);
        }
        galleryFloor(z, gallery, SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState());
        gantry(z, gallery);
        ZeppelinRopes.rope(layout, ROPE_OUT, z, gallery + GANTRY_HEIGHT - 1);
    }

    private int gasFloor(int z, int walkway) {
        int y = walkway + 1;
        while (!layout.inGas(cell, ROPE_OUT, y, z)) {
            y++;
        }
        return y;
    }

    private void galleryFloor(int z, int gallery, BlockState catwalk) {
        BlockState lamp = SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState();
        for (int x = ROPE_OUT - 1; x <= ROPE_OUT + 1; x++) {
            for (int along = z - 1; along <= z + 1; along++) {
                layout.set(x, gallery, along, x != ROPE_OUT && along != z ? lamp : catwalk);
            }
        }
        for (int at = -1; at <= 1; at++) {
            layout.railAlong(ROPE_OUT - 1, gallery, z + at, Direction.WEST);
            layout.railAlong(ROPE_OUT + 1, gallery, z + at, Direction.EAST);
            layout.railAlong(ROPE_OUT + at, gallery, z - 1, Direction.NORTH);
            layout.railAlong(ROPE_OUT + at, gallery, z + 1, Direction.SOUTH);
        }
        post(ROPE_OUT - 1, gallery, z);
        post(ROPE_OUT + 1, gallery, z);
    }

    private void post(int x, int gallery, int z) {
        for (int y = gallery - 1; layout.inGas(cell, x, y, z); y--) {
            layout.set(x, y, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
    }

    private void gantry(int z, int gallery) {
        BlockState girder = SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState();
        for (int y = gallery + 1; y < gallery + GANTRY_HEIGHT; y++) {
            layout.set(ROPE_OUT, y, z - 1, girder);
            layout.set(ROPE_OUT, y, z + 1, girder);
        }
        for (int along = z - 1; along <= z + 1; along++) {
            layout.set(ROPE_OUT, gallery + GANTRY_HEIGHT, along, girder);
        }
    }
}
