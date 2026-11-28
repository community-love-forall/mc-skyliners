package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.block.Announcement;
import dev.skyliners.block.CabinLightsBlock;
import dev.skyliners.block.SeatbeltSwitchBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class CabinAnnouncements {
    private static final int LONGEST = 15 * 20;
    private static final int REPEAT = 20 * 20;
    private static final int AUDIENCE_WAIT = 10 * 20;

    private final Map<Announcement, Long> asked = new EnumMap<>(Announcement.class);
    private final Airtime airtime;
    private final Callouts callouts;
    @Nullable
    private Announcement waiting;
    @Nullable
    private Announcement onAir;
    private long onAirUntil;
    @Nullable
    private Airtime.Said heard;

    CabinAnnouncements(Airtime airtime, Callouts callouts) {
        this.airtime = airtime;
        this.callouts = callouts;
    }

    void announce(Announcement announcement, BlockEntity autopilot) {
        if (!(autopilot.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        Long last = asked.get(announcement);
        if (last != null && now - last < REPEAT) {
            return;
        }
        asked.put(announcement, now);
        if (!clear(now, announcement, autopilot) || !play(level, autopilot, announcement)) {
            waiting = announcement;
        }
    }

    private boolean clear(long now, Announcement announcement, BlockEntity autopilot) {
        return airtime.free(now) && !callouts.mayCall(now, VoiceLength.ticks(sound(announcement, autopilot), LONGEST));
    }

    Announcement.Standing standing(Announcement announcement, long now) {
        boolean speaking = onAir != null && now < onAirUntil;
        if (speaking && announcement == onAir) {
            return Announcement.Standing.ON_AIR;
        }
        if (announcement == waiting) {
            return Announcement.Standing.WAITING;
        }
        if (speaking || waiting != null) {
            return Announcement.Standing.HUSHED;
        }
        Long last = asked.get(announcement);
        return last != null && now - last < REPEAT ? Announcement.Standing.RESTING : Announcement.Standing.READY;
    }

    boolean waiting() {
        return waiting != null;
    }

    void letGo(Announcement announcement) {
        if (waiting == announcement) {
            waiting = null;
        }
    }

    void tick(BlockEntity autopilot) {
        if (waiting != null && autopilot.getLevel() instanceof ServerLevel level && clear(level.getGameTime(), waiting, autopilot) && play(level, autopilot, waiting)) {
            waiting = null;
        }
    }

    private boolean play(ServerLevel level, BlockEntity autopilot, Announcement announcement) {
        long now = level.getGameTime();
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        if (aboard.isEmpty() && now - asked.getOrDefault(announcement, now) < AUDIENCE_WAIT) {
            return false;
        }
        Holder<SoundEvent> sound = sound(announcement, autopilot);
        int length = VoiceLength.ticks(sound, LONGEST);
        heard = new Airtime.Said(aboard, sound.value().getLocation());
        airtime.take(now, length, this::cutShort);
        onAir = announcement;
        onAirUntil = now + length;
        if (announcement.seatbelts != null) {
            seatbelts(level, autopilot, announcement.seatbelts);
        }
        if (announcement.lights != null) {
            CabinLightsBlock.set(level, autopilot, announcement.lights);
        }
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : aboard) {
            player.connection.send(new ClientboundSoundEntityPacket(sound, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
        }
        return true;
    }

    private static Holder<SoundEvent> sound(Announcement announcement, BlockEntity autopilot) {
        return autopilot instanceof AutopilotBlockEntity pilot ? pilot.says(announcement.sound) : announcement.sound;
    }

    private void cutShort() {
        if (heard != null) {
            heard.run();
        }
        onAirUntil = 0;
    }

    private static void seatbelts(ServerLevel level, BlockEntity autopilot, boolean on) {
        for (SeatbeltSwitchBlockEntity seatbelts : SeatbeltSwitchBlockEntity.all(level)) {
            if (seatbelts.getBlockPos().closerThan(autopilot.getBlockPos(), AutopilotBlockEntity.FLIGHT_DECK)) {
                seatbelts.turn(on);
            }
        }
    }
}
