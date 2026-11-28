package dev.skyliners.block;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class StandingWindowBlock extends OvalWindowPieceBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape LOOKING_NORTH = Block.box(0, 0, 8, 16, 16, 16);
    private static final VoxelShape LOOKING_SOUTH = Block.box(0, 0, 0, 16, 16, 8);
    private static final VoxelShape LOOKING_EAST = Block.box(0, 0, 0, 8, 16, 16);
    private static final VoxelShape LOOKING_WEST = Block.box(8, 0, 0, 16, 16, 16);

    protected StandingWindowBlock(Properties properties, Size size) {
        super(properties, size);
    }

    protected abstract FlatWindowBlock lyingFlat();

    protected abstract BlockState handSet(BlockState piece);

    public BlockState piece(Direction facing, int column, int row) {
        return at(defaultBlockState().setValue(FACING, facing), column, row);
    }

    @Override
    public Direction out(BlockState piece) {
        return piece.getValue(FACING);
    }

    @Override
    public Direction up(BlockState piece) {
        return Direction.UP;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState standing = handSet(defaultBlockState().setValue(FACING, context.getHorizontalDirection()));
        BlockState flat = lyingFlat().lying(context);
        boolean steep = context.getNearestLookingDirection().getAxis().isVertical();
        return bestFit(context, steep ? List.of(flat, standing) : List.of(standing, flat));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return mirrored(state.setValue(FACING, mirror.mirror(state.getValue(FACING))));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (setByHand(state)) {
            return Shapes.block();
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> LOOKING_SOUTH;
            case EAST -> LOOKING_EAST;
            case WEST -> LOOKING_WEST;
            default -> LOOKING_NORTH;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return setByHand(state) ? solidWithDome(state) : getShape(state, level, pos, context);
    }
}
