package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

public final class FreighterClimbBoost {
    static final double GAIN = 300;
    private static final double LEAST_GAIN = 20;
    private static final double THERE = 3;
    private static final int LONGEST_TICKS = 1200;
    public static final int REST_TICKS = 300;
    private static final long NO_REST = Long.MIN_VALUE;
    private static final float ROAR_VOLUME = 3;

    public enum Answer implements StringRepresentable {
        CLIMBING,
        BUSY,
        RESTING,
        NOT_FLYING,
        AT_TOP,
        SWITCHED_OFF,
        NO_SHIP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Stage {
        UNAVAILABLE, READY, FIRING, RESTING
    }

    public record Shown(Stage stage, double left) {
        public static final Shown UNAVAILABLE = new Shown(Stage.UNAVAILABLE, 0);
    }

    private boolean firing;
    private long restUntil = NO_REST;
    private boolean allowed;
    private double to;
    private int ticks;

    boolean firing() {
        return firing;
    }

    Answer start(ServerLevel level, AutopilotBlockEntity autopilot, double height) {
        if (!SkylinersConfig.FREIGHTER_CLIMB_BOOST.get()) {
            return Answer.SWITCHED_OFF;
        }
        if (firing) {
            return Answer.BUSY;
        }
        if (!FreighterJump.flyingAlong(autopilot)) {
            return Answer.NOT_FLYING;
        }
        if (restUntil != NO_REST && level.getGameTime() < restUntil) {
            return Answer.RESTING;
        }
        double top = Math.min(height + GAIN, autopilot.ceiling(level));
        if (top - height < LEAST_GAIN) {
            return Answer.AT_TOP;
        }
        firing = true;
        to = top;
        ticks = 0;
        autopilot.targetAltitude = Math.max(autopilot.targetAltitude, top);
        roar(level, autopilot, SkylinersRegistry.SPEED_BOOST.get());
        autopilot.changed();
        return Answer.CLIMBING;
    }

    void tick(ServerLevel level, AutopilotBlockEntity autopilot, double height) {
        boolean lets = SkylinersConfig.FREIGHTER_CLIMB_BOOST.get();
        if (lets != allowed) {
            allowed = lets;
            autopilot.changed();
        }
        if (!firing) {
            return;
        }
        ticks++;
        boolean there = height >= to - THERE;
        boolean tooLong = ticks > LONGEST_TICKS;
        if (!there && !tooLong && FreighterJump.flyingAlong(autopilot)) {
            return;
        }
        if (tooLong) {
            autopilot.targetAltitude = height;
        }
        firing = false;
        restUntil = level.getGameTime() + REST_TICKS;
        roar(level, autopilot, SkylinersRegistry.BOOSTER_CUTOUT.get());
        autopilot.changed();
    }

    Shown shown(double now, boolean flyingAlong) {
        if (!allowed) {
            return Shown.UNAVAILABLE;
        }
        if (firing) {
            return new Shown(Stage.FIRING, 1);
        }
        if (restUntil != NO_REST && now < restUntil) {
            return new Shown(Stage.RESTING, (restUntil - now) / REST_TICKS);
        }
        return flyingAlong ? new Shown(Stage.READY, 0) : Shown.UNAVAILABLE;
    }

    private static void roar(ServerLevel level, AutopilotBlockEntity autopilot, SoundEvent sound) {
        Vec3 middle = FreighterFlight.middleOf(autopilot);
        Vec3 at = middle == null ? Vec3.atCenterOf(autopilot.getBlockPos()) : middle;
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, ROAR_VOLUME, 1);
    }

    void saveShown(CompoundTag tag) {
        tag.putBoolean("FreighterClimbFiring", firing);
        tag.putBoolean("FreighterClimbs", allowed);
        if (restUntil != NO_REST) {
            tag.putLong("FreighterClimbRestUntil", restUntil);
        }
    }

    void loadShown(CompoundTag tag) {
        firing = tag.getBoolean("FreighterClimbFiring");
        allowed = tag.getBoolean("FreighterClimbs");
        restUntil = tag.contains("FreighterClimbRestUntil") ? tag.getLong("FreighterClimbRestUntil") : NO_REST;
    }
}
