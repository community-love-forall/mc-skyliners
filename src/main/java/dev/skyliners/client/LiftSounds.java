package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.entity.LiftCar;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class LiftSounds {
    private static final Map<LiftCar, Hum> PLAYING = new WeakHashMap<>();
    private static final Map<LiftCar, Music> MUSIC = new WeakHashMap<>();
    private static final float VOLUME = 0.7F;
    private static final double HEAD_HEIGHT = 1.5;
    private static final double MUSIC_REACH = 3;
    private static final float MUSIC_FADE = 1F / 6;
    private static final int MUSIC_RETRY = 20;

    private LiftSounds() {
    }

    public static void tick(LiftCar car) {
        if (car.heading() == 0) {
            return;
        }
        Hum hum = PLAYING.get(car);
        if (hum == null || hum.isStopped()) {
            hum = new Hum(car);
            PLAYING.values().removeIf(Hum::isStopped);
            PLAYING.put(car, hum);
            Minecraft.getInstance().getSoundManager().play(hum);
        }
        if (SkylinersClientConfig.LIFT_MUSIC.get()) {
            music(car);
        }
    }

    private static void music(LiftCar car) {
        Music music = MUSIC.get(car);
        long now = car.level().getGameTime();
        if (music != null && !music.isStopped() && now - music.ticked < MUSIC_RETRY) {
            return;
        }
        if (!inEarshot(car)) {
            return;
        }
        music = new Music(car, now);
        MUSIC.values().removeIf(Music::isStopped);
        MUSIC.put(car, music);
        Minecraft.getInstance().getSoundManager().play(music);
    }

    private static boolean inEarshot(LiftCar car) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        if (player.getVehicle() == car) {
            return true;
        }
        Vec3 heard = SableClient.toWorld(car.level(), car.position().add(0, HEAD_HEIGHT, 0));
        return heard.distanceToSqr(player.getEyePosition()) <= MUSIC_REACH * MUSIC_REACH;
    }

    private abstract static class Riding extends AbstractTickableSoundInstance {
        protected final LiftCar car;

        Riding(SoundEvent sound, SoundSource source, LiftCar car, float volume) {
            super(sound, source, RandomSource.create());
            this.car = car;
            this.looping = true;
            this.delay = 0;
            this.volume = volume;
            follow();
        }

        protected final void follow() {
            x = car.getX();
            y = car.getY() + HEAD_HEIGHT;
            z = car.getZ();
        }
    }

    private static final class Hum extends Riding {
        Hum(LiftCar car) {
            super(SkylinersRegistry.LIFT_HUM.get(), SoundSource.BLOCKS, car, VOLUME);
        }

        @Override
        public void tick() {
            if (car.isRemoved() || car.heading() == 0) {
                stop();
                return;
            }
            follow();
        }
    }

    private static final class Music extends Riding {
        private long ticked;

        Music(LiftCar car, long startedAt) {
            super(SkylinersRegistry.LIFT_MUSIC.get(), SoundSource.RECORDS, car, 1);
            ticked = startedAt;
        }

        @Override
        public void tick() {
            ticked = car.level().getGameTime();
            if (car.isRemoved()) {
                stop();
                return;
            }
            follow();
            boolean playing = car.heading() != 0 && SkylinersClientConfig.LIFT_MUSIC.get();
            volume = Math.min(1, volume + (playing ? MUSIC_FADE : -MUSIC_FADE));
            if (volume <= 0) {
                stop();
            }
        }
    }
}
