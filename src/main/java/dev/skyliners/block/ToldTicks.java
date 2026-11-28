package dev.skyliners.block;

import javax.annotation.Nullable;
import net.minecraft.world.level.Level;

final class ToldTicks {
    private ToldTicks() {
    }

    static int count(@Nullable Level level, int own, int told, boolean rising) {
        boolean ahead = rising ? own >= told : own <= told;
        return level != null && level.isClientSide && ahead ? own : told;
    }
}
