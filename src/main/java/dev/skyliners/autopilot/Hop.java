package dev.skyliners.autopilot;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

final class Hop {
    private static final double STILL = 1;
    private static final int STUCK_TICKS = 40;
    private static final int BURST = 50;
    private static final int HELD = 10;
    private static final int HELD_STUCK_TICKS = 10;
    private static final double HOP = 12;
    private static final int REST = 100;
    private static final double HOLD_GAIN = 4;
    private static final double HOLD_DAMPING = 2.5;
    private static final float ROAR_PITCH = 1.6F;

    record Stance(long now, double speed, boolean engines, boolean braked) {
    }

    enum Hold {
        NONE, FIRING, RESTING, ENGINES_OFF, BRAKED, MOVING;

        String message() {
            return "message.skyliners.autopilot.unstuck" + (this == NONE ? "" : "." + name().toLowerCase(Locale.ROOT));
        }
    }

    private int still;
    private int burst;
    private long rested = Long.MIN_VALUE;
    private long askedAt = -HELD - 1;
    private double startPitch;
    private double startHeight;
    private double lastPitch;

    Hold watch(Stance stance) {
        boolean straining = stance.engines() && !stance.braked();
        still = straining && stance.speed() < STILL && burst == 0 ? Math.min(still + 1, STUCK_TICKS) : 0;
        return hold(stance);
    }

    Hold hold(Stance stance) {
        return hold(stance, false);
    }

    boolean asked(long now) {
        boolean held = now - askedAt <= HELD;
        askedAt = now;
        return held;
    }

    Hold hold(Stance stance, boolean held) {
        if (burst > 0) {
            return Hold.FIRING;
        }
        if (!held && stance.now() < rested) {
            return Hold.RESTING;
        }
        if (!stance.engines()) {
            return Hold.ENGINES_OFF;
        }
        if (stance.braked()) {
            return Hold.BRAKED;
        }
        return still < (held ? HELD_STUCK_TICKS : STUCK_TICKS) ? Hold.MOVING : Hold.NONE;
    }

    void start(ServerLevel level, BlockPos autopilot, SableFlight.State state) {
        burst = BURST;
        still = 0;
        startPitch = state.pitch();
        lastPitch = startPitch;
        startHeight = state.position().y;
        level.playSound(null, autopilot, SkylinersRegistry.ENGINE_SOUND.get(), SoundSource.BLOCKS, 1.0F, ROAR_PITCH);
    }

    boolean firing() {
        return burst > 0;
    }

    void keep() {
        if (burst > 0) {
            burst = Math.max(burst, HELD);
        }
    }

    void tick(SableFlight.State state, long now) {
        if (burst == 0) {
            return;
        }
        burst = state.apex() - startHeight >= HOP ? 0 : burst - 1;
        if (burst == 0) {
            rested = now + REST;
        }
    }

    boolean stop() {
        boolean firing = burst > 0;
        burst = 0;
        still = 0;
        return firing;
    }

    int tail(double pitch) {
        double rate = (pitch - lastPitch) * 20;
        lastPitch = pitch;
        double noseUp = HOLD_GAIN * (startPitch - pitch) - HOLD_DAMPING * rate;
        return Mth.clamp((int) Math.round(15 - noseUp), -15, 15);
    }
}
