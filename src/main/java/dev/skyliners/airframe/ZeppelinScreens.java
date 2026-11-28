package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.PassengerScreenBlock;
import dev.skyliners.block.ScreenStandBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

final class ZeppelinScreens implements ZeppelinPiece {
    private static final int CHAIR_REACH = 4;
    private static final int CAR_SCREEN_OUT = 4;
    private static final int CAR_SCREEN_UP = 2;

    private final ZeppelinLayout layout;

    ZeppelinScreens(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.ZEPPELIN_SCREENS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int y = layout.upperDeckRow() + 1;
        for (int z = layout.deckFront(); z <= layout.deckBack(); z++) {
            beforeChair(y, z, 1);
            beforeChair(y, z, -1);
        }
        ZeppelinLayout.Car car = layout.car();
        int x = -CAR_SCREEN_OUT;
        int up = car.floor() + CAR_SCREEN_UP;
        int z = car.back() - 1;
        if (layout.stateAt(x, up, z).isAir()) {
            layout.set(x, up, z, screen(Direction.NORTH));
        }
    }

    private void beforeChair(int y, int z, int side) {
        Direction out = side > 0 ? Direction.EAST : Direction.WEST;
        int wall = layout.wallX(y, z);
        for (int in = CHAIR_REACH; in >= 1; in--) {
            int x = side * (wall - in);
            if (facingOut(layout.stateAt(x, y, z), out) && layout.isOpen(x + side, y, z) && layout.isOpen(x + side, y + 1, z)) {
                layout.set(x + side, y, z, stand(out.getOpposite()));
                layout.set(x + side, y + 1, z, screen(out.getOpposite()));
                return;
            }
        }
    }

    private static boolean facingOut(BlockState state, Direction out) {
        return state.getBlock() instanceof CabinSeatBlock && state.getValue(CabinSeatBlock.FACING) == out
            && state.getValue(CabinSeatBlock.HALF) == DoubleBlockHalf.LOWER;
    }

    private static BlockState stand(Direction facing) {
        return SkylinersRegistry.SCREEN_STAND.get().defaultBlockState().setValue(ScreenStandBlock.FACING, facing);
    }

    private static BlockState screen(Direction facing) {
        return SkylinersRegistry.PASSENGER_SCREEN.get().defaultBlockState().setValue(PassengerScreenBlock.FACING, facing);
    }
}
