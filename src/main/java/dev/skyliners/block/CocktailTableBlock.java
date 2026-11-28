package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CocktailTableBlock extends Block {
    private static final MapCodec<CocktailTableBlock> CODEC = simpleCodec(CocktailTableBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(1, 14.5, 3, 15, 16, 13),
        Block.box(3, 14.5, 1, 13, 16, 15),
        Block.box(7, 1, 7, 9, 14.5, 9),
        Block.box(4, 0, 4, 12, 1, 12)
    );
    private static final VoxelShape COLLISION = Shapes.or(
        Block.box(1, 0, 3, 15, 24, 13),
        Block.box(3, 0, 1, 13, 24, 15)
    );

    public CocktailTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof ItemEntity ? SHAPE : COLLISION;
    }
}
