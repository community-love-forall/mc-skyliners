package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;

final class LaunchCallouts {
    static final double TOWER = 40;
    static final double MAX_Q = 160;
    private static final int WAIT_MOST = 3 * 20;
    private static final int LONGEST = 50;

    enum Milestone {
        TOWER_CLEARED(SkylinersRegistry.LAUNCH_TOWER_CLEARED),
        MAX_Q(SkylinersRegistry.LAUNCH_MAX_Q),
        MAIN_ENGINE_CUTOFF(SkylinersRegistry.LAUNCH_MAIN_ENGINE_CUTOFF),
        LANDING_BURN(SkylinersRegistry.LAUNCH_LANDING_BURN);

        private final Holder<SoundEvent> call;

        Milestone(Holder<SoundEvent> call) {
            this.call = call;
        }
    }

    @Nullable
    private Milestone passed;
    @Nullable
    private Milestone waiting;
    private int waited;
    private double lastRadio = Double.NaN;

    void begin() {
        passed = null;
        waiting = null;
        waited = 0;
        lastRadio = Double.NaN;
    }

    void watch(ServerLevel level, AutopilotBlockEntity autopilot, AutopilotBlockEntity.Phase phase, AutopilotBlockEntity.Phase next,
               SableFlight.State flight, double radio) {
        Milestone reached = reached(phase, next, flight, radio);
        lastRadio = radio;
        if (reached != null && (passed == null || reached.compareTo(passed) > 0)) {
            passed = reached;
            waiting = SkylinersConfig.ROCKET_CALLOUTS.get() ? reached : null;
            waited = 0;
        }
        if (waiting == null) {
            return;
        }
        if (autopilot.quiet()) {
            autopilot.holdFloor(VoiceLength.ticks(waiting.call, LONGEST));
            RocketSounds.overTheRadio(level, flight.position(), waiting.call);
            waiting = null;
        } else if (++waited >= WAIT_MOST) {
            waiting = null;
        }
    }

    @Nullable
    private Milestone reached(AutopilotBlockEntity.Phase phase, AutopilotBlockEntity.Phase next, SableFlight.State flight, double radio) {
        if (phase == AutopilotBlockEntity.Phase.CLIMB && next == AutopilotBlockEntity.Phase.CRUISE) {
            return Milestone.MAIN_ENGINE_CUTOFF;
        }
        if (phase == AutopilotBlockEntity.Phase.DESCENT && next == AutopilotBlockEntity.Phase.LAND) {
            return Milestone.LANDING_BURN;
        }
        if (lastRadio < TOWER && radio >= TOWER && flight.velocity().y > 0) {
            return Milestone.TOWER_CLEARED;
        }
        boolean climbing = phase == AutopilotBlockEntity.Phase.CLIMB && next == AutopilotBlockEntity.Phase.CLIMB;
        boolean throughMaxQ = lastRadio < MAX_Q && radio >= MAX_Q;
        return climbing && throughMaxQ && passed == Milestone.TOWER_CLEARED ? Milestone.MAX_Q : null;
    }
}
