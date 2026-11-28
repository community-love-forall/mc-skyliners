package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

final class EndStop {
    private static final float VOLUME = 0.6F;

    private EndStop() {
    }

    static void thud(Level level, BlockPos pos) {
        if (!level.isClientSide) {
            level.playSound(null, pos, SkylinersRegistry.CONTROL_STOP.get(), SoundSource.BLOCKS, VOLUME, 1.0F);
        }
    }
}
