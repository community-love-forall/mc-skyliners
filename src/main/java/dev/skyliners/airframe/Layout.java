package dev.skyliners.airframe;

import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public interface Layout {
    void inOrder(BiConsumer<BlockPos, BlockState> cell);

    int size();

    Map<BlockPos, Fitting> fittings();

    default boolean glued() {
        return true;
    }

    default boolean intoTheGround(BlockPos cell) {
        return false;
    }

    default String message(String what) {
        return "message.skyliners." + what;
    }
}
