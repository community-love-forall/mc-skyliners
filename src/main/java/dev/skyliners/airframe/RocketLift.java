package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LiftBoardBlock;
import dev.skyliners.block.LiftDoorBlock;
import dev.skyliners.block.LiftMachineBlockEntity;
import dev.skyliners.block.LiftStopBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class RocketLift implements RocketPiece {
    private static final int CAR_ROWS = 3;
    private static final int BOARD_UP = 2;
    private static final String[] ICONS = {"entry", "cargo", "galley", "bunks", "greenhouse", "pool", "club", "lab", "observation"};
    private static final int[] COLOURS = {0xFF8A949E, 0xFFC98A2E, 0xFFC0503A, 0xFF5562B0, 0xFF4C9A55, 0xFF2A9DB0, 0xFFA8458C, 0xFF6FB8C9,
        0xFF2D4F8C};
    private static final String COCKPIT_ICON = "cockpit";
    private static final int COCKPIT_COLOUR = 0xFFD8DEE6;

    private final RocketLayout layout;

    RocketLift(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_LIFT.get() && !layout.floors().isEmpty();
    }

    @Override
    public void build() {
        int cockpit = layout.cockpitFloor();
        int machineRow = cockpit + CAR_ROWS + 1;
        booth(cockpit, machineRow);
        BlockPos machine = new BlockPos(0, machineRow, 0);
        layout.set(0, machineRow, 0, SkylinersRegistry.LIFT_MACHINE.get().defaultBlockState());
        List<Integer> stops = new ArrayList<>(layout.floors());
        stops.add(cockpit);
        List<LiftMachineBlockEntity.Landing> landings = new ArrayList<>();
        for (int stop = 0; stop < stops.size(); stop++) {
            int floor = stops.get(stop);
            boolean top = stop == stops.size() - 1;
            landings.add(landing(machine, floor, top ? COCKPIT_ICON : ICONS[stop % ICONS.length], top ? COCKPIT_COLOUR : COLOURS[stop % COLOURS.length]));
            landing(machine, floor, stop);
        }
        layout.fit(machine, (blockEntity, rotation) -> {
            if (blockEntity instanceof LiftMachineBlockEntity lift) {
                lift.configure(landings, rotation);
            }
        });
    }

    private static LiftMachineBlockEntity.Landing landing(BlockPos machine, int floor, String icon, int colour) {
        BlockPos door = new BlockPos(0, floor + 1, -RocketLayout.SHAFT).subtract(machine);
        BlockPos exit = new BlockPos(0, floor + 1, -RocketLayout.SHAFT - 1).subtract(machine);
        return new LiftMachineBlockEntity.Landing(machine.getY() - (floor + 1), door, exit, colour, icon);
    }

    private void landing(BlockPos machine, int floor, int stop) {
        LiftDoorBlock door = SkylinersRegistry.LIFT_DOOR.get();
        layout.set(0, floor + 1, -RocketLayout.SHAFT, door.half(Direction.NORTH, DoubleBlockHalf.LOWER));
        layout.set(0, floor + 2, -RocketLayout.SHAFT, door.half(Direction.NORTH, DoubleBlockHalf.UPPER));
        callButton(machine, new BlockPos(1, floor + BOARD_UP, -RocketLayout.SHAFT - 1), stop);
        board(machine, new BlockPos(0, floor + BOARD_UP, RocketLayout.SHAFT - 1), stop);
    }

    private void callButton(BlockPos machine, BlockPos at, int stop) {
        BlockState button = SkylinersRegistry.LIFT_CALL_BUTTON.get().defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH);
        layout.set(at.getX(), at.getY(), at.getZ(), button);
        wire(machine, at, stop);
    }

    private void board(BlockPos machine, BlockPos at, int stop) {
        BlockState board = SkylinersRegistry.LIFT_BOARD.get().defaultBlockState().setValue(LiftBoardBlock.FACING, Direction.NORTH);
        for (int part = 0; part < LiftBoardBlock.BOARD_ROWS; part++) {
            layout.set(at.getX(), at.getY() + part, at.getZ(), board.setValue(LiftBoardBlock.PART, part));
        }
        wire(machine, at, stop);
    }

    private void wire(BlockPos machine, BlockPos at, int stop) {
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof LiftStopBlockEntity wired) {
                wired.configure(machine.subtract(at), stop, rotation);
            }
        });
    }

    private void booth(int cockpit, int machineRow) {
        BlockState roof = SkylinersRegistry.LIFT_GLASS.get().defaultBlockState();
        int side = 2 * RocketLayout.SHAFT + 1;
        for (int block = 0; block < side * side; block++) {
            int x = block % side - RocketLayout.SHAFT;
            int z = block / side - RocketLayout.SHAFT;
            boolean wall = Math.abs(x) == RocketLayout.SHAFT || Math.abs(z) == RocketLayout.SHAFT;
            layout.set(x, machineRow, z, roof);
            if (wall) {
                wallColumn(x, z, cockpit, RocketLayout.shaftWall(x, z));
            }
        }
    }

    private void wallColumn(int x, int z, int cockpit, BlockState wall) {
        for (int y = cockpit + 1; y <= cockpit + CAR_ROWS; y++) {
            boolean doorway = x == 0 && z == -RocketLayout.SHAFT && y <= cockpit + 2;
            if (!doorway) {
                layout.set(x, y, z, wall);
            }
        }
    }
}
