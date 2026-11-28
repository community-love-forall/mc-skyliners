package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersConfig;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LookoutGlassBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<LookoutGlassBlock> CODEC = simpleCodec(LookoutGlassBlock::new);
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Shapes.or(
        Block.box(4, 0, 4, 12, 1, 12),
        Block.box(7, 1, 7, 9, 15, 9),
        Block.box(3.5, 15, 7, 12.5, 16, 9),
        Block.box(3.5, 16, 7, 4.5, 21, 9),
        Block.box(11.5, 16, 7, 12.5, 21, 9),
        Block.box(4.5, 18.5, -2.5, 11.5, 26.75, 4.5),
        Block.box(5.5, 17, 2, 10.5, 24.5, 10),
        Block.box(5, 16, 8, 11, 22.5, 13.5),
        Block.box(5.5, 14.5, 11.5, 10.5, 20.5, 17.75)));

    public LookoutGlassBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!SkylinersConfig.LOOKOUT.get()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide && level.getBlockEntity(pos) instanceof LookoutGlassBlockEntity glass) {
            LookoutGlassBlockEntity.clientUse.accept(glass);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LookoutGlassBlockEntity(pos, state);
    }
}
