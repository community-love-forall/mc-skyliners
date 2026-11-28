package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

public final class RocketControls {
    public enum Control {
        BOOST, STABILITY, MODE, ABORT, KEY
    }

    public enum Mode implements StringRepresentable {
        VERTICAL(30, 0, 10, 30, 40, 1.0F, 0xFF4C9AFF),
        ARC(30, 20, 15, 40, 40, 1.5F, 0xFFFF9A2A),
        GENTLE(12, 0, 5, 12, 20, 0.75F, 0xFF46E070);

        private final double climb;
        private final double climbingLean;
        private final double cruiseLean;
        private final double across;
        private final double fall;
        private final float pitch;
        private final int colour;

        Mode(double climb, double climbingLean, double cruiseLean, double across, double fall, float pitch, int colour) {
            this.climb = climb;
            this.climbingLean = climbingLean;
            this.cruiseLean = cruiseLean;
            this.across = across;
            this.fall = fall;
            this.pitch = pitch;
            this.colour = colour;
        }

        public int colour() {
            return colour;
        }

        public Mode turned(boolean back) {
            Mode[] all = values();
            return all[Math.floorMod(ordinal() + (back ? -1 : 1), all.length)];
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Mode named(String name) {
            for (Mode mode : values()) {
                if (mode.name().equals(name)) {
                    return mode;
                }
            }
            return VERTICAL;
        }
    }

    public enum Boost {
        DARK, READY, BOOSTING, COOLING
    }

    public enum Stability {
        HOLDING, OFF, LOCKED
    }

    record Limits(double climb, double climbingLean, double cruiseLean, double across, double fall) {
    }

    public record Panel(boolean rocket, Boost boost, double rested, Stability stability, Mode mode, boolean abortReady, boolean flying) {
        public static final Panel NONE = new Panel(false, Boost.DARK, 0, Stability.HOLDING, Mode.VERTICAL, false, false);
    }

    public static final int BOOST_TICKS = 160;
    public static final int REST_TICKS = 400;
    private static final double BOOST_CLIMB = 2;
    private static final double BOOST_ACROSS = 15;
    private static final double BOOST_LEAN = 4;
    private static final double LEAN_CAP = 20;
    private static final double ARC_FROM = 40;
    private static final double ARC_TO = 140;
    public static final double SNAP_TILT = 15;
    private static final double CEILING_TILT = 20;
    private static final double JETS_STOP = 3.5;
    private static final int ANSWER_TICKS = 2;
    private static final double LET_GO_TILT = 2;
    private static final double RUNAWAY_EFOLD = 4 * 20;
    private static final double SWAY = 35;
    private static final int SWAY_QUICK = 7 * 20;
    private static final int SWAY_SLOW = 11 * 20;
    private static final int OFF_LONGEST = 20 * 20;
    private static final double OFF_LOWEST = 100;
    private static final double OFF_FASTEST = 40;
    private static final double SWITCH_FASTEST = 35;
    static final double ABORT_LOWEST = 15;
    private static final int LOCKOUT = 10 * 20;
    private static final int PHASE_SETTLE = 3 * 20;
    private static final int CALM = 3 * 20;
    private static final double LEARN_TILT = 10;
    private static final int ALARM_SLOWEST = 40;
    private static final int ALARM_QUICKEST = 10;
    private static final float CLICK_VOLUME = 0.8F;
    private static final float NOTE_VOLUME = 0.7F;
    private static final float ALARM_VOLUME = 1.2F;
    private static final float REFUSED_PITCH = 0.5F;
    private static final float NOTED_PITCH = 0.5F;
    private static final float SWITCH_ON_PITCH = 1.2F;
    private static final float SWITCH_OFF_PITCH = 0.8F;
    private static final float DETENT_PITCH = 1.6F;
    private static final float SNAP_PITCH = 2.0F;
    private static final float SAVED_PITCH = 1.5F;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private Mode chosen = Mode.VERTICAL;
    private Mode flying = Mode.VERTICAL;
    private long boostUntil = NEVER;
    private long restUntil = NEVER;
    private boolean unstable;
    private boolean adrift;
    private long unstableSince = NEVER;
    private long lockedUntil = NEVER;
    private long stirred = NEVER;
    private AutopilotBlockEntity.Phase phase = AutopilotBlockEntity.Phase.OFF;
    private long phaseSince = NEVER;
    private long letGoAt = NEVER;
    private Vec3 letGoWay = new Vec3(1, 0, 0);
    private final double[] swayPhases = new double[2];
    private long nextAlarm = NEVER;
    private boolean changed;

