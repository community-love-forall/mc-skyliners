package dev.skyliners.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class HullPanelBlock extends Block {
    public HullPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(Lining.plated(stateDefinition.any()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        Lining.define(builder);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return Lining.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return Lining.mirror(state, mirror);
    }
}
