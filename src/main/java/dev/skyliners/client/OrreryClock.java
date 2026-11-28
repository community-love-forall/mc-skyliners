package dev.skyliners.client;

import net.minecraft.util.Mth;

record OrreryClock(long time, float partial) {
    private static final long LOOP = 72000;

    static OrreryClock at(double time) {
        long whole = (long) Math.floor(time);
        return new OrreryClock(whole, (float) (time - whole));
    }

    float turned(float period) {
        return (float) ((time % (long) period + partial) / period * Mth.TWO_PI);
    }

    float ticks() {
        return time % LOOP + partial;
    }

    float since(long moment) {
        return time - moment + partial;
    }
}
