package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LabGrowerBlock extends LabMachineBlock {
    private static final MapCodec<LabGrowerBlock> RACK_CODEC = simpleCodec(properties -> new LabGrowerBlock(properties, Kind.HYDROPONIC_RACK));
    private static final MapCodec<LabGrowerBlock> COLUMN_CODEC = simpleCodec(properties -> new LabGrowerBlock(properties, Kind.ALGAE_COLUMN));
    public static final int RACK_GLOW = 10;
    public static final int COLUMN_GLOW = 9;
    private static final Map<Direction, VoxelShape> RACK = TurnedShapes.of(Block.box(1, 0, 3, 15, 16, 13));
    private static final VoxelShape COLUMN = Block.box(3, 0, 3, 13, 16, 13);

    public enum Kind {
        HYDROPONIC_RACK,
        ALGAE_COLUMN
    }

    private final Kind kind;

    public LabGrowerBlock(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return kind == Kind.HYDROPONIC_RACK ? RACK_CODEC : COLUMN_CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind == Kind.HYDROPONIC_RACK ? RACK.get(state.getValue(FACING)) : COLUMN;
    }
}
