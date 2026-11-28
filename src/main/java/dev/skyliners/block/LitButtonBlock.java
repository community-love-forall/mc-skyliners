package dev.skyliners.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class LitButtonBlock extends ButtonBlock {
    private static final int PRESS_TICKS = 20;
    private static final double HALF = 4;
    private static final double UP = 2.5;
    private static final double DOWN = 1.5;
    private static final Map<Direction, VoxelShape> UP_SHAPES = shapes(UP);
    private static final Map<Direction, VoxelShape> DOWN_SHAPES = shapes(DOWN);

    protected LitButtonBlock(BlockSetType type, Properties properties) {
        super(type, PRESS_TICKS, properties);
    }

    private static Map<Direction, VoxelShape> shapes(double depth) {
        double from = 8 - HALF;
        double to = 8 + HALF;
        Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);
        shapes.put(Direction.UP, Block.box(from, 0, from, to, depth, to));
        shapes.put(Direction.DOWN, Block.box(from, 16 - depth, from, to, 16, to));
        shapes.put(Direction.NORTH, Block.box(from, from, 16 - depth, to, to, 16));
        shapes.put(Direction.SOUTH, Block.box(from, from, 0, to, to, depth));
        shapes.put(Direction.WEST, Block.box(16 - depth, from, from, 16, to, to));
        shapes.put(Direction.EAST, Block.box(0, from, from, depth, to, to));
        return shapes;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        if (isMoving && state.hasBlockEntity() && !state.is(newState.getBlock())) {
            level.removeBlockEntity(pos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction out = getConnectedDirection(state);
        return (state.getValue(POWERED) ? DOWN_SHAPES : UP_SHAPES).get(out);
    }
}
