package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.WideScreenBlock;
import dev.skyliners.repairs.FaultPanelBlock;
import dev.skyliners.repairs.RepairBoardBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterRepairs {
    private static final int ROOM_TURN = 60;
    private static final int ENGINEERING = 150;
    private static final int BOARD_UP = 2;
    private static final int BOARD_BEARING = 162;
    private static final double BOARD_NEAR = FreighterLayout.CORRIDOR + 2.5;
    private static final double BOARD_TO = FreighterLayout.CORRIDOR + 8;
    private static final int ROOM_BEFORE = 2;
    private static final double SPOT_FROM = FreighterLayout.CORRIDOR + 1;
    private static final double SPOT_TO = FreighterLayout.CORRIDOR + 12;
    private static final double SPOT_NEAR = FreighterLayout.CORRIDOR + 6;

    private record Spot(int room, int bearing, int up, FaultPanelBlock.Kind kind) {
    }

    private static final Spot[] SPOTS = {
        new Spot(ENGINEERING, 202, 2, FaultPanelBlock.Kind.PANEL),
        new Spot(210, 262, 2, FaultPanelBlock.Kind.PANEL),
        new Spot(330, 338, 1, FaultPanelBlock.Kind.PIPE),
        new Spot(90, 98, 1, FaultPanelBlock.Kind.PIPE),
    };

    private FreighterRepairs() {
    }

    static void build(HullLayout layout, int deck) {
        if (!SkylinersConfig.FREIGHTER_REPAIRS.get()) {
            return;
        }
        board(layout, deck);
        for (Spot spot : SPOTS) {
            faultSpot(layout, deck, spot);
        }
    }

    private static void board(HullLayout layout, int deck) {
        LedPanelBlockEntity.Wedge room = new LedPanelBlockEntity.Wedge(BlockPos.ZERO, ENGINEERING, ENGINEERING + ROOM_TURN);
        double turn = Math.toRadians(BOARD_BEARING);
        BlockPos origin = FreighterWalls.nearest(layout, deck + BOARD_UP, room, FreighterLayout.CORRIDOR, BOARD_TO, Math.sin(turn) * BOARD_NEAR,
            -Math.cos(turn) * BOARD_NEAR, ROOM_BEFORE, at -> rightFits(layout, at));
        Direction behind = origin == null ? null : FreighterWalls.wallBehind(layout, origin);
        if (behind == null) {
            return;
        }
        Direction facing = behind.getOpposite();
        BlockState board = SkylinersRegistry.REPAIR_BOARD.get().defaultBlockState().setValue(WideScreenBlock.FACING, facing)
            .setValue(WideScreenBlock.TILTED, false);
        for (int part = 0; part < RepairBoardBlock.BOARD_COLUMNS; part++) {
            BlockPos at = origin.relative(WideScreenBlock.right(facing), part);
            layout.set(at.getX(), at.getY(), at.getZ(), board.setValue(WideScreenBlock.PART, part));
        }
    }

    private static boolean rightFits(HullLayout layout, BlockPos at) {
        Direction behind = FreighterWalls.wallBehind(layout, at);
        if (behind == null) {
            return false;
        }
        BlockPos right = at.relative(WideScreenBlock.right(behind.getOpposite()));
        BlockPos wall = right.relative(behind);
        BlockPos before = right.relative(behind.getOpposite());
        return layout.isOpen(right.getX(), right.getY(), right.getZ()) && layout.isOpen(before.getX(), before.getY(), before.getZ())
            && layout.stateAt(wall.getX(), wall.getY(), wall.getZ()).is(SkylinersRegistry.PADDED_BULKHEAD.get())
            && !FreighterFurnishings.inDoorway(before) && !FreighterFurnishings.inDoorway(at.relative(behind.getOpposite()));
    }

    private static void faultSpot(HullLayout layout, int deck, Spot spot) {
        LedPanelBlockEntity.Wedge room = new LedPanelBlockEntity.Wedge(BlockPos.ZERO, spot.room(), spot.room() + ROOM_TURN);
        double turn = Math.toRadians(spot.bearing());
        BlockPos at = FreighterWalls.nearest(layout, deck + spot.up(), room, SPOT_FROM, SPOT_TO, Math.sin(turn) * SPOT_NEAR,
            -Math.cos(turn) * SPOT_NEAR, ROOM_BEFORE, place -> !FreighterFurnishings.inDoorway(place));
        Direction behind = at == null ? null : FreighterWalls.wallBehind(layout, at);
        if (behind != null) {
            layout.set(at.getX(), at.getY(), at.getZ(), block(spot.kind()).setValue(FaultPanelBlock.FACING, behind.getOpposite()));
        }
    }

    private static BlockState block(FaultPanelBlock.Kind kind) {
        return (kind == FaultPanelBlock.Kind.PANEL ? SkylinersRegistry.FAULT_PANEL : SkylinersRegistry.LEAKY_PIPE).get().defaultBlockState();
    }
}
