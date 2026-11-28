package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ShipsPlaqueBlock;
import net.minecraft.core.Direction;

final class ZeppelinChristening implements ZeppelinPiece {
    private static final int PORT = 3;
    private static final int UP = 2;

    private final ZeppelinLayout layout;

    ZeppelinChristening(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.CHRISTENING.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int y = car.floor() + UP;
        int z = car.back() - 1;
        if (layout.stateAt(-PORT, y, z).isAir() && !layout.stateAt(-PORT, y, car.back()).isAir()) {
            layout.set(-PORT, y, z, SkylinersRegistry.SHIPS_PLAQUE.get().defaultBlockState().setValue(ShipsPlaqueBlock.FACING, Direction.NORTH));
        }
    }
}
