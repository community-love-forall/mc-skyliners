package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BoostButtonBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

final class ZeppelinBoost implements ZeppelinPiece {
    private static final int ACROSS = 1;
    private static final int UP = 1;
    private static final Boosters HALF_BOOSTERS = new Boosters(new int[] {2}, 7);
    private static final Boosters FULL_BOOSTERS = new Boosters(new int[] {3, 6}, 10);
    private static final int RING_BOOSTERS = 8;

    private final ZeppelinLayout layout;

    private record Boosters(int[] rings, int rise) {
    }

    ZeppelinBoost(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SPEED_BOOST.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        ZeppelinLayout.Car car = layout.car();
        BlockPos button = new BlockPos(ACROSS, car.floor() + UP, car.front() + 1);
        if (!layout.stateAt(button.getX(), button.getY(), button.getZ()).isAir() || layout.isOpen(button.getX(), button.getY(), button.getZ() - 1)) {
            return;
        }
        List<BlockPos> relays = new ArrayList<>();
        Boosters boosters = boosters(layout.hullSize());
        int middle = layout.axis() + boosters.rise();
        for (int ring : boosters.rings()) {
            for (int booster = 0; booster < RING_BOOSTERS; booster++) {
                double round = Math.PI / RING_BOOSTERS + 2 * Math.PI * booster / RING_BOOSTERS;
                booster((int) Math.round(ring * Math.cos(round)), middle + (int) Math.round(ring * Math.sin(round)), relays);
            }
        }
        if (relays.isEmpty()) {
            return;
        }
        layout.set(button.getX(), button.getY(), button.getZ(), SkylinersRegistry.BOOST_BUTTON.get().defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH));
        List<BlockPos> offsets = relays.stream().map(relay -> relay.subtract(button)).toList();
        layout.fit(button, (blockEntity, rotation) -> {
            if (blockEntity instanceof BoostButtonBlockEntity rigged) {
                rigged.rig(offsets.stream().map(offset -> offset.rotate(rotation)).toList());
            }
        });
    }

    private static Boosters boosters(ZeppelinSize size) {
        return switch (size) {
            case HALF -> HALF_BOOSTERS;
            case FULL -> FULL_BOOSTERS;
        };
    }

    private void booster(int x, int y, List<BlockPos> relays) {
        for (int z = layout.length() + 1; z > layout.length() / 2; z--) {
            if (!layout.isOpen(x, y, z - 1)) {
                if (cover(layout.stateAt(x, y, z - 1)) && layout.isOpen(x, y, z) && layout.booster(x, y, z, Direction.NORTH)) {
                    relays.add(layout.relay(x, y, z - 1));
                }
                return;
            }
        }
    }

    private static boolean cover(BlockState state) {
        return state.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || state.is(SkylinersRegistry.ZEPPELIN_FABRIC.get());
    }
}
