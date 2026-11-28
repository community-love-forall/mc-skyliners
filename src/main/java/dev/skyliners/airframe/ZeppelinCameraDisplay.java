package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.TailCameraDisplayBlock;
import dev.skyliners.block.TailCameraDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinCameraDisplay implements ZeppelinPiece {
    private static final int BACK = 8;
    private static final int UP = 2;

    private final ZeppelinLayout layout;

    ZeppelinCameraDisplay(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.CAMERA_DISPLAY.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int x = car.half() - 1;
        int y = car.floor() + UP;
        int first = car.front() + BACK;
        int parts = TailCameraDisplayBlock.LARGE_COLUMNS * TailCameraDisplayBlock.LARGE_ROWS;
        for (int part = 0; part < parts; part++) {
            if (!roomAt(x, y + part / TailCameraDisplayBlock.LARGE_COLUMNS, first + part % TailCameraDisplayBlock.LARGE_COLUMNS)) {
                return;
            }
        }
        BlockState display = SkylinersRegistry.TAIL_CAMERA_DISPLAY.get().defaultBlockState()
            .setValue(TailCameraDisplayBlock.FACING, Direction.WEST)
            .setValue(TailCameraDisplayBlock.LARGE, true);
        for (int part = 0; part < parts; part++) {
            int column = part % TailCameraDisplayBlock.LARGE_COLUMNS;
            layout.set(x, y + part / TailCameraDisplayBlock.LARGE_COLUMNS, first + column, display.setValue(TailCameraDisplayBlock.PART, part));
        }
        layout.fit(new BlockPos(x, y, first), (blockEntity, rotation) -> {
            if (blockEntity instanceof TailCameraDisplayBlockEntity shown) {
                shown.look(ZeppelinCamera.FLYBY);
            }
        });
    }

    private boolean roomAt(int x, int y, int z) {
        return layout.stateAt(x, y, z).isAir() && !layout.stateAt(x + 1, y, z).isAir();
    }
}
