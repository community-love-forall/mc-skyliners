package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ClimbingRopeBlock;
import dev.skyliners.block.EngineRepeaterBlock;
import dev.skyliners.block.EngineRepeaterBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinEngineRooms implements ZeppelinPiece {
    private static final int ROPE_FOOT = 2;
    private static final Room FULL_ROOM = new Room(2, 3, 6, 3);
    private static final Room HALF_ROOM = new Room(1, 2, 4, 2);

    private record Room(int floorBelow, int lampAbove, int floorReach, int hatchAft) {
    }

    private final ZeppelinLayout layout;

    ZeppelinEngineRooms(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.ENGINE_REPEATERS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        List<BlockPos> cars = layout.engineCars();
        for (int engine = 0; engine < cars.size(); engine++) {
            fitOut(engine, cars.get(engine));
        }
    }

    private static Room room(ZeppelinSize size) {
        return switch (size) {
            case HALF -> HALF_ROOM;
            case FULL -> FULL_ROOM;
        };
    }

    private void fitOut(int engine, BlockPos middle) {
        Room room = room(layout.hullSize());
        int floor = middle.getY() - room.floorBelow();
        BlockState grating = SkylinersRegistry.ZEPPELIN_CATWALK.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(middle.getX() - 1, floor, middle.getZ() - room.floorReach(), middle.getX() + 1, floor,
            middle.getZ() + room.floorReach())) {
            inside(at, grating);
        }
        BlockPos lamp = middle.above(room.lampAbove());
        if (layout.stateAt(lamp.getX(), lamp.getY(), lamp.getZ()).is(SkylinersRegistry.ZEPPELIN_FABRIC.get())) {
            layout.set(lamp.getX(), lamp.getY(), lamp.getZ(), SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState());
        }
        BlockPos repeater = new BlockPos(middle.getX(), floor + 1, middle.getZ() - room.floorReach());
        if (inside(repeater, SkylinersRegistry.ENGINE_REPEATER.get().defaultBlockState().setValue(EngineRepeaterBlock.FACING, Direction.NORTH))) {
            layout.fit(repeater, (blockEntity, rotation) -> {
                if (blockEntity instanceof EngineRepeaterBlockEntity standing) {
                    standing.standBy(engine);
                }
            });
        }
        rope(middle.getX(), floor, middle.getZ() + room.hatchAft());
    }

    private boolean inside(BlockPos at, BlockState state) {
        if (!layout.stateAt(at.getX(), at.getY(), at.getZ()).isAir() || layout.isOpen(at.getX(), at.getY(), at.getZ())) {
            return false;
        }
        layout.set(at.getX(), at.getY(), at.getZ(), state);
        return true;
    }

    private void rope(int x, int top, int z) {
        int foot = top - 1;
        while (foot > ROPE_FOOT && layout.isOpen(x, foot - 1, z)) {
            foot--;
        }
        for (int y = foot; y <= top; y++) {
            layout.set(x, y, z, SkylinersRegistry.CLIMBING_ROPE.get().defaultBlockState().setValue(ClimbingRopeBlock.UP, y < top)
                .setValue(ClimbingRopeBlock.DOWN, y > foot));
        }
    }
}
