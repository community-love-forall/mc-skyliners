package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.entity.LiftCar;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LiftFloorBlock extends Block {
    private static final MapCodec<LiftFloorBlock> CODEC = simpleCodec(LiftFloorBlock::new);

    public LiftFloorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        LiftCar car = LiftCar.inShaft(level, pos);
        if (car != null) {
            return car.floorIn(pos, context);
        }
        return awaitingCar(level, context) ? Shapes.block() : Shapes.empty();
    }

    private static boolean awaitingCar(BlockGetter level, CollisionContext context) {
        boolean onClient = level instanceof Level found && found.isClientSide;
        return onClient && context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Player;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}
