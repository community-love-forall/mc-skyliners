package dev.skyliners.turret;

import net.minecraft.util.Mth;

final class HeavyTurn {
    private static final float OVERRUN = 1.15F;

    private final float fastest;
    private final float gather;
    private final boolean allRound;
    private float now;
    private float before;
    private float speed;

    HeavyTurn(float fastest, float gather, boolean allRound) {
        this.fastest = fastest;
        this.gather = gather;
        this.allRound = allRound;
    }

    void tick() {
        before = now;
    }

    void toward(float aim) {
        float off = allRound ? Mth.wrapDegrees(aim - now) : aim - now;
        float stoppable = (float) Math.sqrt(2 * gather * Math.abs(off)) * OVERRUN;
        float wanted = Math.copySign(Math.min(fastest, Math.min(stoppable, Math.abs(off))), off);
        speed += Mth.clamp(wanted - speed, -gather, gather);
        now += speed;
    }

    void snap(float turn) {
        now = turn;
        before = turn;
        speed = 0;
    }

    float at(float partialTick) {
        return Mth.lerp(partialTick, before, now);
    }
}
