package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.entity.Rover;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

public final class RoverSounds {
    private static final Map<Rover, Motor> PLAYING = new WeakHashMap<>();

    private RoverSounds() {
    }

    public static void tick(Rover rover) {
        if (!rover.moving()) {
            return;
        }
        Motor motor = PLAYING.get(rover);
        if (motor == null || motor.isStopped()) {
            motor = new Motor(rover);
            PLAYING.values().removeIf(Motor::isStopped);
            PLAYING.put(rover, motor);
            Minecraft.getInstance().getSoundManager().play(motor);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        PLAYING.clear();
    }

    private static final class Motor extends AbstractTickableSoundInstance {
        private static final float LOWEST_PITCH = 0.8F;
        private static final float HIGHEST_PITCH = 1.4F;
        private static final float LOUDEST = 0.9F;
        private static final float TURNING = 0.4F;
        private static final float EASING = 0.25F;
        private static final float SILENT = 0.02F;

        private final Rover rover;
        private Vec3 last;

        Motor(Rover rover) {
            super(SkylinersRegistry.ROVER_MOTOR.get(), SoundSource.NEUTRAL, RandomSource.create());
            this.rover = rover;
            this.looping = true;
            this.delay = 0;
            this.volume = SILENT;
            this.pitch = LOWEST_PITCH;
            this.last = where();
            this.x = last.x;
            this.y = last.y;
            this.z = last.z;
        }

        private Vec3 where() {
            return SableClient.toWorld(rover.level(), rover.position());
        }

        @Override
        public void tick() {
            if (rover.isRemoved()) {
                stop();
                return;
            }
            Vec3 now = where();
            double speed = Math.min(now.subtract(last).horizontalDistance(), Rover.TOP_SPEED);
            last = now;
            x = now.x;
            y = now.y;
            z = now.z;
            float share = (float) (speed / Rover.TOP_SPEED);
            float wanted = rover.moving() ? Math.max(TURNING, share) * LOUDEST : 0;
            volume += (wanted - volume) * EASING;
            pitch = Mth.lerp(share, LOWEST_PITCH, HIGHEST_PITCH);
            if (!rover.moving() && volume < SILENT) {
                stop();
            }
        }
    }
}
