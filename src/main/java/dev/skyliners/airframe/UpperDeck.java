package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AisleCarpetBlock;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.ExitSignBlock;
import dev.skyliners.block.GalleyBlock;
import dev.skyliners.block.GalleyOvenBlock;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.PassengerScreenBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class UpperDeck {
    private static final int STANDING_ROOM = 2;
    private static final double WALKWAY = 1.0;
    private static final int LEAST_WALKWAY = 2;
    private static final int WELL = 2;
    private static final double STAIRWELL_ACROSS = 1.25;
    private static final double STAIRWELL_ALONG = 1.5;
    private static final int STAIRWELL_MOST_ACROSS = 4;
    private static final int STAIRWELL_LEAST = 3;
    private static final int WALL_SNAP = 2;
    private static final double AFT_STAIRS_TOP = CabinFitOut.GYM[1] - 1.0;
    private static final int PITCH = 3;
    private static final double SEATS_ACROSS = 1.5;
    private static final int EYES = 2;
    private static final int AISLE = 1;

    private final AirframeLayout layout;
    private final boolean furnished;
    private final int deck;
    private final int floor;
    private final int start;
    private int end;
    private final int firstAisle;
    private final int stairwellAcross;
    private final int stairwellAlong;
    private int businessFrom = 0;
    private int businessTo = -1;
    private final List<int[]> stairHeads = new ArrayList<>();

    private UpperDeck(AirframeLayout layout, boolean furnished) {
        this.layout = layout;
        this.furnished = furnished;
        this.deck = layout.upperDeckY();
        this.floor = layout.floorY();
        this.end = (int) Math.floor((CabinFitOut.LOUNGE[0] - 0.5) * layout.scale()) - 1;
        int from = layout.flightDeckBack() + 1;
        while (from <= end && standingRoomUnder(from) < STANDING_ROOM) {
            from++;
        }
        this.start = from;
        int aisle = start;
        while (aisle <= end && !layout.inDoorAisle(aisle)) {
            aisle++;
        }
        this.firstAisle = aisle;
        this.stairwellAcross = Math.clamp(Math.round(STAIRWELL_ACROSS * layout.scale()), STAIRWELL_LEAST, STAIRWELL_MOST_ACROSS);
        this.stairwellAlong = Math.max(STAIRWELL_LEAST, (int) Math.round(STAIRWELL_ALONG * layout.scale()));
    }

    @Nullable
    static UpperDeck lay(AirframeLayout layout, boolean furnished) {
        UpperDeck upper = new UpperDeck(layout, furnished);
        if (upper.deck - upper.floor - 1 <= STANDING_ROOM || upper.start > upper.end || !upper.openOver(0, upper.start)) {
            return null;
        }
        upper.floor();
        return upper;
    }

    private int standingRoomUnder(int z) {
        int y = deck - 1;
        while (y > floor && layout.isOpen(0, y, z)) {
            y--;
        }
        return deck - 1 - y;
    }

    private boolean openOver(int x, int z) {
        for (int y = deck; y <= deck + STANDING_ROOM; y++) {
            if (!layout.isOpen(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean whole(int z) {
        return !furnished || z < firstAisle && firstAisle - start >= stairwellAlong || z >= businessFrom && z <= businessTo;
    }

    private int railAt(int z) {
        int outer = layout.openHalfWidth(deck + STANDING_ROOM, z);
        int walkway = Math.max(LEAST_WALKWAY, (int) Math.round(WALKWAY * layout.scale()));
        int rail = Math.max(WELL + 1, outer - walkway);
        return rail < outer ? rail : -1;
    }

    private void floor() {
        BlockState panel = layout.palette().floor();
        for (int z = start; z <= end; z++) {
            if (!openOver(0, z)) {
                end = z - 1;
                return;
            }
            int inner = whole(z) ? 0 : railAt(z);
            if (inner < 0) {
                continue;
            }
            for (int x = inner, half = layout.openHalfWidth(deck, z); x <= half; x++) {
                layout.set(x, deck, z, panel);
                layout.set(-x, deck, z, panel);
            }
        }
    }

    List<int[]> stairHeads() {
        return stairHeads;
    }

    boolean walkwayBeside(int side, int z) {
        int x = layout.besideWall(side, deck + 1, z);
        return x != 0 && z >= start && z <= end && layout.isCabinFloor(x, deck, z);
    }

    void finish() {
        if (furnished) {
            business();
        }
        forward();
        aft();
        doorways();
        lights();
        rails();
    }

    private void business() {
        double scale = layout.scale();
        int front = (int) Math.floor((CabinFitOut.BUSINESS[0] - CabinFitOut.BULKHEAD_AHEAD) * scale);
        int aft = (int) Math.floor((CabinFitOut.BUSINESS[1] + CabinFitOut.POOL[0]) / 2 * scale);
        int from = front + WALL_SNAP + 1;
        int to = aft - WALL_SNAP - 1;
        for (int z = front + WALL_SNAP; z >= front - WALL_SNAP; z--) {
            if (CabinDividers.standsAt(layout, z)) {
                from = z + 1;
                break;
            }
        }
        for (int z = aft - WALL_SNAP; z <= aft + WALL_SNAP; z++) {
            if (CabinDividers.standsAt(layout, z)) {
                to = z - 1;
                break;
            }
        }
        if (to - from + 1 < PITCH + 2) {
            return;
        }
        BlockState panel = layout.palette().floor();
        for (int z = from; z <= to; z++) {
            for (int x = layout.besideWall(-1, deck, z); x <= layout.besideWall(1, deck, z); x++) {
                if (layout.isCabinFloor(x, deck, z)) {
                    continue;
                }
                hangUnder(x, z);
                if (layout.isOpen(x, deck, z)) {
                    layout.set(x, deck, z, panel);
                }
            }
        }
        businessFrom = from;
        businessTo = to;
    }

    private void hangUnder(int x, int z) {
        int top = deck;
        while (layout.isOpen(x, top, z) || hanging(x, top, z)) {
            top++;
        }
        BlockState light = null;
        for (int y = deck; y < top; y++) {
            if (layout.stateAt(x, y, z).is(SkylinersRegistry.PENDANT_LIGHT.get())) {
                light = layout.stateAt(x, y, z);
            }
            layout.set(x, y, z, Blocks.AIR.defaultBlockState());
        }
        if (light != null && layout.isOpen(x, deck - 1, z)) {
            layout.set(x, deck - 1, z, light);
        }
    }

    private boolean hanging(int x, int y, int z) {
        BlockState state = layout.stateAt(x, y, z);
        return state.is(SkylinersRegistry.LIGHT_CABLE.get()) || state.is(SkylinersRegistry.PENDANT_LIGHT.get());
    }

    private void forward() {
        int east = -(AirframeLayout.STEPS_HALF_WIDTH + 1);
        DeckStairs stairs = DeckStairs.round(layout, east, start, stairwellAcross, stairwellAlong);
        if (!stairs.fits()) {
            stairs = DeckStairs.round(layout, east, start, STAIRWELL_LEAST, STAIRWELL_LEAST);
        }
        if (stairs.fits()) {
            stairs.lay();
            stairHeads.add(new int[]{stairs.exitStation(), -1});
        }
    }

    private void aft() {
        int top = (int) Math.floor(AFT_STAIRS_TOP * layout.scale());
        int first = top - (deck - floor) + 1;
        if (top + 1 > end || first - 1 < start) {
            return;
        }
        int outer = layout.openHalfWidth(deck + STANDING_ROOM, top);
        for (int x = outer; x >= outer - 1 && x > WELL; x--) {
            DeckStairs stairs = DeckStairs.straight(layout, x, first, Direction.SOUTH);
            if (underWalkway(x, first, top + 1) && stairs.fits()) {
                stairs.lay();
                stairHeads.add(new int[]{top, 1});
                return;
            }
        }
    }

    private boolean underWalkway(int x, int from, int to) {
        for (int z = from; z <= to; z++) {
            for (int y = deck + 1; y <= deck + STANDING_ROOM; y++) {
                if (!layout.isOpen(x, y, z)) {
                    return false;
                }
            }
            if (!layout.isCabinFloor(x, deck, z)) {
                return false;
            }
        }
        return true;
    }

    private void doorways() {
        for (int z = start; z <= end; z++) {
            for (int side = -1; !whole(z) && side <= 1; side += 2) {
                doorway(side, z);
            }
        }
    }

    private void doorway(int side, int z) {
        int x = layout.besideWall(side, deck, z);
        for (; x != 0 && layout.isCabinFloor(x - side, deck, z) && onwards(x, z); x -= side) {
            for (int y = deck + 1; y <= deck + STANDING_ROOM; y++) {
                if (layout.stateAt(x, y, z).is(SkylinersRegistry.CABIN_PARTITION.get())) {
                    layout.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private boolean onwards(int x, int z) {
        return layout.isCabinFloor(x, deck, z - 1) && layout.isCabinFloor(x, deck, z + 1);
    }

    private void lights() {
        for (int z = start; z <= end; z++) {
            if (!whole(z) || Math.floorMod(z, AirframeLayout.LIGHT_SPACING) != 0) {
                continue;
            }
            for (int at : new int[]{z, z + 1, z - 1}) {
                if (whole(at) && layout.isCabinFloor(0, deck, at) && layout.isOpen(0, deck - 1, at) && layout.isOpen(0, deck + 1, at)) {
                    layout.set(0, deck, at, layout.palette().light());
                    break;
                }
            }
        }
    }

    private void rails() {
        int half = (int) Math.ceil(AirframeShape.WIDTH / 2 * layout.scale()) + 1;
        for (int z = start; z <= end; z++) {
            for (int x = -half; x <= half; x++) {
                if (!layout.isCabinFloor(x, deck, z)) {
                    continue;
                }
                railEdges(x, z);
            }
        }
    }

    private void railEdges(int x, int z) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (DeckStairs.dropsAway(layout, x + side.getStepX(), deck, z + side.getStepZ())) {
                DeckStairs.rail(layout, x, deck + 1, z, side);
            }
        }
    }

    void furnish() {
        galley();
        rows();
        BlockState carpet = CabinCarpetBlock.carpet(SkylinersRegistry.CABIN_CARPET.get(), DyeColor.LIGHT_GRAY);
        BlockState runner = CabinCarpetBlock.carpet(SkylinersRegistry.AISLE_CARPET.get(), DyeColor.LIGHT_GRAY);
        int half = (int) Math.ceil(AirframeShape.WIDTH / 2 * layout.scale()) + 1;
        for (int z = start; z <= end; z++) {
            for (int x = -half; whole(z) && x <= half; x++) {
                boolean aisle = Math.abs(x) == AISLE && z >= businessFrom && z <= businessTo;
                if (layout.isCabinFloor(x, deck, z) && layout.isOpen(x, deck + STANDING_ROOM, z)) {
                    layout.furnish(x, deck + 1, z, aisle ? runner.setValue(AisleCarpetBlock.FACING, x > 0 ? Direction.EAST : Direction.WEST) : carpet);
                }
            }
        }
        exitSigns();
    }

    private void galley() {
        if (firstAisle - start < stairwellAlong) {
            return;
        }
        int x = room(start);
        if (x < 2 || !layout.isCabinFloor(x, deck, start) || !layout.isCabinFloor(x, deck, start + 1)) {
            return;
        }
        layout.furnish(x, deck + 1, start, SkylinersRegistry.GALLEY.get().defaultBlockState().setValue(GalleyBlock.FACING, Direction.WEST));
        layout.furnish(x, deck + 1, start + 1, SkylinersRegistry.GALLEY_STOWAGE.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, Direction.WEST));
        if (layout.isCabinFloor(x, deck, start + 2)) {
            layout.furnish(x, deck + 1, start + 2, SkylinersRegistry.GALLEY_OVEN.get().defaultBlockState().setValue(GalleyOvenBlock.FACING, Direction.WEST));
        }
    }

    private void rows() {
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.ECONOMY_SEAT.get(), DyeColor.LIGHT_BLUE, Direction.NORTH);
        int across = Math.max(1, (int) Math.round(SEATS_ACROSS * layout.scale()));
        TreeMap<Integer, Set<Integer>> rows = new TreeMap<>();
        for (int z = businessFrom + 1; z + 1 < businessTo; z += PITCH) {
            int outer = Math.min(room(z), room(z + 1));
            for (int x = AISLE + 1; x < AISLE + 1 + across && x < outer; x++) {
                for (int side : new int[]{1, -1}) {
                    seatAt(side * x, z, seat, rows);
                }
            }
        }
        BlockState screen = SkylinersRegistry.PASSENGER_SCREEN.get().defaultBlockState().setValue(PassengerScreenBlock.FACING, Direction.SOUTH);
        rows.forEach((z, seats) -> seatBackScreens(rows, z, seats, screen));
    }

    private void seatAt(int at, int z, BlockState seat, TreeMap<Integer, Set<Integer>> rows) {
        if (!layout.isCabinFloor(at, deck, z) || !layout.isCabinFloor(at, deck, z + 1) || !layout.isOpen(at, deck + 1, z + 1)) {
            return;
        }
        if (layout.seat(at, deck + 1, z, seat)) {
            rows.computeIfAbsent(z, ignored -> new TreeSet<>()).add(at);
        }
    }

    private void seatBackScreens(TreeMap<Integer, Set<Integer>> rows, int z, Set<Integer> seats, BlockState screen) {
        Set<Integer> behind = rows.get(z + PITCH);
        for (int x : seats) {
            if (behind != null && behind.contains(x)) {
                layout.furnish(x, deck + EYES, z + 1, screen);
            }
        }
    }

    private int room(int z) {
        return Math.min(-layout.besideWall(-1, deck + STANDING_ROOM, z), layout.besideWall(1, deck + STANDING_ROOM, z));
    }

    private void exitSigns() {
        int y = deck + 1 + STANDING_ROOM;
        for (int[] head : stairHeads) {
            int side = head[1];
            for (int z : new int[]{head[0], head[0] + 1, head[0] - 1}) {
                int x = layout.besideWall(side, y, z);
                if (x != 0 && layout.isOpen(x, y, z) && layout.isPlainHull(x + side, y, z) && layout.isOpen(x, y - 1, z)) {
                    layout.set(x, y, z, SkylinersRegistry.EXIT_SIGN.get().defaultBlockState()
                        .setValue(ExitSignBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST));
                    break;
                }
            }
        }
    }
}