    public Mode mode() {
        return chosen;
    }

    public boolean boosting(long now) {
        return now < boostUntil;
    }

    public boolean cooling(long now) {
        return !boosting(now) && now < restUntil;
    }

    public double rested(long now) {
        return cooling(now) ? 1 - (double) (restUntil - now) / REST_TICKS : 1;
    }

    public int boostLeft(long now) {
        return (int) Math.max(0, Math.min(BOOST_TICKS, boostUntil - now));
    }

    public boolean unstable() {
        return unstable;
    }

    boolean adrift() {
        return unstable && adrift;
    }

    boolean levelling() {
        return unstable && !adrift;
    }

    public boolean lockedOut(long now) {
        return now < lockedUntil;
    }

    boolean calm(long now, double tilt) {
        return now - stirred >= CALM && tilt < LEARN_TILT;
    }

    Vec3 runaway(long time) {
        double far = Math.min(CEILING_TILT, LET_GO_TILT * Math.exp((time - letGoAt) / RUNAWAY_EFOLD));
        double sway = Math.toRadians(SWAY / 2 * (swell(time, SWAY_QUICK, swayPhases[0]) + swell(time, SWAY_SLOW, swayPhases[1])));
        return letGoWay.yRot((float) sway).scale(far);
    }

    boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    Limits limits(boolean toPin, double radio, long now) {
        Mode mode = flies(toPin);
        boolean boosted = boosting(now);
        double ease = Mth.clamp((radio - ARC_FROM) / (ARC_TO - ARC_FROM), 0, 1);
        double climbingLean = Math.min(LEAN_CAP, mode.climbingLean + (boosted ? BOOST_LEAN : 0)) * (mode.climbingLean > 0 ? ease : 0);
        double cruiseLean = Math.min(LEAN_CAP, mode.cruiseLean + (boosted ? BOOST_LEAN : 0));
        return new Limits(mode.climb * (boosted ? BOOST_CLIMB : 1), climbingLean, cruiseLean, mode.across + (boosted ? BOOST_ACROSS : 0), mode.fall);
    }

    private Mode flies(boolean toPin) {
        return flying == Mode.ARC && !arcFlown(toPin) ? Mode.VERTICAL : flying;
    }

    public static boolean arcFlown(boolean toPin) {
        return toPin && SkylinersConfig.ROCKET_ARC_ASCENT.get();
    }

    boolean watch(ServerLevel level, BlockPos origin, AutopilotBlockEntity.Phase now, double radio, double across, double tilt, double growing,
                  Vec3 leant) {
        long time = level.getGameTime();
        if (now != phase) {
            phase = now;
            phaseSince = time;
        }
        boolean comingDown = now == AutopilotBlockEntity.Phase.DESCENT || now == AutopilotBlockEntity.Phase.LAND;
        if (!comingDown) {
            flying = chosen;
        } else if (boosting(time)) {
            boostUntil = time;
            changed = true;
        }
        if (boosting(time) || unstable) {
            stirred = time;
        }
        if (!unstable) {
            return false;
        }
        if (!adrift && tilt <= LET_GO_TILT) {
            letGo(level, leant, time);
        }
        if (mustSnap(now, radio, across, tilt, growing, time)) {
            snap(level, origin, time);
            return true;
        }
        alarm(level, origin, tilt, time);
        return false;
    }

