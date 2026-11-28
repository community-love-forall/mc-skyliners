package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Mount;
import dev.skyliners.bowling.BallReturnBlock;
import dev.skyliners.bowling.BowlingLaneBlock;
import dev.skyliners.bowling.BowlingPinBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterBowling {
    private static final int LANE_WIDTH = 4;
    private static final int LANE_ROWS = 20;
    private static final int LEAST_ROWS = 12;
    private static final int[][] RACK = {{0, 1, 2, 3}, {0, 1, 2}, {1, 2}, {1}};
    private static final boolean[] RACK_SHIFTED = {false, true, false, true};
    private static final int TUNNEL_REACH = 24;
    private static final int FIRST_ROW_ASTERN = FreighterEngineBays.HOUSING_ALONG + 2;
    private static final int TIP_REACH = 16;

    private final HullLayout layout;
    private final int deck;

    private FreighterBowling(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck, @Nullable BlockPos jetRelay) {
        if (SkylinersConfig.FREIGHTER_BOWLING.get() && jetRelay != null) {
            new FreighterBowling(layout, deck).lay(jetRelay.getZ() + FIRST_ROW_ASTERN);
        }
    }

    private void lay(int firstRow) {
        int inner = tunnelEdge(firstRow);
        if (inner < 0) {
            return;
        }
        int from = inner + 1;
        int end = firstRow;
        while (end > firstRow - TIP_REACH && laneOpen(from, end - 1)) {
            end--;
        }
        int rows = 0;
        while (rows < LANE_ROWS && laneOpen(from, end + 1 + rows)) {
            rows++;
        }
        if (rows < LEAST_ROWS) {
            return;
        }
        boards(from, end + 1, rows);
        rack(from, end + 1);
        BlockState ballReturn = SkylinersRegistry.BALL_RETURN.get().defaultBlockState()
            .setValue(BallReturnBlock.MOUNT, Mount.FLOOR).setValue(BallReturnBlock.FACING, Direction.EAST);
        layout.set(from, deck + 1, end + rows, ballReturn);
    }

    private void boards(int from, int first, int rows) {
        BlockState board = SkylinersRegistry.BOWLING_LANE.get().defaultBlockState().setValue(BowlingLaneBlock.FACING, Direction.NORTH);
        for (int cell = 0; cell < LANE_WIDTH * rows; cell++) {
            layout.set(from + cell % LANE_WIDTH, deck + 1, first + cell / LANE_WIDTH, board);
        }
    }

    private void rack(int from, int first) {
        BlockState pin = SkylinersRegistry.BOWLING_PIN.get().defaultBlockState()
            .setValue(BowlingPinBlock.FACING, Direction.SOUTH).setValue(BowlingPinBlock.ON_LANE, true);
        for (int row = 0; row < RACK.length; row++) {
            for (int across : RACK[row]) {
                layout.set(from + across, deck + 1, first + row, pin.setValue(BowlingPinBlock.SHIFTED, RACK_SHIFTED[row]));
            }
        }
    }

    private boolean laneOpen(int from, int z) {
        for (int across = 0; across < LANE_WIDTH; across++) {
            if (!openInside(from + across, deck + 1, z) || !openInside(from + across, deck + 2, z)) {
                return false;
            }
        }
        return true;
    }

    private int tunnelEdge(int z) {
        for (int x = 0; x <= TUNNEL_REACH; x++) {
            if (openInside(x, deck + 1, z) || layout.stateAt(x, deck + 1, z).is(SkylinersRegistry.LED_STRIP.get())) {
                return x;
            }
        }
        return -1;
    }

    private boolean openInside(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) < 0;
    }
}
