package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.club.BandstandBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class ClubBand {
    private static final double STARTS_WITHIN = 14;
    private static final double FADES_PAST = 18;
    private static final float FADE = 0.05F;
    static final float BEAT_TICKS = 20 * 60 / 160F;

    @Nullable
    private static Song song;

    private ClubBand() {
    }

    private static final class Song extends AbstractTickableSoundInstance {
        private final BandstandBlockEntity stand;
        private int ticks;
        private boolean leaving;

        Song(BandstandBlockEntity stand) {
            super(SkylinersRegistry.CLUB_BAND.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.stand = stand;
            looping = true;
            delay = 0;
            attenuation = Attenuation.LINEAR;
            volume = FADE;
            follow();
        }

        @Override
        public void tick() {
            if (stand.isRemoved()) {
                stop();
                return;
            }
            ticks++;
            follow();
            volume = Math.min(1, volume + (leaving ? -FADE : FADE));
            if (volume <= 0) {
                stop();
            }
        }

        private void follow() {
            Vec3 stage = SableClient.toWorld(stand.getLevel(), Vec3.atCenterOf(stand.getBlockPos()));
            x = stage.x;
            y = stage.y;
            z = stage.z;
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        LocalPlayer player = Minecraft.getInstance().player;
        if (song != null && (song.isStopped() || song.stand.isRemoved() || song.stand.getLevel() != level)) {
            song = null;
        }
        if (level == null || player == null || !SkylinersClientConfig.CLUB_MUSIC.get()) {
            if (song != null) {
                song.leaving = true;
            }
            return;
        }
        if (song != null) {
            song.leaving = distance(song.stand, player) > FADES_PAST;
            return;
        }
        BandstandBlockEntity near = nearest(level, player);
        if (near != null) {
            song = new Song(near);
            Minecraft.getInstance().getSoundManager().play(song);
        }
    }

    @Nullable
    private static BandstandBlockEntity nearest(ClientLevel level, LocalPlayer player) {
        BandstandBlockEntity nearest = null;
        double best = STARTS_WITHIN;
        for (BandstandBlockEntity stand : BandstandBlockEntity.loaded(level)) {
            double distance = distance(stand, player);
            if (distance < best) {
                nearest = stand;
                best = distance;
            }
        }
        return nearest;
    }

    private static double distance(BandstandBlockEntity stand, LocalPlayer player) {
        return SableClient.toPlot(stand.getLevel(), stand.getBlockPos(), player.position(), false).distanceTo(Vec3.atCenterOf(stand.getBlockPos()));
    }

    static float beat(BandstandBlockEntity stand, float partialTick) {
        if (song == null || song.stand != stand || song.leaving) {
            return -1;
        }
        return (song.ticks + partialTick) % BEAT_TICKS / BEAT_TICKS;
    }
}