    private void letGo(ServerLevel level, Vec3 leant, long time) {
        adrift = true;
        letGoAt = time;
        letGoWay = leant.lengthSqr() > 1e-4 ? leant.normalize() : new Vec3(1, 0, 0).yRot(level.getRandom().nextFloat() * Mth.TWO_PI);
    }

    private boolean mustSnap(AutopilotBlockEntity.Phase now, double radio, double across, double tilt, double growing, long time) {
        double rate = Math.max(0, growing);
        double reckoned = tilt + rate * rate / (2 * JETS_STOP) + rate * ANSWER_TICKS / 20.0;
        boolean tooFar = adrift && reckoned >= SNAP_TILT || tilt >= CEILING_TILT;
        return tooFar || time - unstableSince >= OFF_LONGEST || radio < OFF_LOWEST || now != AutopilotBlockEntity.Phase.CRUISE || across > OFF_FASTEST;
    }

    private void snap(ServerLevel level, BlockPos origin, long time) {
        unstable = false;
        lockedUntil = time + LOCKOUT;
        changed = true;
        level.playSound(null, origin, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, NOTE_VOLUME, SNAP_PITCH);
    }

    private void alarm(ServerLevel level, BlockPos origin, double tilt, long time) {
        if (time < nextAlarm) {
            return;
        }
        double over = Mth.clamp(tilt / SNAP_TILT, 0, 1);
        nextAlarm = time + Math.round(Mth.lerp(over, ALARM_SLOWEST, ALARM_QUICKEST));
        level.playSound(null, origin, SkylinersRegistry.ROCKET_STABILITY_ALARM.get(), SoundSource.BLOCKS, ALARM_VOLUME, 1.0F);
    }

    private static double swell(long time, int length, double phase) {
        return Math.sin(Mth.TWO_PI * ((double) time / length + phase));
    }

    boolean boost(ServerLevel level, BlockPos at, ServerPlayer player, AutopilotBlockEntity.Phase now, int counted, boolean light) {
        long time = level.getGameTime();
        String refused = boostRefusal(now, counted, light, time);
        if (refused != null) {
            return refuse(level, at, player, refused);
        }
        boostUntil = time + BOOST_TICKS;
        restUntil = boostUntil + REST_TICKS;
        stirred = time;
        changed = true;
        level.playSound(null, at, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.boost"), true);
        return true;
    }

    @Nullable
    private String boostRefusal(AutopilotBlockEntity.Phase now, int counted, boolean light, long time) {
        if (!SkylinersConfig.ROCKET_BOOST.get()) {
            return "switched_off";
        }
        if (boosting(time) || cooling(time)) {
            return "boost_resting";
        }
        boolean up = now == AutopilotBlockEntity.Phase.CLIMB || now == AutopilotBlockEntity.Phase.CRUISE
            || now == AutopilotBlockEntity.Phase.TAKEOFF && counted >= RocketPilot.COUNTDOWN;
        if (!up) {
            return "boost_not_now";
        }
        return light ? "boost_light" : null;
    }

    boolean stability(ServerLevel level, BlockPos at, ServerPlayer player, AutopilotBlockEntity.Phase now, double radio, double across) {
        long time = level.getGameTime();
        if (unstable) {
            unstable = false;
            changed = true;
            level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, SWITCH_ON_PITCH);
            level.playSound(null, at, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, NOTE_VOLUME, SAVED_PITCH);
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.stability_on"), true);
            return true;
        }
        String refused = stabilityRefusal(now, radio, across, time);
        if (refused != null) {
            return refuse(level, at, player, refused);
        }
        unstable = true;
        adrift = false;
        unstableSince = time;
        nextAlarm = time;
        stirred = time;
        changed = true;
        for (int i = 0; i < swayPhases.length; i++) {
            swayPhases[i] = level.getRandom().nextDouble();
        }
        level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, SWITCH_OFF_PITCH);
        player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.stability_off"), true);
        return true;
    }

