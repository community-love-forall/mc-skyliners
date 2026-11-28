package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedPanelBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterFloors {
    private static final int ROOM_TURN = 60;
    private static final List<Floor> FLOORS = List.of(
        new Floor(330, SkylinersRegistry.FLIGHT_DECK::get, true),
        new Floor(30, SkylinersRegistry.POOL_DECK_TILE::get, false),
        new Floor(90, SkylinersRegistry.GYM_FLOOR::get, false),
        new Floor(150, SkylinersRegistry.ENGINE_GRATING::get, false),
        new Floor(270, SkylinersRegistry.DANCE_FLOOR::get, false));
    private static final int LINES_APART = 4;

    private record Floor(int from, Supplier<? extends Block> block, boolean lined) {
    }

    private FreighterFloors() {
    }

    static void build(HullLayout layout, int deck, int reach, int ahead) {
        if (!SkylinersConfig.FREIGHTER_FINISHES.get()) {
            return;
        }
        int across = 2 * reach + 1;
        int along = reach - ahead + 1;
        for (Floor floor : FLOORS) {
            LedPanelBlockEntity.Wedge room = new LedPanelBlockEntity.Wedge(BlockPos.ZERO, floor.from(), floor.from() + ROOM_TURN);
            Block plain = floor.block().get();
            for (int block = 0; block < across * along; block++) {
                lay(layout, room, new BlockPos(block / along - reach, deck, block % along + ahead), plain, floor.lined());
            }
        }
    }

    static boolean isRoomFloor(BlockState state) {
        return state.is(SkylinersRegistry.FLIGHT_DECK_STRIPE.get())
            || FLOORS.stream().anyMatch(floor -> state.is(floor.block().get()));
    }

    private static void lay(HullLayout layout, LedPanelBlockEntity.Wedge room, BlockPos at, Block floor, boolean lined) {
        boolean inRoom = Math.hypot(at.getX(), at.getZ()) >= FreighterLayout.CORRIDOR && room.contains(at);
        if (!inRoom || !layout.stateAt(at.getX(), at.getY(), at.getZ()).is(SkylinersRegistry.CABIN_FLOOR.get())) {
            return;
        }
        boolean line = lined && Math.floorMod(at.getX(), LINES_APART) == 0;
        Block laid = line ? SkylinersRegistry.FLIGHT_DECK_STRIPE.get() : floor;
        layout.set(at.getX(), at.getY(), at.getZ(), laid.defaultBlockState());
    }
}
