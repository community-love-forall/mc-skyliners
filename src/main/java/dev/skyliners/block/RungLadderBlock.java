package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RungLadderBlock extends LadderBlock implements Joining {
    private static final MapCodec<LadderBlock> POOL_LADDER_CODEC = simpleCodec(properties -> new RungLadderBlock(properties, Kind.POOL_LADDER));
    private static final MapCodec<LadderBlock> WALL_BARS_CODEC = simpleCodec(properties -> new RungLadderBlock(properties, Kind.WALL_BARS));
    private static final MapCodec<LadderBlock> BUNK_LADDER_CODEC = simpleCodec(properties -> new RungLadderBlock(properties, Kind.BUNK_LADDER));
    private static final MapCodec<LadderBlock> CREW_LADDER_CODEC = simpleCodec(properties -> new RungLadderBlock(properties, Kind.CREW_LADDER));
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    public enum Kind {
        POOL_LADDER(Block.box(0, 0, 8, 16, 16, 16), Block.box(0, 0, 8, 16, 16, 16)),
        WALL_BARS(Block.box(0, 0, 11, 16, 16, 16), Shapes.or(Block.box(0, 0, 11, 16, 16, 16), Block.box(0, 13.5, 7, 16, 15, 11))),
        BUNK_LADDER(Block.box(1, 0, 13, 15, 16, 16), Block.box(1, 0, 13, 15, 8, 16)),
        CREW_LADDER(Block.box(1, 0, 13, 15, 16, 16), Block.box(1, 0, 13, 15, 16, 16));

        private final Map<Direction, VoxelShape> pieces;
        private final Map<Direction, VoxelShape> tops;

        Kind(VoxelShape piece, VoxelShape top) {
            this.pieces = TurnedShapes.of(piece);
            this.tops = TurnedShapes.of(top);
        }
    }

    private final Kind kind;

    public RungLadderBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(TOP, true));
    }

    @Override
    public MapCodec<LadderBlock> codec() {
        return switch (kind) {
            case POOL_LADDER -> POOL_LADDER_CODEC;
            case WALL_BARS -> WALL_BARS_CODEC;
            case BUNK_LADDER -> BUNK_LADDER_CODEC;
            case CREW_LADDER -> CREW_LADDER_CODEC;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(TOP));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(TOP) ? kind.tops : kind.pieces).get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockPos pos = context.getClickedPos();
        return state == null ? null : joined(state, way -> context.getLevel().getBlockState(pos.relative(way)));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (kind != Kind.BUNK_LADDER) {
            return super.canSurvive(state, level, pos);
        }
        BlockPos below = pos.below();
        BlockState under = level.getBlockState(below);
        return under.is(this) || under.isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (kind == Kind.BUNK_LADDER && direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        BlockState updated = super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
        return updated.is(this) ? joined(updated, way -> level.getBlockState(pos.relative(way))) : updated;
    }

    @Override
    public BlockState joined(BlockState state, Function<Direction, BlockState> beside) {
        return state.setValue(TOP, !beside.apply(Direction.UP).is(this));
    }
}
