package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AwningBlock;
import dev.skyliners.block.CabinRailBlock;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.GymFloorBlock;
import dev.skyliners.block.GymRingsBlock;
import dev.skyliners.block.HideAndSeekButtonBlock;
import dev.skyliners.block.LightStripBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.RungLadderBlock;
import dev.skyliners.block.SpringboardBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;

final class CabinDecor {
    private static final double PLATFORM_METRES = 3.0;
    private static final int TOWER_X = -1;
    private static final int PLATFORM_DEPTH = 2;
    private static final int PLATFORM_HEADROOM = 2;
    private static final int BOUNCE_ROOM = 5;
    private static final int MIN_DEPTH = 3;
    private static final double STARLIGHT_METRES = 3.5;
    private static final int STARLIGHT_HEADROOM = 6;
    private static final int MAIN_WINDOWS_TOP = 3;
    private static final List<PlanterBlock.Plant> SHELF_PLANTS = List.of(PlanterBlock.Plant.FLOWERS, PlanterBlock.Plant.GREENERY);
    private static final int SHELF_PLANTER_GAP = 2;
    private static final int BAR_BLOSSOM_SPACING = 4;
    private static final int PLANTER_SPACING = 4;
    private static final int BLOSSOM_CLEARANCE = 4;
    private static final int BAMBOO_FROM_DOOR = 3;
    private static final int TRUSS_INSET = 2;
    private static final int TRUSS_LEAST_HALF_WIDTH = 3;
    private static final int TRUSS_CLEARANCE = 8;
    private static final int RINGS_FROM_WALL = 2;
    private static final double RINGS_METRES = 1.5;
    private static final int RINGS_LOWEST = 3;
    private static final int BANNER_SPACING = 4;
    private static final int SEEK_BUTTON_X = 2;

    private final AirframeLayout layout;
    private final int floor;

