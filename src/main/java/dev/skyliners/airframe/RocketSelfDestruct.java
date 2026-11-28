package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.block.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class RocketSelfDestruct implements RocketPiece {
    private final RocketLayout layout;

    RocketSelfDestruct(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.SELF_DESTRUCT.get();
    }

    @Override
    public void build() {
        BlockPos head = layout.autopilot();
        BlockPos at = layout.flightDeck().selfDestruct();
        if (head == null || at == null || !layout.isOpen(at.getX(), at.getY(), at.getZ()) || !layout.inside(at.getX(), at.getY(), at.getZ())) {
            return;
        }
        layout.set(at.getX(), at.getY(), at.getZ(), SelfDestructFitting.button(Mount.FLOOR, Direction.NORTH));
        layout.fit(at, SelfDestructFitting.linkedTo(at, head));
    }
}
