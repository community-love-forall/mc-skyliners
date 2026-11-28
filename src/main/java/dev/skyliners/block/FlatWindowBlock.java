package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class FlatWindowBlock extends OvalWindowPieceBlock {
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.UP, Direction.DOWN);
    public static final DirectionProperty ALONG = DirectionProperty.create("along", Direction.Plane.HORIZONTAL);

    protected FlatWindowBlock(Properties properties, Size size) {
        super(properties, size);
    }

    protected abstract StandingWindowBlock standing();

    public BlockState lying(BlockPlaceContext context) {
        Player player = context.getPlayer();
        boolean above = player != null ? player.getEyeY() > context.getClickedPos().getY() + 0.5 : context.getNearestLookingVerticalDirection() == Direction.DOWN;
        return defaultBlockState().setValue(FACING, above ? Direction.DOWN : Direction.UP).setValue(ALONG, context.getHorizontalDirection());
    }

    @Override
    public Direction out(BlockState piece) {
        return piece.getValue(FACING);
    }

    @Override
    public Direction up(BlockState piece) {
        return piece.getValue(ALONG);
    }

    @Override
    public boolean setByHand(BlockState piece) {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(standing());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ALONG, rotation.rotate(state.getValue(ALONG)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return mirrored(state.setValue(ALONG, mirror.mirror(state.getValue(ALONG))));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING) == Direction.UP ? solidWithDome(state) : Shapes.block();
    }
}
