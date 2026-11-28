package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class AwningBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<AwningBlock> CODEC = simpleCodec(AwningBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final BooleanProperty VALANCE = BooleanProperty.create("valance");

    public enum Part implements StringRepresentable {
        CANOPY,
        ROD;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final VoxelShape CANOPY = Block.box(0, 14.5, 0, 16, 16, 16);
    private static final Map<Direction, VoxelShape> VALANCE_SHAPES = TurnedShapes.of(Shapes.or(CANOPY, Block.box(0, 9, 0, 16, 14.5, 1)));
    private static final VoxelShape ROD = Block.box(7.5, 0, 7.5, 8.5, 16, 8.5);

    public AwningBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.CANOPY).setValue(VALANCE, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, VALANCE);
    }

    public static boolean isRod(BlockState state) {
        return state.getBlock() instanceof AwningBlock && state.getValue(PART) == Part.ROD;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (context.getClickedFace() == Direction.DOWN || isRod(context.getLevel().getBlockState(pos.above()))) {
            return defaultBlockState().setValue(PART, Part.ROD);
        }
        if (context.getClickedFace() == Direction.UP) {
            return null;
        }
        Direction front = context.getHorizontalDirection().getOpposite();
        BlockState canopy = defaultBlockState().setValue(FACING, front);
        return canopy.setValue(VALANCE, !carriesOn(canopy, context.getLevel().getBlockState(pos.relative(front))));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(PART) == Part.CANOPY && direction == state.getValue(FACING)) {
            return state.setValue(VALANCE, !carriesOn(state, neighbour));
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    private static boolean carriesOn(BlockState canopy, BlockState neighbour) {
        return neighbour.getBlock() instanceof AwningBlock && neighbour.getValue(PART) == Part.CANOPY
            && neighbour.getValue(FACING) == canopy.getValue(FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(PART) == Part.ROD) {
            return ROD;
        }
        return state.getValue(VALANCE) ? VALANCE_SHAPES.get(state.getValue(FACING)) : CANOPY;
    }
}
