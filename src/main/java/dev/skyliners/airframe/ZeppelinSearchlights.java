package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SearchlightHandleBlock;
import dev.skyliners.block.SearchlightHandleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ZeppelinSearchlights implements ZeppelinPiece {
    private static final int LIGHT_IN = 1;
    private static final int LIGHT_AFT = 1;
    private static final int HANDLE_OUT = 2;
    private static final int HANDLE_AFT = 3;
    private static final int[] SIDES = {-1, 1};

    private final ZeppelinLayout layout;

    ZeppelinSearchlights(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SEARCHLIGHTS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        for (int side : SIDES) {
            BlockPos light = new BlockPos(side * (car.half() - LIGHT_IN), car.floor() - 1, car.front() + LIGHT_AFT);
            BlockPos handle = new BlockPos(side * HANDLE_OUT, car.floor() + 1, car.lounge() + HANDLE_AFT);
            if (layout.isOpen(light.getX(), light.getY(), light.getZ()) && layout.stateAt(handle.getX(), handle.getY(), handle.getZ()).isAir()) {
                rig(light, handle);
            }
        }
    }

    private void rig(BlockPos light, BlockPos handle) {
        layout.set(light.getX(), light.getY(), light.getZ(), SkylinersRegistry.SEARCHLIGHT.get().defaultBlockState());
        layout.set(handle.getX(), handle.getY(), handle.getZ(),
            SkylinersRegistry.SEARCHLIGHT_HANDLE.get().defaultBlockState().setValue(SearchlightHandleBlock.FACING, Direction.NORTH));
        layout.fit(handle, (blockEntity, rotation) -> {
            if (blockEntity instanceof SearchlightHandleBlockEntity rigged) {
                rigged.rig(light.subtract(handle).rotate(rotation));
            }
        });
    }
}
