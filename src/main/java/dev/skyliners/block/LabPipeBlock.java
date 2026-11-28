package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class LabPipeBlock extends PipeBlock {
    private static final MapCodec<LabPipeBlock> CODEC = simpleCodec(LabPipeBlock::new);
    private static final float APOTHEM = 0.125F;

    public LabPipeBlock(Properties properties) {
        super(APOTHEM, properties);
        BlockState none = stateDefinition.any();
        for (BooleanProperty way : PROPERTY_BY_DIRECTION.values()) {
            none = none.setValue(way, false);
        }
        registerDefaultState(none);
    }

    @Override
    protected MapCodec<? extends PipeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    public BlockState running(Iterable<Direction> ways) {
        BlockState state = defaultBlockState();
        for (Direction way : ways) {
            state = state.setValue(PROPERTY_BY_DIRECTION.get(way), true);
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(PROPERTY_BY_DIRECTION.get(context.getClickedFace().getOpposite()), true);
        for (Direction way : Direction.values()) {
            if (context.getLevel().getBlockState(context.getClickedPos().relative(way)).is(this)) {
                state = state.setValue(PROPERTY_BY_DIRECTION.get(way), true);
            }
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (neighbour.is(this)) {
            return state.setValue(PROPERTY_BY_DIRECTION.get(direction), true);
        }
        return neighbour.isAir() ? state.setValue(PROPERTY_BY_DIRECTION.get(direction), false) : state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Map.Entry<Direction, BooleanProperty> way : PROPERTY_BY_DIRECTION.entrySet()) {
            turned = turned.setValue(PROPERTY_BY_DIRECTION.get(rotation.rotate(way.getKey())), state.getValue(way.getValue()));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Map.Entry<Direction, BooleanProperty> way : PROPERTY_BY_DIRECTION.entrySet()) {
            turned = turned.setValue(PROPERTY_BY_DIRECTION.get(mirror.mirror(way.getKey())), state.getValue(way.getValue()));
        }
        return turned;
    }
}
