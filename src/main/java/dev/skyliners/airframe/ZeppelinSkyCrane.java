package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CraneWinchBlock;
import net.minecraft.core.Direction;

final class ZeppelinSkyCrane implements ZeppelinPiece {
    private static final int STARBOARD = 2;
    private static final int FORWARD = 4;

    private final ZeppelinLayout layout;

    ZeppelinSkyCrane(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SKY_CRANE.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int y = car.floor() + 1;
        int z = car.back() - FORWARD;
        if (layout.stateAt(STARBOARD, y, z).isAir() && layout.stateAt(STARBOARD, y + 1, z).isAir() && !layout.stateAt(STARBOARD, car.floor(), z).isAir()) {
            layout.set(STARBOARD, y, z, SkylinersRegistry.CRANE_WINCH.get().defaultBlockState().setValue(CraneWinchBlock.FACING, Direction.NORTH));
        }
    }
}
