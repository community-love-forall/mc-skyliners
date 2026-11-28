package dev.skyliners.autopilot;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

final class Airtime {
    private long until;
    @Nullable
    private Runnable cut;

    record Said(List<ServerPlayer> heard, ResourceLocation sound) implements Runnable {
        @Override
        public void run() {
            for (ServerPlayer player : heard) {
                player.connection.send(new ClientboundStopSoundPacket(sound, SoundSource.VOICE));
            }
        }
    }

    boolean free(long now) {
        return now >= until;
    }

    boolean quietFor(long now, int ticks) {
        return now >= until + ticks;
    }

    void take(long now, int ticks) {
        take(now, ticks, null);
    }

    void take(long now, int ticks, @Nullable Runnable cut) {
        if (now + ticks >= until) {
            this.cut = cut;
        }
        until = Math.max(until, now + ticks);
    }

    void interrupt(long now) {
        if (cut != null && now < until) {
            cut.run();
            until = now;
        }
        cut = null;
    }
}
