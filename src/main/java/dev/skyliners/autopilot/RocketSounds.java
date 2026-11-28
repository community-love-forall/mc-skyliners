package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import java.util.Arrays;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

final class RocketSounds {
    private static final int HOLD_MOST = 9 * SharedConstants.TICKS_PER_SECOND;
    private static final double LAUNCH_HEARD = 128;
    private static final int WORD_LENGTH = 24;
    private static final int CALLOUT_LENGTH = 40;
    private static final int THRUST_STEPS = 20;
    private static final int THRUST_EVERY = 10;
    private static final int JETS = 8;
    private static final int JET_LEAST = 3;
    private static final int JET_RESTED = 10;
    private static final int JET_AGAIN = 40;
    private static final int PUFF_AGAIN = 10;
    private static final float PUFF_VOLUME = 0.35F;
    private static final float PUFF_STRAY = 0.1F;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final Airtime airtime;
    private int held;
    private final ShownShare shown = new ShownShare(THRUST_STEPS, THRUST_EVERY);
    private boolean lit;
    private boolean landed;
    private final long[] jetFired = new long[JETS];
    private final long[] jetPuffed = new long[JETS];
    private long puffed = NEVER;

    RocketSounds(Airtime airtime) {
        this.airtime = airtime;
        Arrays.fill(jetFired, NEVER);
        Arrays.fill(jetPuffed, NEVER);
    }

    boolean holdsCountdown(AutopilotBlockEntity.Phase phase, int counted, boolean quiet) {
        if (phase != AutopilotBlockEntity.Phase.TAKEOFF || counted > 0 || quiet || held >= HOLD_MOST) {
            held = 0;
            return false;
        }
        held++;
        return true;
    }

    void count(ServerLevel level, Vec3 middle, int counted) {
        int left = Mth.clamp(Mth.positiveCeilDiv(RocketPilot.COUNTDOWN - counted, SharedConstants.TICKS_PER_SECOND), 0,
            SkylinersRegistry.LAUNCH_COUNT.size());
        long now = level.getGameTime();
        if (left == SkylinersRegistry.LAUNCH_COUNT.size()) {
            airtime.interrupt(now);
        }
        airtime.take(now, RocketPilot.COUNTDOWN - counted + VoiceLength.ticks(SkylinersRegistry.LAUNCH_LIFTOFF, WORD_LENGTH));
        overTheRadio(level, middle, left > 0 ? SkylinersRegistry.LAUNCH_COUNT.get(left - 1) : SkylinersRegistry.LAUNCH_LIFTOFF);
    }

    static void overTheRadio(ServerLevel level, Vec3 middle, Holder<SoundEvent> said) {
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(middle) < LAUNCH_HEARD * LAUNCH_HEARD) {
                player.connection.send(new ClientboundSoundEntityPacket(said, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
            }
        }
    }

    boolean tick(ServerLevel level, BlockPos origin, RocketPilot pilot, AutopilotBlockEntity.Phase phase, BlockEntity autopilot) {
        RocketPilot.Report report = pilot.report();
        List<BlockPos> relays = pilot.jetRelays();
        for (int jet = 0; jet < JETS; jet++) {
            if (report.jets().get(jet) > 0 && relays.get(jet) != null) {
                fired(level, origin.offset(relays.get(jet)), jet, report.jets().get(jet));
            }
        }
        boolean firing = report.thrust() > 0;
        if (lit && !firing && phase == AutopilotBlockEntity.Phase.LAND && !landed) {
            landed = true;
            touchdown(level, autopilot);
        }
        landed = landed && phase == AutopilotBlockEntity.Phase.LAND;
        lit = firing;
        return shown.take(report.thrust(), level.getGameTime());
    }

    private void fired(ServerLevel level, BlockPos at, int jet, int signal) {
        long now = level.getGameTime();
        boolean fromRest = now - jetFired[jet] > JET_RESTED;
        jetFired[jet] = now;
        if (!fromRest || signal < JET_LEAST || now - jetPuffed[jet] < JET_AGAIN || now - puffed < PUFF_AGAIN) {
            return;
        }
        jetPuffed[jet] = now;
        puffed = now;
        float pitch = 1 + (level.getRandom().nextFloat() * 2 - 1) * PUFF_STRAY;
        level.playSound(null, at, SkylinersRegistry.ROCKET_JET_PUFF.get(), SoundSource.BLOCKS, PUFF_VOLUME, pitch);
    }

    private void touchdown(ServerLevel level, BlockEntity autopilot) {
        long now = level.getGameTime();
        airtime.interrupt(now);
        airtime.take(now, VoiceLength.ticks(SkylinersRegistry.CALLOUT_TOUCHDOWN, CALLOUT_LENGTH));
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.connection.send(new ClientboundSoundEntityPacket(SkylinersRegistry.CALLOUT_TOUCHDOWN, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
        }
    }

    float thrust() {
        return shown.shown();
    }

    void saveShown(CompoundTag tag) {
        shown.save(tag, "RocketThrust");
    }

    void loadShown(CompoundTag tag) {
        shown.load(tag, "RocketThrust");
    }
}
