package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.autopilot.RocketControls;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class RocketAbortHandleBlock extends RocketControlBlock {
    private static final MapCodec<RocketAbortHandleBlock> CODEC = simpleCodec(RocketAbortHandleBlock::new);
    public static final BooleanProperty READY = BooleanProperty.create("ready");
    public static final BooleanProperty PULLED = BooleanProperty.create("pulled");

    public RocketAbortHandleBlock(Properties properties) {
        super(properties, ConsoleModule.behindPlate(4.5, 4));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(READY, false).setValue(PULLED, false).setValue(MountedModule.MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, READY, PULLED, MountedModule.MOUNT);
    }

    @Override
    RocketControls.Control control() {
        return RocketControls.Control.ABORT;
    }

    @Override
    boolean blinksAfter(boolean taken) {
        return taken;
    }

    @Override
    BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking) {
        return state.setValue(READY, panel.abortReady()).setValue(PULLED, blinking);
    }
}
