package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RungLadderBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketLadder implements RocketPiece {
    private static final int BESIDE = 2;

    private final RocketLayout layout;

    RocketLadder(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return !SkylinersConfig.ROCKET_AIRSTAIRS.get();
    }

    @Override
    public void build() {
        if (layout.floors().isEmpty()) {
            return;
        }
        int floor = layout.floors().getFirst();
        int skin = layout.frontSkin(BESIDE, floor);
        int column = skin - 1;
        BlockState fabric = SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState();
        BlockState ladder = SkylinersRegistry.POOL_LADDER.get().defaultBlockState().setValue(RungLadderBlock.FACING, Direction.NORTH);
        for (int y = 0; y <= floor; y++) {
            layout.set(BESIDE, y, column, fabric);
            layout.set(BESIDE, y, column - 1, ladder.setValue(RungLadderBlock.TOP, y == floor));
        }
        for (int x = -BESIDE + 1; x < BESIDE; x++) {
            step(x, floor, column);
        }
    }

    private void step(int x, int floor, int column) {
        for (int z = column; z < layout.frontSkin(x, floor); z++) {
            layout.set(x, floor, z, SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState());
        }
    }
}
