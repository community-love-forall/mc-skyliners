package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinLightBlock;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.CoffeeMachineBlock;
import dev.skyliners.block.GalleyOvenBlock;
import dev.skyliners.block.GalleyUnitBlock;
import dev.skyliners.block.LavatoryBasinBlock;
import dev.skyliners.block.VacuumToiletBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class CrewRooms {
    private static final int AISLE = 1;
    private static final int HEADROOM = 3;
    private static final int LEAST = 2;

    private final AirframeLayout layout;
    private final int deck;
    private final int front;
    private final int back;
    private final BlockState wall;
    private final BlockState light;

    CrewRooms(AirframeLayout layout, int deck, int front, int back) {
        this.layout = layout;
        this.deck = deck;
        this.front = front;
        this.back = back;
        this.wall = layout.palette().hull();
        this.light = CabinLightBlock.keptOn(layout.palette().light());
    }

    void apply() {
        int inner = AISLE + 2;
        int outer = narrowest(deck + 1, front, back - 1);
        int couch = narrowest(deck + 2, front, back - 2);
        int counter = layout.openHalfWidth(deck + 1, back - 1);
        int toilet = Math.max(inner + 1, Math.min(outer, narrowest(deck + 2, front, front)));
        if (back - front < LEAST || outer - inner + 1 < LEAST) {
            return;
        }
        walls(-1, inner, outer);
        walls(1, inner, outer);
        washroom(-1, inner, outer, toilet);
        crewRoom(1, inner, couch, counter);
    }

    private int narrowest(int y, int fromZ, int toZ) {
        int width = Integer.MAX_VALUE;
        for (int z = fromZ; z <= toZ; z++) {
            width = Math.min(width, layout.openHalfWidth(y, z));
        }
        return width;
    }

    private void walls(int side, int inner, int outer) {
        int aisleWall = side * (AISLE + 1);
        int ceiling = deck + HEADROOM + 1;
        int lightX = side * (inner + outer) / 2;
        int lightZ = (front + back - 1) / 2;
        boolean doorway = layout.isOpen(aisleWall, deck + 1, back - 1) && layout.isOpen(aisleWall, deck + 2, back - 1);
        boolean lit = layout.isOpen(lightX, ceiling, lightZ);
        for (int z = front; z <= back; z++) {
            column(aisleWall, z);
        }
        for (int x = aisleWall + side; layout.isOpen(x, deck + 1, back); x += side) {
            column(x, back);
        }
        for (int z = front; z < back; z++) {
            for (int x = side * inner; layout.isOpen(x, ceiling, z); x += side) {
                layout.set(x, ceiling, z, wall);
            }
        }
        if (lit) {
            layout.set(lightX, ceiling, lightZ, light);
        }
        if (doorway) {
            BlockState door = SkylinersRegistry.AIRLINER_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST)
                .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
            layout.set(aisleWall, deck + 1, back - 1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            layout.set(aisleWall, deck + 2, back - 1, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }
    }

    private void column(int x, int z) {
        for (int y = deck + 1; layout.isOpen(x, y, z); y++) {
            layout.set(x, y, z, wall);
        }
    }

    private void washroom(int side, int inner, int outer, int toilet) {
        Direction intoRoom = side > 0 ? Direction.WEST : Direction.EAST;
        boolean againstHull = toilet == outer && !layout.isOpen(side * (outer + 1), deck + 1, front);
        layout.furnish(side * toilet, deck + 1, front, SkylinersRegistry.VACUUM_TOILET.get().defaultBlockState()
            .setValue(VacuumToiletBlock.FACING, toilet < outer || againstHull ? intoRoom : Direction.SOUTH));
        for (int x = toilet + 1; x <= outer; x++) {
            if (layout.isOpen(side * x, deck + 1, front)) {
                layout.set(side * x, deck + 1, front, wall);
            }
        }
        layout.tall(side * inner, deck + 1, front, SkylinersRegistry.LAVATORY_BASIN.get().defaultBlockState().setValue(LavatoryBasinBlock.FACING, Direction.SOUTH));
        int aisleWall = side * (AISLE + 1);
        boolean door = layout.stateAt(aisleWall, deck + 1, back - 1).getBlock() instanceof DoorBlock;
        if (door && layout.stateAt(aisleWall, deck + HEADROOM, back - 1).is(wall.getBlock())) {
            WcSigns.overDoor(layout, new BlockPos(aisleWall, deck + HEADROOM, back - 1), side > 0 ? Direction.WEST : Direction.EAST,
                new BlockPos(side * inner, deck + 1, front), new BlockPos(side * outer, deck + HEADROOM, back - 1));
        }
    }

    private void crewRoom(int side, int inner, int couch, int counter) {
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.ECONOMY_SEAT.get(), DyeColor.LIGHT_GRAY, side > 0 ? Direction.WEST : Direction.EAST);
        for (int z = front; couch >= inner && z < back - 1; z++) {
            layout.seat(side * couch, deck + 1, z, seat);
        }
        if (counter > inner) {
            layout.furnish(side * counter, deck + 1, back - 1,
                SkylinersRegistry.GALLEY_OVEN.get().defaultBlockState().setValue(GalleyOvenBlock.FACING, Direction.NORTH));
        }
        if (counter - 1 > inner) {
            layout.furnish(side * (counter - 1), deck + 1, back - 1,
                SkylinersRegistry.GALLEY_WORKTOP.get().defaultBlockState().setValue(GalleyUnitBlock.FACING, Direction.NORTH));
            layout.furnish(side * (counter - 1), deck + 2, back - 1,
                SkylinersRegistry.COFFEE_MACHINE.get().defaultBlockState().setValue(CoffeeMachineBlock.FACING, Direction.NORTH));
        }
    }
}
