package dev.skyliners.block;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

final class StandClear {
    static final int CHIME_ONCE = 0;
    static final float WAITING_VOLUME = 1.0F;
    static final float WAITING_PITCH = 0.7F;
    private static final int CLEAR_CHECK_TICKS = 10;

    private final int chimeAgainTicks;
    private boolean held;
    private int cooldown;
    private int waited;

    StandClear(int chimeAgainTicks) {
        this.chimeAgainTicks = chimeAgainTicks;
    }

    boolean held() {
        return held;
    }

    void hold(ServerLevel level, BlockPos chimeFrom) {
        held = true;
        cooldown = CLEAR_CHECK_TICKS;
        waited = 0;
        chime(level, chimeFrom);
    }

    void release() {
        held = false;
    }

    boolean looksAgain(ServerLevel level, BlockPos chimeFrom) {
        waited++;
        if (chimeAgainTicks != CHIME_ONCE && waited % chimeAgainTicks == 0) {
            chime(level, chimeFrom);
        }
        if (--cooldown > 0) {
            return false;
        }
        cooldown = CLEAR_CHECK_TICKS;
        return true;
    }

    private static void chime(ServerLevel level, BlockPos from) {
        level.playSound(null, from, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, WAITING_VOLUME, WAITING_PITCH);
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Held", held);
    }

    void load(CompoundTag tag) {
        held = tag.getBoolean("Held");
    }
}
