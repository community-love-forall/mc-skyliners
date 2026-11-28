package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class RocketFloorBlock extends Block {
    public static final EnumProperty<RocketFinish> FLOOR = EnumProperty.create("floor", RocketFinish.class);
    public static final EnumProperty<RocketFinish> CEILING = EnumProperty.create("ceiling", RocketFinish.class);

    public RocketFloorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLOOR, RocketFinish.ENTRY).setValue(CEILING, RocketFinish.ENTRY));
    }

    public BlockState between(RocketFinish floor, RocketFinish ceiling) {
        return defaultBlockState().setValue(FLOOR, floor).setValue(CEILING, ceiling);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FLOOR, CEILING);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SkylinersRegistry.CABIN_FLOOR.get());
    }
}
