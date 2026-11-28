package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.OvalWindowPieceBlock;
import dev.skyliners.block.WindowDimmerBlock;
import dev.skyliners.block.WindowDimmerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class RocketWindowDimmers implements RocketPiece {
    private static final int DIMMER_X = -1;
    private static final int DIMMER_Z = -RocketLayout.SHAFT - 1;
    private static final int[] DIMMER_UP = {2, 3};
    private static final int SKIN_REACH = 2;

    private final RocketLayout layout;

    RocketWindowDimmers(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_WINDOW_DIMMERS.get();
    }

    @Override
    public void build() {
        List<Integer> floors = layout.floors();
        for (int story = 0; story < floors.size(); story++) {
            List<BlockPos> windows = windows(floors.get(story) + 1, layout.storyTop(story));
            BlockPos dimmer = place(floors.get(story));
            if (!windows.isEmpty() && dimmer != null) {
                dimmer(dimmer, windows);
            }
        }
    }

    @Nullable
    private BlockPos place(int floor) {
        for (int up : DIMMER_UP) {
            if (layout.isOpen(DIMMER_X, floor + up, DIMMER_Z)) {
                return new BlockPos(DIMMER_X, floor + up, DIMMER_Z);
            }
        }
        return null;
    }

    private List<BlockPos> windows(int lowest, int highest) {
        List<BlockPos> windows = new ArrayList<>();
        for (int y = lowest; y <= highest; y++) {
            windowsAt(y, windows);
        }
        return windows;
    }

    private void windowsAt(int y, List<BlockPos> windows) {
        int out = (int) Math.ceil(layout.radius()) + SKIN_REACH;
        int across = 2 * out + 1;
        for (int block = 0; block < across * across; block++) {
            int x = block / across - out;
            int z = block % across - out;
            if (layout.stateAt(x, y, z).getBlock() instanceof OvalWindowPieceBlock) {
                windows.add(new BlockPos(x, y, z));
            }
        }
    }

    private void dimmer(BlockPos at, List<BlockPos> windows) {
        BlockPos low = windows.getFirst();
        BlockPos high = windows.getFirst();
        for (BlockPos window : windows) {
            low = BlockPos.min(low, window);
            high = BlockPos.max(high, window);
        }
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.WINDOW_DIMMER.get().defaultBlockState().setValue(WindowDimmerBlock.FACING, Direction.NORTH));
        BlockPos from = low.subtract(at);
        BlockPos to = high.subtract(at);
        int dim = laid(windows);
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof WindowDimmerBlockEntity dimmer) {
                dimmer.story(from.rotate(rotation), to.rotate(rotation), dim);
            }
        });
    }

    private int laid(List<BlockPos> windows) {
        int dim = dimAt(windows.getFirst());
        for (BlockPos window : windows) {
            if (dimAt(window) != dim) {
                return WindowDimmerBlockEntity.UNSET;
            }
        }
        return dim;
    }

    private int dimAt(BlockPos window) {
        return layout.stateAt(window.getX(), window.getY(), window.getZ()).getValue(OvalWindowPieceBlock.DIM);
    }
}
