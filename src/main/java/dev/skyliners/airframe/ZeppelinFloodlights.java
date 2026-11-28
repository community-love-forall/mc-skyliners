package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FloodlightBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinFloodlights implements ZeppelinPiece {
    private static final int CAR_OUT = 2;
    private static final int CAR_AFT = 3;
    private static final double[] KEEL_SHARES = {0.3, 0.42, 0.58, 0.7};
    private static final int[] SIDES = {-1, 1};

    private final ZeppelinLayout layout;

    ZeppelinFloodlights(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.FLOODLIGHTS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        for (int side : SIDES) {
            hang(side * CAR_OUT, car.floor() - 1, car.front() + CAR_AFT);
        }
        for (double share : KEEL_SHARES) {
            keel((int) Math.round(layout.length() * share));
        }
    }

    private void keel(int z) {
        int y = 1;
        while (y < layout.axis() && layout.stateAt(0, y, z).isAir()) {
            y++;
        }
        BlockState above = layout.stateAt(0, y, z);
        if (above.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || above.is(SkylinersRegistry.ZEPPELIN_FABRIC.get())) {
            hang(0, y - 1, z);
        }
    }

    private void hang(int x, int y, int z) {
        if (layout.isOpen(x, y, z) && !layout.isOpen(x, y + 1, z)) {
            layout.set(x, y, z, SkylinersRegistry.FLOODLIGHT.get().defaultBlockState().setValue(FloodlightBlock.FACING, Direction.NORTH));
            layout.fixToCover(x, y, z, Direction.UP);
        }
    }
}
