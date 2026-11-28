package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;

final class ZeppelinHornCord implements ZeppelinPiece {
    private static final int OUT = 2;
    private static final int BACK = 5;

    private final ZeppelinLayout layout;

    ZeppelinHornCord(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.HORN.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int y = car.roof() - 1;
        int z = car.front() + BACK;
        if (layout.stateAt(OUT, y, z).isAir() && !layout.stateAt(OUT, car.roof(), z).isAir()) {
            layout.set(OUT, y, z, SkylinersRegistry.HORN_CORD.get().defaultBlockState());
        }
    }
}
