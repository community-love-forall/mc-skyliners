package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RocketControlBlock;
import dev.skyliners.block.RocketControlBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;

final class RocketCockpitControls implements RocketPiece {
    private record Spot(Supplier<? extends Block> control, int right, int ahead) {
    }

    private static final List<Spot> SPOTS = List.of(
        new Spot(SkylinersRegistry.ROCKET_BOOST_BUTTON, 0, 1),
        new Spot(SkylinersRegistry.ROCKET_MODE_KNOB, 1, 0),
        new Spot(SkylinersRegistry.ROCKET_STABILITY_SWITCH, 1, 1),
        new Spot(SkylinersRegistry.ROCKET_ABORT_HANDLE, -1, 1),
        new Spot(SkylinersRegistry.ROCKET_LAUNCH_KEY, -1, 0));

    private final RocketLayout layout;

    RocketCockpitControls(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_COCKPIT_CONTROLS.get();
    }

    @Override
    public void build() {
        BlockPos head = layout.autopilot();
        if (head == null) {
            return;
        }
        for (Spot spot : SPOTS) {
            if (!place(head, spot)) {
                return;
            }
        }
    }

    private boolean place(BlockPos head, Spot spot) {
        BlockPos at = head.offset(spot.right(), 0, -spot.ahead());
        if (!layout.isOpen(at.getX(), at.getY(), at.getZ()) || !layout.inside(at.getX(), at.getY(), at.getZ())) {
            return false;
        }
        layout.set(at.getX(), at.getY(), at.getZ(), spot.control().get().defaultBlockState().setValue(RocketControlBlock.FACING, Direction.SOUTH));
        BlockPos toHead = head.subtract(at);
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof RocketControlBlockEntity control) {
                control.link(toHead.rotate(rotation));
            }
        });
        return true;
    }
}
