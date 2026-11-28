package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RoverBayBlockEntity;
import dev.skyliners.block.RoverHatchBlock;
import dev.skyliners.block.RoverPanelBlock;
import dev.skyliners.rover.RoverRoute;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketRoverBay implements RocketPiece {
    private static final int CARGO_STORY = 1;
    private static final Direction DOOR_WAY = Direction.SOUTH;
    private static final int PANEL_ACROSS = 2;
    private static final int PANEL_UP = 2;
    private static final int PANEL_OUT = RocketLayout.SHAFT + 1;
    private static final double STANDING_ROOM = 1;

    private final RocketLayout layout;

    RocketRoverBay(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_ROVER.get();
    }

    static boolean takesWindow(RocketLayout layout, int floor, Direction way) {
        List<Integer> floors = layout.floors();
        return way == DOOR_WAY && SkylinersConfig.ROCKET_ROVER.get() && floors.size() > CARGO_STORY && floor == floors.get(CARGO_STORY)
            && doorway(layout, floor) != null;
    }

    @Override
    public void build() {
        List<Integer> floors = layout.floors();
        if (floors.size() <= CARGO_STORY) {
            return;
        }
        int floor = floors.get(CARGO_STORY);
        BlockPos[] doorway = doorway(layout, floor);
        if (doorway == null) {
            return;
        }
        RoverHatchBlock hatch = SkylinersRegistry.ROVER_HATCH.get();
        for (int part = 0; part < doorway.length; part++) {
            BlockPos at = doorway[part];
            layout.set(at.getX(), at.getY(), at.getZ(), hatch.part(DOOR_WAY, part % RoverHatchBlock.COLUMNS, part / RoverHatchBlock.COLUMNS));
        }
        BlockPos sill = doorway[RoverHatchBlock.COLUMNS / 2];
        BlockPos panel = panel(floor);
        if (panel != null) {
            layout.fit(sill, (blockEntity, rotation) -> {
                if (blockEntity instanceof RoverBayBlockEntity bay) {
                    bay.wirePanel(panel.subtract(sill).rotate(rotation));
                }
            });
        }
    }

    @Nullable
    private BlockPos panel(int floor) {
        int y = floor + PANEL_UP;
        if (!layout.isOpen(PANEL_ACROSS, y, PANEL_OUT) || layout.isOpen(PANEL_ACROSS, y, PANEL_OUT - 1)) {
            return null;
        }
        BlockState state = SkylinersRegistry.ROVER_PANEL.get().defaultBlockState().setValue(RoverPanelBlock.FACING, DOOR_WAY);
        layout.set(PANEL_ACROSS, y, PANEL_OUT, state);
        return new BlockPos(PANEL_ACROSS, y, PANEL_OUT);
    }

    @Nullable
    private static BlockPos[] doorway(RocketLayout layout, int floor) {
        int rows = RoverHatchBlock.ROWS;
        BlockPos[] parts = new BlockPos[RoverHatchBlock.COLUMNS * rows];
        for (int part = 0; part < parts.length; part++) {
            BlockPos at = layout.windowPiece(floor, DOOR_WAY, part % RoverHatchBlock.COLUMNS, rows - 1 - part / RoverHatchBlock.COLUMNS);
            if (at == null || at.getZ() != (parts[0] == null ? at.getZ() : parts[0].getZ())) {
                return null;
            }
            parts[part] = at;
        }
        double back = RoverRoute.hinge(parts[0]).z - RoverRoute.CRADLE_IN - RoverRoute.ROVER_HALF;
        return back >= PANEL_OUT + 1 + STANDING_ROOM ? parts : null;
    }
}
