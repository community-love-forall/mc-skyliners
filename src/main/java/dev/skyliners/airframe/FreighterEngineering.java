package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.engineering.BreakerBoardBlock;
import dev.skyliners.engineering.BreakerBoardBlockEntity;
import dev.skyliners.engineering.CoolantValveBlock;
import dev.skyliners.engineering.JumpDriveBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;

final class FreighterEngineering {
    private static final int DRIVE_OUT = 13;
    private static final int BOARD_UP = 2;
    private static final int BOARD_FROM = DRIVE_OUT + 2;
    private static final int BOARD_TO = DRIVE_OUT + 8;
    private static final int BOARD_ASIDE = 4;
    private static final int[] VALVE_ASIDES = {2, -2, 3, -3, 1, -1, 4, -4};

    private FreighterEngineering() {
    }

    static void build(HullLayout layout, int deck) {
        if (!SkylinersConfig.FREIGHTER_ENGINEERING.get()) {
            return;
        }
        BlockPos drive = driveAt(deck);
        if (standsFree(layout, deck, drive) && standsFree(layout, deck, drive.north())) {
            layout.set(drive.getX(), drive.getY(), drive.getZ(),
                SkylinersRegistry.JUMP_DRIVE.get().defaultBlockState().setValue(JumpDriveBlock.FACING, Direction.NORTH));
        }
        valveSpots(deck).stream().filter(at -> onWall(layout, at)).findFirst().ifPresent(at -> layout.set(at.getX(), at.getY(), at.getZ(),
            SkylinersRegistry.COOLANT_VALVE.get().defaultBlockState().setValue(CoolantValveBlock.FACING, Direction.NORTH)));
    }

    static BlockPos driveAt(int deck) {
        return new BlockPos(0, deck + 1, DRIVE_OUT);
    }

    private static List<BlockPos> valveSpots(int deck) {
        List<BlockPos> spots = new ArrayList<>();
        for (int spot = 0; spot < (BOARD_TO - BOARD_FROM + 1) * VALVE_ASIDES.length; spot++) {
            spots.add(new BlockPos(VALVE_ASIDES[spot % VALVE_ASIDES.length], deck + BOARD_UP, BOARD_TO - spot / VALVE_ASIDES.length));
        }
        return spots;
    }

    static void breakerBoard(HullLayout layout, int deck, List<BlockPos> panels) {
        if (!SkylinersConfig.FREIGHTER_ENGINEERING.get() || panels.stream().allMatch(Objects::isNull)) {
            return;
        }
        for (BlockPos at : wallSpots(deck)) {
            if (onWall(layout, at)) {
                setBoard(layout, at, panels);
                return;
            }
        }
    }

    private static List<BlockPos> wallSpots(int deck) {
        List<BlockPos> spots = new ArrayList<>();
        int across = 2 * BOARD_ASIDE + 1;
        for (int spot = 0; spot < (BOARD_TO - BOARD_FROM + 1) * across; spot++) {
            int step = spot % across;
            int aside = step % 2 == 0 ? step / 2 : -(step + 1) / 2;
            spots.add(new BlockPos(aside, deck + BOARD_UP, BOARD_FROM + spot / across));
        }
        return spots;
    }

    private static boolean onWall(HullLayout layout, BlockPos at) {
        BlockPos wall = at.south();
        BlockPos before = at.north();
        return layout.isOpen(at.getX(), at.getY(), at.getZ()) && layout.isOpen(before.getX(), before.getY(), before.getZ())
            && layout.stateAt(wall.getX(), wall.getY(), wall.getZ()).is(SkylinersRegistry.PADDED_BULKHEAD.get());
    }

    private static void setBoard(HullLayout layout, BlockPos at, List<BlockPos> panels) {
        layout.set(at.getX(), at.getY(), at.getZ(),
            SkylinersRegistry.BREAKER_BOARD.get().defaultBlockState().setValue(BreakerBoardBlock.FACING, Direction.NORTH));
        List<BlockPos> offsets = panels.stream().map(panel -> panel == null ? null : panel.subtract(at)).toList();
        layout.fit(at, (blockEntity, rotation) -> wire(blockEntity, rotation, offsets));
    }

    private static void wire(BlockEntity blockEntity, Rotation rotation, List<BlockPos> offsets) {
        if (blockEntity instanceof BreakerBoardBlockEntity board) {
            board.wire(offsets, rotation);
        }
    }

    private static boolean standsFree(HullLayout layout, int deck, BlockPos at) {
        boolean open = layout.isOpen(at.getX(), deck + 1, at.getZ()) && layout.isOpen(at.getX(), deck + 2, at.getZ())
            && layout.isOpen(at.getX(), deck + 3, at.getZ());
        return open && !layout.isOpen(at.getX(), deck, at.getZ());
    }
}
