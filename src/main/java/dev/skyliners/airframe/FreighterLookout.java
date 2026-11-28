package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.PassengerScreenBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.StandingWindowBlock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class FreighterLookout {
    private static final DyeColor[] SEATS = {DyeColor.ORANGE, DyeColor.BROWN};
    private static final int NOOK_SEATS = 3;
    private static final int LEG_ROOM = 1;
    private static final int PLANTER_IN = 1;
    private static final int WAY_PAST = 2;
    private static final int TUNNEL_REACH = 24;
    private static final int TIP_REACH = 16;
    private static final double PRONG_FROM = FreighterLayout.BULKHEAD * FreighterLayout.SCALE;

    private final HullLayout layout;
    private final int deck;
    private int seated;

    private FreighterLookout(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck, @Nullable BlockPos jetRelay) {
        if (!SkylinersConfig.FREIGHTER_PRONGS.get()) {
            return;
        }
        FreighterLookout lookout = new FreighterLookout(layout, deck);
        if (jetRelay == null) {
            lookout.byPortholes(Integer.MIN_VALUE);
            return;
        }
        lookout.nook(jetRelay);
        lookout.byPortholes(jetRelay.getZ() + FreighterEngineBays.HOUSING_ALONG);
    }

    private void byPortholes(int housing) {
        List<BlockPos> portholes = layout.cells.entrySet().stream()
            .filter(cell -> cell.getValue().is(SkylinersRegistry.PORTHOLE.get()) && cell.getValue().getValue(StandingWindowBlock.FACING) == Direction.WEST)
            .map(Map.Entry::getKey).filter(at -> at.getX() < 0 && -at.getZ() > PRONG_FROM && at.getZ() > housing).toList();
        for (BlockPos porthole : portholes) {
            BlockPos seat = new BlockPos(porthole.getX() + LEG_ROOM + 1, deck + 1, porthole.getZ());
            boolean room = clear(porthole.getX() + 1, porthole.getZ(), LEG_ROOM) && openColumn(seat.getX(), seat.getZ());
            if (room && clear(seat.getX() + 1, seat.getZ(), WAY_PAST)) {
                seat(seat, Direction.WEST);
            }
        }
    }

    private void nook(BlockPos jetRelay) {
        int fromZ = jetRelay.getZ() - FreighterEngineBays.HOUSING_ALONG - 1;
        int inner = tunnelEdge(fromZ);
        if (inner > 0) {
            return;
        }
        int tip = fromZ;
        while (tip > fromZ - TIP_REACH && standable(inner, deck + 1, tip - 1)) {
            tip--;
        }
        int outer = inner;
        while (standable(outer - 1, deck + 1, tip)) {
            outer--;
        }
        int middle = (inner + outer) / 2;
        int row = tip + LEG_ROOM + 1;
        Set<Integer> seats = new HashSet<>();
        for (int seat = 0; seat < NOOK_SEATS; seat++) {
            int x = middle + seat - NOOK_SEATS / 2;
            if (x > outer && x < inner && openColumn(x, row) && clear(x, row - LEG_ROOM, LEG_ROOM)) {
                seat(new BlockPos(x, deck + 1, row), Direction.NORTH);
                seats.add(x);
            }
        }
        if (openInside(middle, deck + 2, tip)) {
            layout.set(middle, deck + 2, tip, SkylinersRegistry.PASSENGER_SCREEN.get().defaultBlockState().setValue(PassengerScreenBlock.FACING, Direction.SOUTH));
        }
        planter(outer, 1, tip, seats, PlanterBlock.Plant.GREENERY);
        planter(inner, -1, tip, seats, PlanterBlock.Plant.FLOWERS);
    }

    private void seat(BlockPos at, Direction facing) {
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.BUSINESS_SEAT.get(), SEATS[seated++ % SEATS.length], facing);
        layout.set(at.getX(), at.getY(), at.getZ(), seat);
        layout.set(at.getX(), at.getY() + 1, at.getZ(), seat.setValue(CabinSeatBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void planter(int edge, int in, int z, Set<Integer> seats, PlanterBlock.Plant plant) {
        for (int step = 0; step <= PLANTER_IN; step++) {
            int x = edge + in * step;
            if (seats.contains(x)) {
                return;
            }
            if (openInside(x, deck + 1, z)) {
                layout.set(x, deck + 1, z, PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), plant, Direction.SOUTH));
                return;
            }
        }
    }

    private boolean clear(int x, int z, int across) {
        for (int step = 0; step < across; step++) {
            if (!standable(x + step, deck + 1, z) || !openInside(x + step, deck + 2, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean standable(int x, int y, int z) {
        return openInside(x, y, z) || layout.stateAt(x, y, z).is(SkylinersRegistry.LED_STRIP.get());
    }

    private boolean openColumn(int x, int z) {
        return openInside(x, deck + 1, z) && openInside(x, deck + 2, z);
    }

    private int tunnelEdge(int z) {
        for (int x = 0; x >= -TUNNEL_REACH; x--) {
            if (standable(x, deck + 1, z)) {
                return x;
            }
        }
        return 1;
    }

    private boolean openInside(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) < 0;
    }
}
