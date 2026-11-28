package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AwningBlock;
import dev.skyliners.block.CabinCarpetBlock;
import dev.skyliners.block.DisplayShelfBlock;
import dev.skyliners.block.DutyFreeCounterBlock;
import dev.skyliners.cabin.Decompression;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec2;

final class DutyFreeKiosk {
    private static final double LENGTH = 2.0;
    private static final int FEWEST_STATIONS = 3;
    private static final double AISLE = 0.5;
    private static final double DOOR_CLEARANCE = 0.5;
    private static final int AWNING = 4;

    private final AirframeLayout layout;
    private final int floor;

    DutyFreeKiosk(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    void apply(int loungeFrom, int loungeTo) {
        double scale = layout.scale();
        int length = Math.max(FEWEST_STATIONS, (int) Math.round(LENGTH * scale));
        int aisle = (int) Math.round(AISLE * scale);
        double clearance = (Decompression.REACH_PER_SCALE + DOOR_CLEARANCE) * scale;
        List<Vec2> doorways = aftDoorways();
        for (int from = loungeFrom + 1; from + FEWEST_STATIONS <= loungeTo; from++) {
            int wall = layout.besideWall(-1, floor + 1, from);
            int stations = 0;
            while (stations < length && from + stations < loungeTo && fits(wall, from + stations, aisle, clearance, doorways)) {
                stations++;
            }
            if (stations >= FEWEST_STATIONS) {
                build(wall, from, stations);
                return;
            }
        }
    }

    private List<Vec2> aftDoorways() {
        int fore = (int) Math.round(AirframeShape.PASSENGER_DOORS[AirframeShape.PASSENGER_DOORS.length - 1] * layout.scale());
        return layout.hullDoors().stream()
            .filter(door -> door.fore() == fore && door.bottom() == floor + 1)
            .map(AirframeLayout.HullDoor::middle)
            .toList();
    }

    private boolean fits(int wall, int z, int aisle, double clearance, List<Vec2> doorways) {
        int shoppers = wall + 2;
        if (wall >= 0 || shoppers > -aisle - 1 || layout.besideWall(-1, floor + 1, z) != wall) {
            return false;
        }
        for (int x = wall; x <= shoppers; x++) {
            if (layout.stateAt(x, floor, z).isAir() || !layout.isOpen(x, floor + 1, z) || !layout.isOpen(x, floor + 2, z)) {
                return false;
            }
        }
        for (Vec2 doorway : doorways) {
            if (Math.hypot(shoppers + 0.5 - doorway.x, z + 0.5 - doorway.y) < clearance) {
                return false;
            }
        }
        return true;
    }

    private void build(int wall, int from, int length) {
        BlockState counter = SkylinersRegistry.DUTY_FREE_COUNTER.get().defaultBlockState().setValue(DutyFreeCounterBlock.FACING, Direction.EAST);
        BlockState display = SkylinersRegistry.DUTY_FREE_DISPLAY.get().defaultBlockState().setValue(DisplayShelfBlock.FACING, Direction.EAST);
        BlockState canopy = SkylinersRegistry.AWNING.get().defaultBlockState().setValue(AwningBlock.FACING, Direction.EAST);
        BlockState rod = canopy.setValue(AwningBlock.PART, AwningBlock.Part.ROD);
        int counters = wall + 1;
        int shoppers = wall + 2;
        for (int i = 0; i < length; i++) {
            int z = from + i;
            layout.furnish(wall, floor + 1, z, display);
            if (layout.besideWall(-1, floor + 2, z) == wall && !layout.besideWindow(wall, floor + 2, z)) {
                layout.furnish(wall, floor + 2, z, display.setValue(DisplayShelfBlock.TIER, DisplayShelfBlock.Tier.SHELVES));
            }
            layout.furnish(counters, floor + 1, z, counter);
            layout.furnish(shoppers, floor + 1, z, CabinCarpetBlock.carpet(SkylinersRegistry.CABIN_CARPET.get(), DyeColor.RED));
            layout.furnish(counters, floor + AWNING, z, canopy.setValue(AwningBlock.VALANCE, false));
            layout.furnish(shoppers, floor + AWNING, z, canopy);
        }
        for (int z : new int[]{from, from + length - 1}) {
            for (int y = floor + AWNING + 1; layout.isOpen(shoppers, y, z) && layout.besideWall(-1, y, z) != shoppers; y++) {
                layout.furnish(shoppers, y, z, rod);
            }
        }
    }
}
