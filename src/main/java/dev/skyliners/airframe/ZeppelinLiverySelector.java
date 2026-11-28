package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LiverySelectorBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinLiverySelector implements ZeppelinPiece {
    private static final int BACK = 8;
    private static final int UP = 1;

    private final ZeppelinLayout layout;

    ZeppelinLiverySelector(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.LIVERY_BOARD.get();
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
        for (int part = 0; part < LiverySelectorBlock.SELECTOR_COLUMNS; part++) {
            if (!roomAt(x, y, first + part)) {
                return;
            }
        }
        BlockState selector = SkylinersRegistry.LIVERY_SELECTOR.get().defaultBlockState().setValue(LiverySelectorBlock.FACING, Direction.WEST);
        for (int part = 0; part < LiverySelectorBlock.SELECTOR_COLUMNS; part++) {
            layout.set(x, y, first + part, selector.setValue(LiverySelectorBlock.PART, part));
        }
    }

    private boolean roomAt(int x, int y, int z) {
        return layout.stateAt(x, y, z).isAir() && !layout.stateAt(x + 1, y, z).isAir();
    }
}
