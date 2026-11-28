package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.spaceweather.RockShape;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class SpaceRockBlock extends ShellBlock {
    public static final IntegerProperty STONE = IntegerProperty.create("stone", 0, RockShape.STONES.length - 1);

    public SpaceRockBlock(Properties properties) {
        super(properties, () -> Items.COBBLESTONE);
    }

    public static BlockState of(RockShape.Look look) {
        return look.magma() ? SkylinersRegistry.SPACE_ROCK_MAGMA.get().defaultBlockState()
            : SkylinersRegistry.SPACE_ROCK.get().defaultBlockState().setValue(STONE, look.stone());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STONE);
    }
}
