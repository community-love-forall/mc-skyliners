package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class EdgeOfSpace {
    public static final int HEIGHT = 1000;
    private static final double AT_EDGE = 2;
    private static final double BACK_DOWN = 100;
    private static final int WAIT_MOST = 60 * 20;
    private static final int LONGEST = 15 * 20;

    @Nullable
    private Boolean welcomed;
    private int waited;

    public static boolean reached(double height) {
        return height >= HEIGHT - AT_EDGE;
    }

    public static boolean wellUnder(double height) {
        return height < HEIGHT - BACK_DOWN;
    }

    void watch(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        double height = flight.position().y;
        if (welcomed == null) {
            welcomed = reached(height);
        }
        if (wellUnder(height)) {
            welcomed = false;
            waited = 0;
            return;
        }
        if (welcomed || !reached(height)) {
            return;
        }
        if (waited == 0) {
            Aboard.players(autopilot).forEach(FirstFlight.EDGE_OF_SPACE::award);
        }
        if (autopilot.quiet()) {
            announce(level, autopilot, SkylinersRegistry.ANNOUNCEMENT_SPACE);
            welcomed = true;
        } else {
            waited++;
            welcomed = waited >= WAIT_MOST;
        }
    }

    static int announce(ServerLevel level, AutopilotBlockEntity autopilot, Holder<SoundEvent> announcement) {
        Holder<SoundEvent> said = autopilot.says(announcement);
        int length = VoiceLength.ticks(said, LONGEST);
        autopilot.holdFloor(length);
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.connection.send(new ClientboundSoundEntityPacket(said, SoundSource.VOICE, player, 1.0F, 1.0F, seed));
        }
        return length;
    }
}
