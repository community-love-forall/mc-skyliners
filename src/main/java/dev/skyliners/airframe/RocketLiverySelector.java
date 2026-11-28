package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LiverySelectorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class RocketLiverySelector implements RocketPiece {
    private final RocketLayout layout;

    RocketLiverySelector(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.LIVERY_BOARD.get();
    }

    @Override
    public void build() {
        BlockPos wing = layout.flightDeck().cameraWing();
        if (wing == null) {
            return;
        }
        BlockState selector = SkylinersRegistry.LIVERY_SELECTOR.get().defaultBlockState().setValue(LiverySelectorBlock.FACING, Direction.WEST);
        for (int part = 0; part < LiverySelectorBlock.SELECTOR_COLUMNS; part++) {
            layout.set(wing.getX(), wing.getY(), wing.getZ() + part, selector.setValue(LiverySelectorBlock.PART, part));
        }
    }
}
