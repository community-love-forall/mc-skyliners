package dev.skyliners.exterior;

import dev.skyliners.block.Mount;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

public class SatelliteDishBlock extends HullFittingBlock implements EntityBlock {
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final double TURN_TICKS = 600;
    private static final double SWEEP_TICKS = 360;
    private static final float WALL_TILT = 20;
    private static final float[] HELD_AT = {8, 8, 12};
    private static final long SPREAD = 0x9E3779B97F4A7C15L;
    private static final int SHAPE_STEP = 2;
    private final Dish dish;
    private final Map<Integer, VoxelShape> shapesByTurn = new ConcurrentHashMap<>();

    public record Dish(float[] floor, float[] wall, float[] ceiling, float scale, float tilt, float sweep) {
    }

    public enum Part implements StringRepresentable {
        MOUNT,
        DISH;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SatelliteDishBlock(Properties properties, Outline outline, Dish dish) {
        super(properties, outline);
        this.dish = dish;
        registerDefaultState(defaultBlockState().setValue(PART, Part.MOUNT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART);
    }

    public Dish dish() {
        return dish;
    }

    public float[] pivot(Mount mount) {
        return switch (mount) {
            case FLOOR -> dish.floor();
            case WALL -> dish.wall();
            case CEILING -> dish.ceiling();
        };
    }

    public static double time(BlockPos pos, double gameTime) {
        return gameTime + Math.floorMod(pos.asLong() * SPREAD, (long) TURN_TICKS);
    }

    public double turn(Mount mount, double time) {
        if (mount == Mount.WALL) {
            return dish.sweep() * Math.sin(2 * Math.PI * (time % SWEEP_TICKS) / SWEEP_TICKS);
        }
        return 360 * (time % TURN_TICKS) / TURN_TICKS;
    }

    public Matrix4f pose(Mount mount, Direction facing, double turn) {
        float[] pivot = pivot(mount);
        float tilt = mount == Mount.FLOOR ? dish.tilt() : mount == Mount.WALL ? WALL_TILT : -dish.tilt();
        return new Matrix4f()
            .translate(0.5F, 0, 0.5F).rotateY((float) Math.toRadians(180 - facing.toYRot())).translate(-0.5F, 0, -0.5F)
            .translate(pivot[0] / 16, pivot[1] / 16, pivot[2] / 16)
            .rotateY((float) Math.toRadians(turn)).rotateX((float) Math.toRadians(tilt))
            .scale(dish.scale())
            .translate(-HELD_AT[0] / 16, -HELD_AT[1] / 16, -HELD_AT[2] / 16);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape mount = getShape(state, level, pos, context);
        if (state.getValue(PART) != Part.MOUNT || pos.equals(BlockPos.ZERO) || !(level instanceof Level world)) {
            return mount;
        }
        Mount put = state.getValue(MOUNT);
        Direction facing = state.getValue(FACING);
        int steps = 360 / SHAPE_STEP;
        int step = Math.floorMod((int) Math.round(turn(put, time(pos, world.getGameTime())) / SHAPE_STEP), steps);
        int key = (put.ordinal() * 4 + facing.get2DDataValue()) * steps + step;
        return shapesByTurn.computeIfAbsent(key, ignored -> Shapes.or(mount, DishShape.of(pose(put, facing, step * SHAPE_STEP), dish.scale())));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SatelliteDishBlockEntity(pos, state);
    }
}
