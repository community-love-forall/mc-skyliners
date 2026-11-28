package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class CabinLightBlock extends Block {
    private static final MapCodec<CabinLightBlock> CODEC = simpleCodec(CabinLightBlock::new);
    public static final BooleanProperty KEPT_ON = BooleanProperty.create("kept_on");

    public CabinLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(Brightness.PROPERTY, Brightness.BRIGHT).setValue(KEPT_ON, false).setValue(Brightness.ALARM, false));
    }

    public static int light(BlockState state, int full) {
        if (Brightness.alarm(state)) {
            return full;
        }
        Brightness brightness = state.getValue(Brightness.PROPERTY);
        return (state.getValue(KEPT_ON) && brightness == Brightness.NIGHT ? Brightness.DIM : brightness).light(full);
    }

    public static BlockState keptOn(BlockState light) {
        return light.trySetValue(KEPT_ON, true);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(Brightness.PROPERTY, KEPT_ON, Brightness.ALARM);
    }
}
