package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.NavLightBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinSkyDeck implements ZeppelinPiece {
    private static final int SHAFT_RING = 9;
    private static final int ROPE_OUT = 2;
    private static final int DECK_HALF = 3;
    private static final int GANTRY_HEIGHT = 4;
    private static final int MAST_HEIGHT = 3;
    private static final int MAST_IN = 1;

    private final ZeppelinLayout layout;

    ZeppelinSkyDeck(ZeppelinLayout layout) {
        this.layout = layout;
    }

    static int station(ZeppelinLayout layout) {
        return (int) Math.floor(ringAt(SHAFT_RING) * layout.scale());
    }

    static int front(ZeppelinLayout layout) {
        return station(layout) - DECK_HALF;
    }

    static int floor(ZeppelinLayout layout) {
        int y = layout.axis() + (int) Math.ceil(RADIUS * layout.scale()) + GANTRY_HEIGHT;
        while (y > layout.axis() && layout.stateAt(0, y, station(layout)).isAir()) {
            y--;
        }
        return y;
    }

    static BlockPos beacon(ZeppelinLayout layout) {
        return new BlockPos(-DECK_HALF + MAST_IN, floor(layout) + MAST_HEIGHT + 1, station(layout) - DECK_HALF + MAST_IN);
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = station(layout);
        int walkway = layout.gangwayRow();
        int deck = deckRow(z, walkway);
        ZeppelinRopes.foot(layout, ROPE_OUT, z);
        deckFloor(z, deck, SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState());
        base(z, deck);
        for (int y = walkway + 1; y < deck; y++) {
            ZeppelinRopes.cageRow(layout, ROPE_OUT, y, z);
        }
        gantry(z, deck);
        ZeppelinRopes.rope(layout, ROPE_OUT, z, deck + GANTRY_HEIGHT - 1);
        mast(z, deck);
    }

    private int deckRow(int z, int walkway) {
        int y = walkway + 1;
        while (!layout.isOpen(0, y, z) || layout.inHull(0, y, z)) {
            y++;
        }
        return y;
    }

    private void deckFloor(int z, int deck, BlockState catwalk) {
        BlockState lamp = SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState();
        for (int x = -DECK_HALF; x <= DECK_HALF; x++) {
            for (int along = z - DECK_HALF; along <= z + DECK_HALF; along++) {
                boolean corner = Math.abs(x) == DECK_HALF && Math.abs(along - z) == DECK_HALF;
                layout.set(x, deck, along, corner ? lamp : catwalk);
            }
        }
        for (int at = -DECK_HALF; at <= DECK_HALF; at++) {
            layout.railAlong(-DECK_HALF, deck, z + at, Direction.WEST);
            layout.railAlong(DECK_HALF, deck, z + at, Direction.EAST);
            layout.railAlong(at, deck, z - DECK_HALF, Direction.NORTH);
            layout.railAlong(at, deck, z + DECK_HALF, Direction.SOUTH);
        }
    }

    private void base(int z, int deck) {
        for (BlockPos at : BlockPos.betweenClosed(-DECK_HALF, deck, z - DECK_HALF, DECK_HALF, deck, z + DECK_HALF)) {
            if (at.getX() != ROPE_OUT || at.getZ() != z) {
                layout.coverUnder(at.getX(), deck, at.getZ());
            }
        }
    }

    private void gantry(int z, int deck) {
        BlockState girder = SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState();
        for (int y = deck + 1; y < deck + GANTRY_HEIGHT; y++) {
            layout.set(ROPE_OUT - 1, y, z, girder);
            layout.set(ROPE_OUT + 1, y, z, girder);
        }
        for (int x = ROPE_OUT - 1; x <= ROPE_OUT + 1; x++) {
            layout.set(x, deck + GANTRY_HEIGHT, z, girder);
        }
    }

    private void mast(int z, int deck) {
        int x = -DECK_HALF + MAST_IN;
        int along = z - DECK_HALF + MAST_IN;
        for (int y = deck + 1; y <= deck + MAST_HEIGHT; y++) {
            layout.set(x, y, along, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
        layout.set(x, deck + MAST_HEIGHT + 1, along, SkylinersRegistry.NAV_LIGHT.get().defaultBlockState()
            .setValue(NavLightBlock.FACING, Direction.UP).setValue(NavLightBlock.KIND, NavLightBlock.Kind.BEACON));
    }
}
