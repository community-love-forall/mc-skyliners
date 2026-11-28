package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FrankingMachineBlock;
import net.minecraft.core.Direction;

final class ZeppelinPost implements ZeppelinPiece {
    private static final int STARBOARD = 3;
    private static final int AFT = 11;

    private final ZeppelinLayout layout;

    ZeppelinPost(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.ZEPPELIN_POST.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        int y = car.floor() + 1;
        int z = car.front() + AFT;
        if (layout.stateAt(STARBOARD, y, z).isAir() && !layout.stateAt(STARBOARD, car.floor(), z).isAir()) {
            layout.set(STARBOARD, y, z, SkylinersRegistry.FRANKING_MACHINE.get().defaultBlockState().setValue(FrankingMachineBlock.FACING, Direction.WEST));
        }
    }
}
