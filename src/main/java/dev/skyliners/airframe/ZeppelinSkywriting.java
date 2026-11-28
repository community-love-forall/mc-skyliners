package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SkywritingBoardBlock;
import dev.skyliners.block.SkywritingBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ZeppelinSkywriting implements ZeppelinPiece {
    private static final int UP = 2;
    private static final int AFT = 4;
    private static final int BELOW = 3;

    private final ZeppelinLayout layout;

    ZeppelinSkywriting(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SKYWRITING.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        BlockPos board = new BlockPos(car.half() - 1, car.floor() + UP, car.lounge() + AFT);
        if (!layout.stateAt(board.getX(), board.getY(), board.getZ()).isAir()) {
            return;
        }
        layout.set(board.getX(), board.getY(), board.getZ(),
            SkylinersRegistry.SKYWRITING_BOARD.get().defaultBlockState().setValue(SkywritingBoardBlock.FACING, Direction.WEST));
        double middle = layout.liftMiddle();
        BlockPos smoke = new BlockPos(0, (int) Math.floor(layout.belly(middle)) - BELOW, (int) Math.floor(middle));
        layout.fit(board, (blockEntity, rotation) -> {
            if (blockEntity instanceof SkywritingBoardBlockEntity rigged) {
                rigged.rig(smoke.subtract(board).rotate(rotation));
            }
        });
    }
}
