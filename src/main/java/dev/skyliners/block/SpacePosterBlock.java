package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SpacePosterBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<SpacePosterBlock> CODEC = simpleCodec(SpacePosterBlock::new);
    public static final EnumProperty<SpacePoster> POSTER = EnumProperty.create("poster", SpacePoster.class);
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, SpacePoster.mostColumns() - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, SpacePoster.mostRows() - 1);
    private static final double DEPTH = 1.25;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    public static final SoundType PAPER = new SoundType(1.0F, 1.0F, SoundEvents.PAINTING_BREAK, SoundEvents.WOOL_STEP,
        SoundEvents.PAINTING_PLACE, SoundEvents.WOOL_HIT, SoundEvents.WOOL_FALL);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES.put(facing, WideScreenBlock.againstBack(facing, 0, 16, DEPTH));
        }
    }

    public SpacePosterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POSTER, SpacePoster.BLACK_HOLE)
            .setValue(COLUMN, 0).setValue(ROW, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POSTER, COLUMN, ROW);
    }

    public BlockState piece(SpacePoster poster, Direction facing, int column, int row) {
        return defaultBlockState().setValue(FACING, facing).setValue(POSTER, poster).setValue(COLUMN, column).setValue(ROW, row);
    }

    public Map<BlockPos, BlockState> pieces(SpacePoster poster, BlockPos middle, Direction facing) {
        Direction right = right(facing);
        Map<BlockPos, BlockState> pieces = new LinkedHashMap<>();
        for (int piece = 0; piece < poster.columns() * poster.rows(); piece++) {
            int column = piece % poster.columns();
            int row = piece / poster.columns();
            BlockPos at = middle.relative(right, column - poster.columns() / 2).above(poster.rows() / 2 - row);
            pieces.put(at, piece(poster, facing, column, row));
        }
        return pieces;
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(switch (state.getValue(POSTER)) {
            case BLACK_HOLE -> SkylinersRegistry.BLACK_HOLE_POSTER.get();
            case SOLAR_SYSTEM -> SkylinersRegistry.SOLAR_SYSTEM_POSTER.get();
            case QUASAR -> SkylinersRegistry.QUASAR_POSTER.get();
            case EARTHRISE -> SkylinersRegistry.EARTHRISE_POSTER.get();
            case AIRLINER -> SkylinersRegistry.AIRLINER_PAINTING.get();
            case ZEPPELIN -> SkylinersRegistry.ZEPPELIN_PAINTING.get();
            case ROCKET -> SkylinersRegistry.ROCKET_PAINTING.get();
            case FREIGHTER -> SkylinersRegistry.FREIGHTER_PAINTING.get();
        });
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (carriesOn(state, direction) && !joins(state, direction, neighbour)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos topLeft = topLeft(state, pos);
        if (!level.isClientSide && player.isCreative() && !topLeft.equals(pos) && isTopLeft(state, level.getBlockState(topLeft))) {
            level.setBlock(topLeft, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static BlockPos topLeft(BlockState piece, BlockPos pos) {
        return pos.relative(right(piece.getValue(FACING)), -piece.getValue(COLUMN)).above(piece.getValue(ROW));
    }

    private static boolean isTopLeft(BlockState piece, BlockState other) {
        return other.getBlock() instanceof SpacePosterBlock && other.getValue(FACING) == piece.getValue(FACING)
            && other.getValue(POSTER) == piece.getValue(POSTER) && other.getValue(COLUMN) == 0 && other.getValue(ROW) == 0;
    }

    private static boolean carriesOn(BlockState piece, Direction way) {
        int[] next = next(piece, way);
        SpacePoster poster = piece.getValue(POSTER);
        return next != null && next[0] >= 0 && next[0] < poster.columns() && next[1] >= 0 && next[1] < poster.rows();
    }

    private static boolean joins(BlockState piece, Direction way, BlockState neighbour) {
        if (!(neighbour.getBlock() instanceof SpacePosterBlock) || neighbour.getValue(FACING) != piece.getValue(FACING)
            || neighbour.getValue(POSTER) != piece.getValue(POSTER)) {
            return false;
        }
        int[] next = next(piece, way);
        return next != null && neighbour.getValue(COLUMN) == next[0] && neighbour.getValue(ROW) == next[1];
    }

    @Nullable
    private static int[] next(BlockState piece, Direction way) {
        int column = piece.getValue(COLUMN);
        int row = piece.getValue(ROW);
        Direction right = right(piece.getValue(FACING));
        if (way == Direction.UP || way == Direction.DOWN) {
            return new int[]{column, way == Direction.UP ? row - 1 : row + 1};
        }
        if (way == right || way == right.getOpposite()) {
            return new int[]{way == right ? column + 1 : column - 1, row};
        }
        return null;
    }
}
