package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class OrreryBlock extends Block implements EntityBlock {
    private static final MapCodec<OrreryBlock> CODEC = simpleCodec(OrreryBlock::new);
    private static final VoxelShape MOUNT = Block.box(5, 14, 5, 11, 16, 11);

    public OrreryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return Mounting.support(context, EnumSet.of(Mount.CEILING)) == null ? null : defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return MOUNT;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !moved && level.getBlockEntity(pos) instanceof OrreryBlockEntity orrery) {
            BlockPos sun = pos.below(Mth.floor(orrery.drop()));
            if (level.getBlockState(sun).is(Blocks.LIGHT)) {
                level.removeBlock(sun, false);
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrreryBlockEntity(pos, state);
    }
}
