package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.autopilot.RocketControls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public class RocketLaunchKeyBlock extends RocketControlBlock {
    private static final MapCodec<RocketLaunchKeyBlock> CODEC = simpleCodec(RocketLaunchKeyBlock::new);
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    private static final float CLICK_VOLUME = 0.6F;
    private static final float CLICK_PITCH = 0.8F;

    public RocketLaunchKeyBlock(Properties properties) {
        super(properties, ConsoleModule.behindPlate(2.5, 5));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(TURNED, false).setValue(MountedModule.MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURNED, MountedModule.MOUNT);
    }

    @Override
    RocketControls.Control control() {
        return RocketControls.Control.KEY;
    }

    @Override
    boolean blinksAfter(boolean taken) {
        return false;
    }

    @Override
    BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking) {
        return state.setValue(TURNED, panel.flying());
    }

    @Override
    void changed(ServerLevel level, BlockPos pos, BlockState was, BlockState now) {
        if (was.getValue(TURNED) && !now.getValue(TURNED)) {
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, CLICK_PITCH);
        }
    }
}