    @Nullable
    private String stabilityRefusal(AutopilotBlockEntity.Phase now, double radio, double across, long time) {
        if (!SkylinersConfig.ROCKET_STABILITY_SWITCH.get()) {
            return "switched_off";
        }
        if (lockedOut(time)) {
            return "stability_locked";
        }
        boolean settled = now == AutopilotBlockEntity.Phase.CRUISE && now == phase && time - phaseSince >= PHASE_SETTLE;
        if (!settled || radio < OFF_LOWEST) {
            return "stability_not_now";
        }
        return boosting(time) || across > SWITCH_FASTEST ? "stability_unsteady" : null;
    }

    boolean turn(ServerLevel level, BlockPos at, ServerPlayer player, AutopilotBlockEntity.Phase now) {
        chosen = chosen.turned(player.isShiftKeyDown());
        changed = true;
        level.playSound(null, at, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, CLICK_VOLUME, DETENT_PITCH);
        if (chosen == Mode.ARC && !SkylinersConfig.ROCKET_ARC_ASCENT.get()) {
            return refuse(level, at, player, "arc_switched_off");
        }
        boolean later = now == AutopilotBlockEntity.Phase.DESCENT || now == AutopilotBlockEntity.Phase.LAND;
        float pitch = later ? NOTED_PITCH : chosen.pitch;
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, NOTE_VOLUME, pitch);
        String said = "message.skyliners.rocket_controls.mode_" + chosen.getSerializedName() + (later ? "_later" : "");
        player.displayClientMessage(Component.translatable(said), true);
        return true;
    }

    static boolean abortable(AutopilotBlockEntity.Phase in, double radio) {
        return switch (in) {
            case TAKEOFF, CLIMB, CRUISE, DESCENT -> true;
            case LAND -> radio > ABORT_LOWEST;
            default -> false;
        };
    }

    private static boolean refuse(ServerLevel level, BlockPos at, ServerPlayer player, String why) {
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, NOTE_VOLUME, REFUSED_PITCH);
        player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls." + why), true);
        return false;
    }

    Panel panel(long now, AutopilotBlockEntity.Phase in, int counted, boolean light, boolean abortReady, boolean flies) {
        Boost lamp = boosting(now) ? Boost.BOOSTING : cooling(now) ? Boost.COOLING
            : boostRefusal(in, counted, light, now) == null ? Boost.READY : Boost.DARK;
        Stability stability = unstable ? Stability.OFF : lockedOut(now) ? Stability.LOCKED : Stability.HOLDING;
        return new Panel(true, lamp, rested(now), stability, chosen, abortReady, flies);
    }

    void stop() {
        boolean were = boostUntil != NEVER || restUntil != NEVER || unstable || lockedUntil != NEVER;
        boostUntil = NEVER;
        restUntil = NEVER;
        unstable = false;
        lockedUntil = NEVER;
        changed |= were;
    }

    void save(CompoundTag tag) {
        tag.putString("Mode", chosen.name());
        tag.putString("FlyingMode", flying.name());
    }

    void load(CompoundTag tag) {
        chosen = Mode.named(tag.getString("Mode"));
        flying = tag.contains("FlyingMode") ? Mode.named(tag.getString("FlyingMode")) : chosen;
    }

    void saveShown(CompoundTag tag) {
        tag.putString("RocketMode", chosen.name());
        tag.putLong("RocketBoostUntil", boostUntil);
        tag.putLong("RocketRestUntil", restUntil);
        tag.putBoolean("RocketUnstable", unstable);
        tag.putLong("RocketLockedUntil", lockedUntil);
    }

    void loadShown(CompoundTag tag) {
        if (tag.contains("RocketMode")) {
            chosen = Mode.named(tag.getString("RocketMode"));
        }
        boostUntil = tag.contains("RocketBoostUntil") ? tag.getLong("RocketBoostUntil") : NEVER;
        restUntil = tag.contains("RocketRestUntil") ? tag.getLong("RocketRestUntil") : NEVER;
        unstable = tag.getBoolean("RocketUnstable");
        lockedUntil = tag.contains("RocketLockedUntil") ? tag.getLong("RocketLockedUntil") : NEVER;
    }
}