    CabinDecor(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    void apply() {
        highDive();
        starlightCeiling();
        gymHall();
        greenery();
    }

    private int from(double[] zone) {
        return (int) Math.ceil(zone[0] * layout.scale());
    }

    private int to(double[] zone) {
        return (int) Math.floor(zone[1] * layout.scale());
    }

    private boolean isWater(int x, int y, int z) {
        return layout.stateAt(x, y, z).is(Blocks.WATER);
    }

    private record Basin(int first, int last, int halfWidth) {
    }

    @Nullable
    private Basin basin() {
        int first = -1;
        int last = -1;
        for (int z = from(CabinFitOut.POOL); z <= to(CabinFitOut.POOL); z++) {
            if (isWater(0, floor, z)) {
                first = first < 0 ? z : first;
                last = z;
            }
        }
        if (first < 0) {
            return null;
        }
        int halfWidth = 0;
        while (isWater(halfWidth + 1, floor, (first + last) / 2)) {
            halfWidth++;
        }
        return new Basin(first, last, halfWidth);
    }

    private boolean keptForDivider(int z) {
        for (int at = z - 1; at <= z + 1; at++) {
            if (CabinDividers.standsAt(layout, at)) {
                return true;
            }
        }
        return Math.abs(z - courtMiddle()) <= 1;
    }

    private int courtMiddle() {
        return (from(CabinFitOut.GYM) + to(CabinFitOut.GYM)) / 2;
    }

    private void highDive() {
        Basin basin = basin();
        if (basin == null) {
            return;
        }
        Tower tower = new Tower(TOWER_X, basin.first(), floor + (int) Math.round(PLATFORM_METRES * layout.scale()));
        if (basin.halfWidth() < Math.abs(tower.x()) + 1 || tower.board() > basin.last() || !towerFits(tower)) {
            return;
        }
        for (int x = tower.x() - 1; x <= tower.x() + 2; x++) {
            for (int z = tower.rim(); z <= tower.board(); z++) {
                moveLightOut(x, z);
            }
        }
        BlockState tile = SkylinersRegistry.POOL_DECK_TILE.get().defaultBlockState();
        int bottom = floor;
        while (isWater(tower.x(), bottom - 1, tower.first())) {
            bottom--;
        }
        for (int y = bottom; y < tower.top(); y++) {
            layout.set(tower.x(), y, tower.first(), tile);
        }
        BlockState ladder = SkylinersRegistry.POOL_LADDER.get().defaultBlockState().setValue(RungLadderBlock.FACING, Direction.NORTH);
        for (int y = floor + 1; y < tower.top(); y++) {
            layout.furnish(tower.x(), y, tower.rim(), ladder);
        }
        BlockState rail = SkylinersRegistry.CABIN_RAIL.get().defaultBlockState();
        for (int x = tower.x() - 1; x <= tower.x() + 2; x++) {
            for (int z = tower.rim(); z <= tower.first() + 1; z++) {
                if (!tower.isDeck(x, z)) {
                    continue;
                }
                layout.furnish(x, tower.top() - 1, z, tile);
                for (Direction edge : tower.railedEdges(x, z)) {
                    railAlong(x, tower.top(), z, edge, rail);
                }
            }
        }
        layout.furnish(tower.x(), tower.top() - 1, tower.board(),
            SkylinersRegistry.SPRINGBOARD.get().defaultBlockState().setValue(SpringboardBlock.FACING, Direction.SOUTH));
        CabinLining lining = new CabinLining(layout);
        for (int z = tower.rim(); z < tower.board(); z++) {
            lining.line(z, CabinFitOut::lockersFit);
        }
    }

    private record Tower(int x, int first, int top) {
        int rim() {
            return first - 1;
        }

        int board() {
            return first + PLATFORM_DEPTH;
        }

        boolean isDeck(int atX, int atZ) {
            return atX >= x - 1 && atX <= x + 2 && atZ >= rim() && atZ < board() && !(atX == x && atZ == rim());
        }

        boolean isStanding(int atX, int atZ) {
            return atX >= x && atX <= x + 1 && atZ >= first && atZ < board();
        }

        List<Direction> railedEdges(int atX, int atZ) {
            List<Direction> edges = new ArrayList<>();
            if (atX == x - 1) {
                edges.add(Direction.WEST);
            }
            if (atX == x + 2) {
                edges.add(Direction.EAST);
            }
            if (atZ == rim()) {
                edges.add(Direction.NORTH);
            }
            return edges;
        }
    }

    private boolean towerFits(Tower tower) {
        int x = tower.x();
        for (int y = floor + 1; y < tower.top(); y++) {
            if (!layout.isOpen(x, y, tower.rim()) || !layout.isOpen(x, y, tower.first())) {
                return false;
            }
        }
        for (int atX = x - 1; atX <= x + 2; atX++) {
            for (int z = tower.rim(); z < tower.board(); z++) {
                if (!deckIsClear(tower, atX, z)) {
                    return false;
                }
            }
        }
        for (int y = tower.top() - 1; y < tower.top() + BOUNCE_ROOM; y++) {
            if (!isClear(x, y, tower.board())) {
                return false;
            }
        }
        for (int y = floor; y > floor - MIN_DEPTH; y--) {
            if (!isWater(x, y, tower.first()) || !isWater(x, y, tower.board())) {
                return false;
            }
        }
        return true;
    }

    private boolean deckIsClear(Tower tower, int x, int z) {
        int above = tower.isStanding(x, z) ? PLATFORM_HEADROOM : 1;
        for (int y = tower.top() - 1; tower.isDeck(x, z) && y < tower.top() + above; y++) {
            if (!isClear(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean isClear(int x, int y, int z) {
        boolean light = isCable(x, y, z) || layout.stateAt(x, y, z).is(SkylinersRegistry.PENDANT_LIGHT.get());
        return layout.isOpen(x, y, z) || light && canMoveLightOut(x, z);
    }

    private int pendantShade(int x, int z) {
        for (int y = floor + 1; y <= cabinTop(); y++) {
            if (layout.stateAt(x, y, z).is(SkylinersRegistry.PENDANT_LIGHT.get())) {
                return y;
            }
        }
        return -1;
    }

    private boolean canMoveLightOut(int x, int z) {
        return x != 0 && pendantShade(x, z) >= 0 && movedShade(x, z) >= 0;
    }

    private int movedShade(int x, int z) {
        int shade = pendantShade(x, z);
        int out = x + Integer.signum(x);
        if (layout.isOpen(out, shade, z)) {
            return shade;
        }
        return layout.onDeck(out, shade, z) && layout.isOpen(out, shade - 1, z) ? shade - 1 : -1;
    }

    private void moveLightOut(int x, int z) {
        if (!canMoveLightOut(x, z)) {
            return;
        }
        int shade = pendantShade(x, z);
        int moved = movedShade(x, z);
        int out = x + Integer.signum(x);
        BlockState light = layout.stateAt(x, shade, z);
        for (int y = shade; y == shade || isCable(x, y, z); y++) {
            layout.set(x, y, z, Blocks.AIR.defaultBlockState());
        }
        int top = moved;
        while (layout.isOpen(out, top + 1, z)) {
            top++;
        }
        for (int y = moved + 1; y <= top; y++) {
            layout.set(out, y, z, SkylinersRegistry.LIGHT_CABLE.get().defaultBlockState());
        }
        layout.set(out, moved, z, light);
    }

    private void railAlong(int x, int y, int z, Direction edge, BlockState rail) {
        BlockState there = layout.stateAt(x, y, z);
        if (layout.isOpen(x, y, z) || there.is(rail.getBlock())) {
            layout.set(x, y, z, CabinRailBlock.along(there, edge, layout.stateAt(x, y - 1, z), rail));
        }
    }

    private void starlightCeiling() {
        int fromZ = ceilingFront();
        int toZ = ceilingBack(fromZ);
        int height = starlightHeight(fromZ, toZ);
        if (height - floor < STARLIGHT_HEADROOM) {
            return;
        }
        BlockState panel = SkylinersRegistry.STARLIGHT_PANEL.get().defaultBlockState();
        for (int z = fromZ; z <= toZ; z++) {
            int port = layout.besideWall(-1, height, z);
            int starboard = layout.besideWall(1, height, z);
            if (port == 0 || starboard == 0) {
                continue;
            }
            for (int x = port; x <= starboard; x++) {
                starlightPanel(x, height, z, panel);
            }
            for (int side : new int[]{1, -1}) {
                int x = layout.besideWall(side, height - 1, z);
                if (x != 0) {
                    layout.furnish(x, height - 1, z, SkylinersRegistry.LIGHT_STRIP.get().defaultBlockState()
                        .setValue(LightStripBlock.FACING, side > 0 ? Direction.EAST : Direction.WEST));
                }
            }
        }
    }

    private void starlightPanel(int x, int height, int z, BlockState panel) {
        if (isHanger(x, height, z)) {
            for (int y = height + 1; isHanger(x, y, z); y++) {
                layout.set(x, y, z, Blocks.AIR.defaultBlockState());
            }
            layout.set(x, height, z, panel);
        } else {
            layout.furnish(x, height, z, panel);
        }
    }

    private int ceilingFront() {
        int z = from(CabinFitOut.LOUNGE);
        while (!CabinDividers.standsAt(layout, z - 1) && !layout.doorAt(z - 1)) {
            z--;
        }
        return CabinDividers.standsAt(layout, z - 1) ? z : from(CabinFitOut.LOUNGE) + 1;
    }

    private int ceilingBack(int fromZ) {
        for (int z = to(CabinFitOut.LOUNGE) + 1; z > fromZ; z--) {
            if (layout.stateAt(0, floor + 1, z).is(SkylinersRegistry.SECRET_BOOKSHELF.get())) {
                return z - 1;
            }
        }
        return to(CabinFitOut.LOUNGE) - 1;
    }

    private int starlightHeight(int fromZ, int toZ) {
        int height = floor + (int) Math.round(STARLIGHT_METRES * layout.scale());
        for (int z = fromZ; z <= toZ; z++) {
            for (int side : new int[]{1, -1}) {
                height = underWindows(side, z, height);
            }
        }
        return height;
    }

    private int underWindows(int side, int z, int height) {
        int under = height;
        for (int y = floor + MAIN_WINDOWS_TOP + 1; y <= under; y++) {
            int x = layout.besideWall(side, y, z);
            if (x != 0 && CabinWindowBlock.isPane(layout.stateAt(x + side, y, z))) {
                under = y - 1;
            }
        }
        return under;
    }

    private boolean isCable(int x, int y, int z) {
        return layout.stateAt(x, y, z).is(SkylinersRegistry.LIGHT_CABLE.get());
    }

    private boolean isHanger(int x, int y, int z) {
        return isCable(x, y, z) || AwningBlock.isRod(layout.stateAt(x, y, z));
    }

    private void greenery() {
        barGreenery();
        poolGreenery();
        doorBamboo();
    }

    private void barGreenery() {
        int fromZ = from(CabinFitOut.LOUNGE);
        int plants = 0;
        int last = fromZ - SHELF_PLANTER_GAP;
        for (int z = fromZ + 1; z < to(CabinFitOut.LOUNGE); z++) {
            int shelf = layout.besideWall(1, floor + 1, z);
            if (shelf == 0 || !layout.stateAt(shelf, floor + 1, z).is(SkylinersRegistry.BACK_BAR.get())) {
                continue;
            }
            boolean againstWall = layout.besideWall(1, floor + 2, z) == shelf && !layout.besideWindow(shelf, floor + 2, z);
            if (z - last >= SHELF_PLANTER_GAP && againstWall && layout.isOpen(shelf, floor + 2, z)) {
                layout.furnish(shelf, floor + 2, z, planter(SHELF_PLANTS.get(plants++ % SHELF_PLANTS.size()), 1));
                last = z;
            }
            if ((z - fromZ) % BAR_BLOSSOM_SPACING == BAR_BLOSSOM_SPACING / 2) {
                hangBlossom(shelf - 1, z, state -> state.is(SkylinersRegistry.STARLIGHT_PANEL.get()));
            }
        }
    }

    private void poolGreenery() {
        Basin basin = basin();
        if (basin == null) {
            return;
        }
        for (int x : new int[]{TOWER_X - 1, TOWER_X + 2}) {
            hangBlossom(x, basin.first() - 1, state -> state.is(SkylinersRegistry.POOL_DECK_TILE.get()));
        }
        for (int side : new int[]{1, -1}) {
            for (int z = basin.first() + 1; z <= basin.last(); z += PLANTER_SPACING) {
                int x = layout.besideWall(side, floor + 1, z);
                if (x == 0 || keptForDivider(z) || !layout.isOpen(x, floor + 1, z)) {
                    continue;
                }
                flowerBed(x, z, side);
            }
        }
    }

    private void flowerBed(int x, int z, int side) {
        layout.furnish(x, floor + 1, z, planter(PlanterBlock.Plant.FLOWERS, side));
        for (int dz : new int[]{-1, 1}) {
            if (!keptForDivider(z + dz)) {
                layout.furnish(x, floor + 1, z + dz, planter(PlanterBlock.Plant.GREENERY, side));
            }
        }
    }

    private void hangBlossom(int x, int z, Predicate<BlockState> anchor) {
        int y = floor + BLOSSOM_CLEARANCE;
        if (!layout.isOpen(x, y, z)) {
            return;
        }
        while (layout.isOpen(x, y + 1, z)) {
            y++;
        }
        if (anchor.test(layout.stateAt(x, y + 1, z))) {
            layout.set(x, y, z, Blocks.SPORE_BLOSSOM.defaultBlockState());
        }
    }

    private void doorBamboo() {
        for (double station : AirframeShape.PASSENGER_DOORS) {
            int door = (int) Math.round(station * layout.scale());
            for (int z : new int[]{door - BAMBOO_FROM_DOOR, door + BAMBOO_FROM_DOOR}) {
                bambooBesideDoor(z);
            }
        }
    }

    private void bambooBesideDoor(int z) {
        for (int side : new int[]{1, -1}) {
            int x = layout.besideWall(side, floor + 1, z);
            if (x != 0 && !keptForDivider(z) && layout.isCabinFloor(0, floor, z)) {
                layout.furnish(x, floor + 1, z, planter(PlanterBlock.Plant.BAMBOO, side));
            }
        }
    }

    private static BlockState planter(PlanterBlock.Plant plant, int side) {
        return PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), plant, side > 0 ? Direction.WEST : Direction.EAST);
    }

    private void gymHall() {
        int fromZ = from(CabinFitOut.GYM);
        int toZ = to(CabinFitOut.GYM);
        List<Integer> trusses = new ArrayList<>();
        for (int z = fromZ; z <= toZ; z++) {
            if (!keptForDivider(z) && hasPendant(z) && truss(z)) {
                trusses.add(z);
            }
        }
        int middle = courtMiddle();
        trusses.stream().filter(z -> z < middle).max(Integer::compare).ifPresent(this::rings);
        trusses.stream().filter(z -> z > middle).min(Integer::compare).ifPresent(this::rings);
        banners(fromZ, toZ);
        seekButtons(fromZ, toZ);
    }

    private void seekButtons(int fromZ, int toZ) {
        for (int z : new int[]{fromZ, toZ}) {
            if (keptForDivider(z) || !hasScoreboard(z)) {
                continue;
            }
            layout.furnish(SEEK_BUTTON_X, floor + 1, z, SkylinersRegistry.HIDE_AND_SEEK_BUTTON.get().defaultBlockState()
                .setValue(HideAndSeekButtonBlock.FACING, z == fromZ ? Direction.SOUTH : Direction.NORTH));
        }
    }

    private boolean hasScoreboard(int z) {
        for (int y = floor + 1; y <= cabinTop(); y++) {
            if (layout.stateAt(0, y, z).is(SkylinersRegistry.SCOREBOARD.get())) {
                return true;
            }
        }
        return false;
    }

    private int cabinTop() {
        return floor + (int) Math.ceil(AirframeShape.HEIGHT * layout.scale());
    }

    private boolean hasPendant(int z) {
        for (int x = layout.besideWall(-1, floor + 1, z); x <= layout.besideWall(1, floor + 1, z); x++) {
            for (int y = floor + 1; y <= cabinTop(); y++) {
                if (layout.stateAt(x, y, z).is(SkylinersRegistry.PENDANT_LIGHT.get())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean truss(int z) {
        int y = trussRow(z);
        if (y - floor < TRUSS_CLEARANCE) {
            return false;
        }
        BlockState beam = AirframePalette.girder()
            .map(girder -> AirframePalette.with(AirframePalette.with(girder, "x", "true"), "axis", "x"))
            .orElse(Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true));
        for (int x = layout.besideWall(-1, y, z); x <= layout.besideWall(1, y, z); x++) {
            if (isCable(x, y, z)) {
                for (int above = y + 1; isCable(x, above, z); above++) {
                    layout.set(x, above, z, Blocks.AIR.defaultBlockState());
                }
                layout.set(x, y, z, AirframePalette.with(beam, "bottom", "true"));
            } else {
                layout.furnish(x, y, z, beam);
            }
        }
        BlockState post = AirframePalette.girder().map(girder -> AirframePalette.with(girder, "axis", "y")).orElse(Blocks.IRON_BARS.defaultBlockState());
        if (layout.isOpen(0, y + 1, z) && layout.stateAt(0, y, z).is(beam.getBlock())) {
            layout.set(0, y, z, AirframePalette.with(layout.stateAt(0, y, z), "top", "true"));
            for (int above = y + 1; layout.isOpen(0, above, z); above++) {
                layout.set(0, above, z, post);
            }
        }
        return true;
    }

    private int trussRow(int z) {
        int span = Math.max(TRUSS_LEAST_HALF_WIDTH, halfWidth(floor + 1, z) - TRUSS_INSET);
        int y = floor;
        while (halfWidth(y + 1, z) >= span) {
            y++;
        }
        return y;
    }

    private int halfWidth(int y, int z) {
        return Math.min(-layout.besideWall(-1, y, z), layout.besideWall(1, y, z));
    }

    private void rings(int z) {
        int x = layout.besideWall(-1, floor + 1, z) + RINGS_FROM_WALL;
        int y = floor + Math.max(RINGS_LOWEST, (int) Math.round(RINGS_METRES * layout.scale()));
        if (GymFloorBlock.isLine(layout.stateAt(x, floor, z)) || !layout.isOpen(x, y, z)) {
            return;
        }
        int top = y;
        while (layout.isOpen(x, top + 1, z)) {
            top++;
        }
        BlockState beam = layout.stateAt(x, top + 1, z);
        boolean gallery = layout.onDeck(x, top + 1, z);
        if (!gallery && !beam.is(Blocks.IRON_BARS) && AirframePalette.girder().filter(girder -> beam.is(girder.getBlock())).isEmpty()) {
            return;
        }
        if (!gallery) {
            layout.set(x, top + 1, z, AirframePalette.with(beam, "bottom", "true"));
        }
        for (int link = y + 1; link <= top; link++) {
            layout.set(x, link, z, Blocks.CHAIN.defaultBlockState());
        }
        layout.set(x, y, z, SkylinersRegistry.GYM_RINGS.get().defaultBlockState().setValue(GymRingsBlock.FACING, Direction.NORTH));
    }

    private void banners(int fromZ, int toZ) {
        int third = (toZ - fromZ) / 3;
        for (int side : new int[]{1, -1}) {
            int last = fromZ - BANNER_SPACING;
            for (int z = fromZ; z <= toZ; z++) {
                boolean home = z <= fromZ + third;
                if (!home && z < toZ - third || keptForDivider(z) || z - last < BANNER_SPACING) {
                    continue;
                }
                int y = upperWindowRow(side, z - 1);
                if (y < 0 || upperWindowRow(side, z + 1) != y || upperWindowRow(side, z) >= 0) {
                    continue;
                }
                int x = layout.besideWall(side, y, z);
                if (x == 0 || !layout.isOpen(x, y, z) || !layout.isPlainHull(x + side, y, z)) {
                    continue;
                }
                Block banner = home ? Blocks.ORANGE_WALL_BANNER : Blocks.BLUE_WALL_BANNER;
                layout.set(x, y, z, banner.defaultBlockState().setValue(WallBannerBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST));
                last = z;
            }
        }
    }

    private int upperWindowRow(int side, int z) {
        for (int y = floor + MAIN_WINDOWS_TOP + 1; y <= cabinTop(); y++) {
            int x = layout.besideWall(side, y, z);
            if (x != 0 && CabinWindowBlock.isPane(layout.stateAt(x + side, y, z))) {
                return y;
            }
        }
        return -1;
    }
}
