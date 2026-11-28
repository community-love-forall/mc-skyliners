package dev.skyliners.block;

import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface Joining {
    BlockState joined(BlockState state, Function<Direction, BlockState> beside);
}
