package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class RocketLiningPanelBlock extends Block {
    public RocketLiningPanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(Lining.plated(stateDefinition.any()).setValue(RocketFinish.PROPERTY, RocketFinish.ENTRY));
    }

    public static BlockState linedOn(BlockState panel, Direction side) {
        return panel.setValue(Lining.side(side), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        Lining.define(builder);
        builder.add(RocketFinish.PROPERTY);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SkylinersRegistry.ZEPPELIN_FABRIC.get());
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
