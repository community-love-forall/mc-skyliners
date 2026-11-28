package dev.skyliners.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MountedModule {
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.CEILING, Mount.WALL, Mount.FLOOR);

    private MountedModule() {
    }

    public static BlockState place(BlockPlaceContext context, BlockState base) {
        Direction placer = context.getHorizontalDirection().getOpposite();
        Direction toward = Mounting.support(context, MOUNT.getPossibleValues());
        if (toward == null) {
            return base.setValue(MOUNT, Mount.FLOOR).setValue(HorizontalDirectionalBlock.FACING, placer);
        }
        Mount mount = Mount.against(toward);
        return base.setValue(MOUNT, mount).setValue(HorizontalDirectionalBlock.FACING, mount == Mount.WALL ? toward.getOpposite() : placer);
    }

    public static Mount of(BlockState state) {
        return state.hasProperty(MOUNT) ? state.getValue(MOUNT) : Mount.FLOOR;
    }

    public static int tilt(Mount mount) {
        return switch (mount) {
            case FLOOR -> 0;
            case WALL -> 90;
            case CEILING -> 180;
        };
    }

    static Map<Mount, Map<Direction, VoxelShape>> shapes(VoxelShape north) {
        Map<Mount, Map<Direction, VoxelShape>> shapes = new EnumMap<>(Mount.class);
        for (Mount mount : Mount.values()) {
            shapes.put(mount, TurnedShapes.of(tipped(north, mount)));
        }
        return shapes;
    }

    static VoxelShape shape(Map<Mount, Map<Direction, VoxelShape>> shapes, BlockState state) {
        return shapes.get(of(state)).get(state.getValue(HorizontalDirectionalBlock.FACING));
    }

    private static VoxelShape tipped(VoxelShape north, Mount mount) {
        if (mount == Mount.FLOOR) {
            return north;
        }
        VoxelShape[] shape = {Shapes.empty()};
        north.forAllBoxes((x0, y0, z0, x1, y1, z1) -> shape[0] = Shapes.or(shape[0], mount == Mount.WALL
            ? Shapes.box(x0, z0, 1 - y1, x1, z1, 1 - y0)
            : Shapes.box(x0, 1 - y1, 1 - z1, x1, 1 - y0, 1 - z0)));
        return shape[0];
    }
}
