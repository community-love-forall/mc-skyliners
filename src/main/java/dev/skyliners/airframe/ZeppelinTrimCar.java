package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BubbleLevelBlock;
import dev.skyliners.block.HelmBlock;
import dev.skyliners.block.TrimWinchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ZeppelinTrimCar implements ZeppelinPiece {
    private static final int RAIL_ACROSS = 1;
    private static final int RAIL_LENGTH = 120;
    private static final double RAIL_MIDDLE = 95.5;
    private static final int WHEEL_BACK = 5;
    private static final int LEVEL_BACK = 4;

    private final ZeppelinLayout layout;

    ZeppelinTrimCar(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.TRIM_CAR.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int rail = layout.gangwayRow() - 1;
        int front = (int) Math.round(RAIL_MIDDLE * layout.scale()) - RAIL_LENGTH / 2;
        if (!clear(rail, front) || !clear(rail - 1, front)) {
            return;
        }
        for (int z = front; z <= front + RAIL_LENGTH; z++) {
            layout.set(RAIL_ACROSS, rail, z, SkylinersRegistry.ZEPPELIN_GIRDER.get().defaultBlockState());
        }
        BlockPos winch = new BlockPos(RAIL_ACROSS, rail - 1, front);
        layout.set(winch.getX(), winch.getY(), winch.getZ(), SkylinersRegistry.TRIM_WINCH.get().defaultBlockState());
        int middle = RAIL_LENGTH / 2;
        layout.set(winch.getX(), winch.getY(), winch.getZ() + middle, SkylinersRegistry.TRIM_CAR.get().defaultBlockState());
        BlockPos wheel = controlCar();
        layout.fit(winch, (blockEntity, rotation) -> {
            if (blockEntity instanceof TrimWinchBlockEntity rigged) {
                rigged.rig(rotation.rotate(Direction.SOUTH), RAIL_LENGTH, middle, wheel.subtract(winch).rotate(rotation));
            }
        });
    }

    private boolean clear(int y, int front) {
        for (int z = front; z <= front + RAIL_LENGTH; z++) {
            if (!layout.isOpen(RAIL_ACROSS, y, z)) {
                return false;
            }
        }
        return true;
    }

    private BlockPos controlCar() {
        ZeppelinLayout.Car car = layout.car();
        int x = car.half() - 1;
        int y = car.floor() + 1;
        BlockPos wheel = new BlockPos(x, y, car.front() + WHEEL_BACK);
        if (layout.stateAt(x, y, wheel.getZ()).isAir()) {
            layout.set(x, y, wheel.getZ(), SkylinersRegistry.TRIM_WHEEL.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.EAST));
        }
        if (layout.stateAt(x, y, car.front() + LEVEL_BACK).isAir()) {
            layout.set(x, y, car.front() + LEVEL_BACK, SkylinersRegistry.BUBBLE_LEVEL.get().defaultBlockState().setValue(BubbleLevelBlock.FACING, Direction.EAST));
        }
        return wheel;
    }
}
