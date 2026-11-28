package dev.skyliners.block;

import net.minecraft.util.Mth;

public final class HeadTurn {
    private final float ease;
    private final float step;
    private final boolean allRound;
    private float now;
    private float before;

    public HeadTurn(float ease, float step, boolean allRound) {
        this.ease = ease;
        this.step = step;
        this.allRound = allRound;
    }

    public void tick() {
        before = now;
    }

    public void toward(float wanted) {
        float off = allRound ? Mth.wrapDegrees(wanted - now) : wanted - now;
        now += Mth.clamp(off * ease, -step, step);
    }

    public void snap(float turn) {
        now = turn;
        before = turn;
    }

    public float at(float partialTick) {
        return Mth.lerp(partialTick, before, now);
    }
}
