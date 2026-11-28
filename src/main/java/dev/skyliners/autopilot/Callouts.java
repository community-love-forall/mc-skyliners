package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class Callouts {
    private static final int[] HEIGHTS = {100, 50, 40, 30, 20, 10};
    private static final List<Holder<SoundEvent>> HEIGHT_CALLS = List.of(
        SkylinersRegistry.CALLOUT_100, SkylinersRegistry.CALLOUT_50, SkylinersRegistry.CALLOUT_40,
        SkylinersRegistry.CALLOUT_30, SkylinersRegistry.CALLOUT_20, SkylinersRegistry.CALLOUT_10
    );
    private static final double RETARD = 4;
    static final double ON_GROUND = 1.5;
    private static final double V1 = 0.85;
    private static final double POSITIVE_RATE = 1.5;
    private static final double POSITIVE_RATE_HEIGHT = 4;
    private static final double ARM_HEIGHT = 110;
    private static final double BANK_LIMIT = 35;
    private static final double SINK_LIMIT = 12;
    private static final double PULL_UP_HEIGHT = 40;
    private static final double FLOWN = 10;
    static final double BUTTER_SINK = 1.0;
    private static final int WARNING_REPEAT = 80;
    private static final int SPOKEN = 70;
    private static final double BANK_MARGIN = 10;
    private static final double PULL_UP_MARGIN = 20;
    private static final int LOOKAHEAD_MARGIN = 20;
    private static final double HEARING = 64;
    private static final long NEVER = Long.MIN_VALUE;

    private boolean calledV1;
    private boolean calledRotate;
    private boolean calledPositiveRate;
    private boolean armed;
    private boolean calledRetard;
    private boolean flown;
    private double lastRadio = Double.NaN;
    private double lastClimb;
    private double lastRoll;
    private boolean rolling;
    private int warningCooldown;
    private long watched = NEVER;
    private final Airtime airtime;

    Callouts(Airtime airtime) {
        this.airtime = airtime;
    }

    void watch(ServerLevel level, SableFlight.State state, double wheelsBelow, Supplier<List<ServerPlayer>> aboard) {
        watched = level.getGameTime();
        Vec3 position = state.position();
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(position.x), Mth.floor(position.z));
        double radio = position.y - 0.5 - wheelsBelow - ground;
        double speed = state.airspeed();
        double climb = state.velocity().y;
        double rotateSpeed = SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get();
        boolean onGround = radio < ON_GROUND;
        double last = Double.isNaN(lastRadio) ? radio : lastRadio;
        lastRadio = radio;
        double sink = -lastClimb;
        lastClimb = climb;
        lastRoll = state.roll();
        rolling = !calledPositiveRate && (onGround ? speed >= 3 : calledRotate);
        warningCooldown = Math.max(0, warningCooldown - 1);

        if (radio > FLOWN) {
            flown = true;
        } else if (onGround && last >= ON_GROUND && flown) {
            flown = false;
            if (sink < BUTTER_SINK) {
                aboard.get().forEach(FirstFlight.BUTTER_LANDING::award);
            }
        }

        if (onGround && speed < 3) {
            calledV1 = false;
            calledRotate = false;
            calledPositiveRate = false;
            calledRetard = false;
            armed = false;
            return;
        }
        if (onGround && !calledV1 && speed >= V1 * rotateSpeed) {
            calledV1 = true;
            say(level, position, SkylinersRegistry.CALLOUT_V1);
        } else if (onGround && calledV1 && !calledRotate && speed >= rotateSpeed) {
            calledRotate = true;
            say(level, position, SkylinersRegistry.CALLOUT_ROTATE);
        } else if (!onGround && !calledPositiveRate && climb > POSITIVE_RATE && radio > POSITIVE_RATE_HEIGHT) {
            calledPositiveRate = true;
            say(level, position, SkylinersRegistry.CALLOUT_POSITIVE_RATE);
            aboard.get().forEach(FirstFlight.CLEARED_FOR_TAKEOFF::award);
        }

        if (radio > ARM_HEIGHT) {
            armed = true;
            calledRetard = false;
        }
        if (armed && climb < 0) {
            for (int i = 0; i < HEIGHTS.length; i++) {
                if (last > HEIGHTS[i] && radio <= HEIGHTS[i]) {
                    say(level, position, HEIGHT_CALLS.get(i));
                }
            }
            if (!calledRetard && last > RETARD && radio <= RETARD) {
                calledRetard = true;
                say(level, position, SkylinersRegistry.CALLOUT_RETARD);
            }
        }

        if (warningCooldown == 0 && !onGround) {
            if (Math.abs(state.roll()) > BANK_LIMIT) {
                warningCooldown = WARNING_REPEAT;
                say(level, position, SkylinersRegistry.CALLOUT_BANK_ANGLE);
            } else if (radio < PULL_UP_HEIGHT && climb < -SINK_LIMIT) {
                warningCooldown = WARNING_REPEAT;
                say(level, position, SkylinersRegistry.CALLOUT_PULL_UP);
            }
        }
    }

    boolean mayCall(long now, int ticks) {
        return watched != NEVER && now - watched <= 1 && !quietFor(ticks);
    }

    boolean quietFor(int ticks) {
        if (Double.isNaN(lastRadio) || rolling) {
            return false;
        }
        if (Math.abs(lastRoll) > BANK_LIMIT - BANK_MARGIN || lastRadio < PULL_UP_HEIGHT + PULL_UP_MARGIN && lastClimb < -SINK_LIMIT / 2) {
            return false;
        }
        if (!armed || lastClimb >= 0) {
            return true;
        }
        double lowest = lastRadio + lastClimb * (ticks + LOOKAHEAD_MARGIN) / 20.0;
        for (int height : HEIGHTS) {
            if (lastRadio > height && lowest <= height) {
                return false;
            }
        }
        return calledRetard || lastRadio <= RETARD || lowest > RETARD;
    }

    private void say(ServerLevel level, Vec3 position, Holder<SoundEvent> sound) {
        long now = level.getGameTime();
        airtime.interrupt(now);
        airtime.take(now, VoiceLength.ticks(sound, SPOKEN));
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(position) < HEARING * HEARING) {
                player.connection.send(new ClientboundSoundEntityPacket(sound, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
            }
        }
    }
}
