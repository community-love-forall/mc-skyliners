package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BannerCleatBlock;
import net.minecraft.core.Direction;

final class ZeppelinTowedBanner implements ZeppelinPiece {
    private static final int STARBOARD = 2;
    private static final int UP = 1;

    private final ZeppelinLayout layout;

    ZeppelinTowedBanner(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.TOWED_BANNER.get();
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
        if (layout.stateAt(STARBOARD, y, z).isAir() && !layout.stateAt(STARBOARD, y, car.back()).isAir()) {
            layout.set(STARBOARD, y, z, SkylinersRegistry.BANNER_CLEAT.get().defaultBlockState().setValue(BannerCleatBlock.FACING, Direction.NORTH));
        }
    }
}
