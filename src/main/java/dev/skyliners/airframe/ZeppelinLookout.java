package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LookoutGlassBlock;
import net.minecraft.core.Direction;

final class ZeppelinLookout implements ZeppelinPiece {
    private static final int AFT = 5;
    private static final int IN = 2;

    private final ZeppelinLayout layout;

    ZeppelinLookout(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.LOOKOUT.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int x = -car.half() + IN;
        int y = car.floor() + 1;
        int z = car.lounge() + AFT;
        if (layout.stateAt(x, y, z).isAir()) {
            layout.set(x, y, z, SkylinersRegistry.LOOKOUT_GLASS.get().defaultBlockState().setValue(LookoutGlassBlock.FACING, Direction.WEST));
        }
    }
}
