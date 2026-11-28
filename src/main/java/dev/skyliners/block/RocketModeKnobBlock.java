package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.autopilot.RocketControls;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class RocketModeKnobBlock extends RocketControlBlock {
    private static final MapCodec<RocketModeKnobBlock> CODEC = simpleCodec(RocketModeKnobBlock::new);
    public static final EnumProperty<RocketControls.Mode> MODE = EnumProperty.create("mode", RocketControls.Mode.class);
    public static final BooleanProperty REFUSED = BooleanProperty.create("refused");

    public RocketModeKnobBlock(Properties properties) {
        super(properties, ConsoleModule.behindPlate(3, 3.5));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(MODE, RocketControls.Mode.VERTICAL)
            .setValue(REFUSED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE, REFUSED);
    }

    @Override
    RocketControls.Control control() {
        return RocketControls.Control.MODE;
    }

    @Override
    BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking) {
        BlockState turned = panel.rocket() ? state.setValue(MODE, panel.mode()) : state;
        return turned.setValue(REFUSED, blinking);
    }
}
