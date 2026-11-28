package dev.skyliners.autopilot;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

final class ShownShare {
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final int steps;
    private final int every;
    private float shown;
    private long shownAt = NEVER;

    ShownShare(int steps, int every) {
        this.steps = steps;
        this.every = every;
    }

    boolean take(double share, long now) {
        int step = share <= 0 ? 0 : Math.max(1, (int) Math.round(share * steps));
        int was = Math.round(shown * steps);
        boolean starting = (step > 0) != (was > 0);
        if (step == was || !starting && now - shownAt < every) {
            return false;
        }
        shown = (float) step / steps;
        shownAt = now;
        return true;
    }

    float shown() {
        return shown;
    }

    void save(CompoundTag tag, String key) {
        tag.putFloat(key, shown);
    }

    void load(CompoundTag tag, String key) {
        shown = Mth.clamp(tag.getFloat(key), 0, 1);
    }
}
