package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WallLightBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<WallLightBlock> CODEC = simpleCodec(WallLightBlock::new);
    public static final EnumProperty<LightTone> TONE = LightTone.PROPERTY;
    private static final int WARM_LIGHT = 12;
    private static final int COOL_LIGHT = 8;
    private static final int PINK_LIGHT = 10;
    private static final VoxelShape FACING_NORTH = Block.box(5, 3, 13, 11, 6.25, 16);
    private static final VoxelShape FACING_SOUTH = Block.box(5, 3, 0, 11, 6.25, 3);
    private static final VoxelShape FACING_WEST = Block.box(13, 3, 5, 16, 6.25, 11);
    private static final VoxelShape FACING_EAST = Block.box(0, 3, 5, 3, 6.25, 11);

    public WallLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TONE, LightTone.WARM));
    }

    public static int light(BlockState state) {
        return switch (state.getValue(TONE)) {
            case WARM -> WARM_LIGHT;
            case COOL -> COOL_LIGHT;
            case PINK -> PINK_LIGHT;
        };
    }

    public BlockState shining(Direction facing, LightTone tone) {
        return defaultBlockState().setValue(FACING, facing).setValue(TONE, tone);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return LightTone.turn(state, level, pos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TONE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> FACING_SOUTH;
            case WEST -> FACING_WEST;
            case EAST -> FACING_EAST;
            default -> FACING_NORTH;
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
