package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

public class AirstairCallButtonBlock extends ButtonBlock {
    private static final int REACH = 32;

    public AirstairCallButtonBlock(BlockSetType type, Properties properties) {
        super(type, 20, properties);
    }

    @Override
    public void press(BlockState state, Level level, BlockPos pos, @Nullable Player player) {
        super.press(state, level, pos, player);
        if (!level.isClientSide) {
            BlockPos.findClosestMatch(pos, REACH, REACH, at -> level.getBlockState(at).is(SkylinersRegistry.AIRSTAIR_CONTROLLER.get()))
                .ifPresent(controller -> AirstairControllerBlock.toggle(level, controller));
        }
    }
}
