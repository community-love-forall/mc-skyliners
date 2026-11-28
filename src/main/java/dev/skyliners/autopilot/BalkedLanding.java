package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

final class BalkedLanding {
    private static final int GIVE_UP_TICKS = 100;
    private static final double SINKING = 1.5;
    private static final double RISING = 1;
    private static final int TRIES = 2;
    private static final double SAME_PIN = 16;
    private static final double CLIMB_BACK = 12;
    private static final double LEAST_SPEED = 4;
    private static final int VOICE_LONGEST = 90;

    private double height;
    private int stoppedFor;
    private int givenUp;
    private double pinX;
    private double pinZ;
    private boolean offOnceDown;
    private boolean resting;

    boolean watch(AutopilotBlockEntity.Phase phase, boolean legsDown, double height) {
        boolean landing = phase == AutopilotBlockEntity.Phase.DESCENT || phase == AutopilotBlockEntity.Phase.LAND;
        boolean comingDown = legsDown && landing;
        if (!comingDown || height < this.height - SINKING || height > this.height + RISING) {
            this.height = height;
            stoppedFor = 0;
            return false;
        }
        stoppedFor++;
        return stoppedFor >= GIVE_UP_TICKS;
    }

    void giveUp(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight, FreighterPilot pilot) {
        stoppedFor = 0;
        Vec3 middle = pilot.middle(flight);
        boolean pinned = autopilot.lateral == AutopilotBlockEntity.Lateral.DESTINATION;
        count(pinned ? autopilot.orbitX : middle.x, pinned ? autopilot.orbitZ : middle.z);
        boolean enough = givenUp >= TRIES;
        if (offOnceDown || enough && Aboard.players(autopilot).isEmpty()) {
            letGo(level, autopilot, pilot);
            return;
        }
        if (!pinned) {
            autopilot.lateral = AutopilotBlockEntity.Lateral.DESTINATION;
            autopilot.orbitX = middle.x;
            autopilot.orbitZ = middle.z;
        }
        autopilot.targetAltitude = flight.position().y + CLIMB_BACK;
        autopilot.landAtPin = !enough;
        pilot.balked(middle);
        if (enough) {
            hold(level, autopilot);
        } else {
            goRound(level, autopilot);
        }
        autopilot.changed();
    }

    private void count(double x, double z) {
        givenUp = Math.hypot(x - pinX, z - pinZ) <= SAME_PIN ? givenUp + 1 : 1;
        pinX = x;
        pinZ = z;
    }

    private static void goRound(ServerLevel level, AutopilotBlockEntity autopilot) {
        autopilot.targetSpeed = Math.max(autopilot.targetSpeed, LEAST_SPEED);
        autopilot.goAround(level);
        sayAboard(autopilot, SkylinersRegistry.FREIGHTER_COMPUTER_BALKED,
            Component.translatable("message.skyliners.autopilot.balked_freighter"));
    }

    private static void hold(ServerLevel level, AutopilotBlockEntity autopilot) {
        autopilot.callOffLanding();
        level.playSound(null, autopilot.getBlockPos(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS,
            AutopilotBlockEntity.NOTE_VOLUME, AutopilotBlockEntity.NOTE_LOW);
        sayAboard(autopilot, SkylinersRegistry.FREIGHTER_COMPUTER_HOLDING,
            Component.translatable("message.skyliners.autopilot.balked_holding_freighter"));
    }

    private void letGo(ServerLevel level, AutopilotBlockEntity autopilot, FreighterPilot pilot) {
        resting = true;
        pilot.stop(level, autopilot.getBlockPos());
        autopilot.settle(level);
        Component said = Component.translatable("message.skyliners.autopilot.balked_off_freighter");
        Aboard.players(autopilot).forEach(player -> player.displayClientMessage(said, false));
    }

    static void sayAboard(AutopilotBlockEntity autopilot, Holder<SoundEvent> line, Component words) {
        long seed = autopilot.getLevel().getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.displayClientMessage(words, false);
            player.connection.send(new ClientboundSoundEntityPacket(line, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
        }
        autopilot.holdFloor(VoiceLength.ticks(line, VOICE_LONGEST));
    }

    void offOnceDown() {
        offOnceDown = true;
    }

    void calledOff() {
        offOnceDown = false;
    }

    void forget() {
        stoppedFor = 0;
        givenUp = 0;
        offOnceDown = false;
        resting = false;
    }

    boolean resting() {
        return resting;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("RestingOffHerLegs", resting);
        tag.putBoolean("OffOnceDown", offOnceDown);
    }

    void load(CompoundTag tag) {
        resting = tag.getBoolean("RestingOffHerLegs");
        offOnceDown = tag.getBoolean("OffOnceDown");
    }
}
