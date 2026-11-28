package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.RocketFlight;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class RocketRoar {
    private static final Map<AutopilotBlockEntity, Engines> ROCKETS = new WeakHashMap<>();
    private static final float LEAST_VOLUME = 0.5F;
    private static final float MOST_VOLUME = 1.0F;
    private static final float LEAST_PITCH = 0.8F;
    private static final float MOST_PITCH = 1.1F;
    private static final float IGNITION_VOLUME = 1.0F;
    private static final float TOUCHDOWN_VOLUME = 1.0F;
    private static final int IGNITION_LEAD = 15;
    private static final int IGNITION_RISE = 25;
    private static final int CUTOFF_FADE = 4;
    private static final float LIFT_OFF_SHAKE = 0.8F;
    private static final int LIFT_OFF_SHAKE_TICKS = 60;
    private static final float NEAR_SHARE = 1.0F;
    private static final double NEAR_LOW = 15;
    private static final double NEAR_HIGH = 60;
    private static final float GROUND_SHAKE = 0.9F;
    private static final double SHAKE_FELT = 80;
    private static final float FAR_BOOM = 0.35F;
    private static final float NEAR_BOOM = 1.0F;
    private static final int AGAIN = 60;
    private static final float BOOST_PITCH = 0.1F;
    private static final float BOOST_VOLUME = 1.0F;
    private static final float BOOST_CUTOUT_VOLUME = 0.8F;
    private static final float BOOST_SHAKE = 0.6F;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private RocketRoar() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        EngineRoar.forEach(ROCKETS, Craft.ROCKET, Engines::new,
            (rocket, engines) -> engines.tick(minecraft, rocket, rocket.getLevel().getGameTime()));
    }

    public static void shockwave(float strength) {
        Minecraft minecraft = Minecraft.getInstance();
        float volume = Mth.lerp(Mth.clamp(strength, 0, 1), FAR_BOOM, NEAR_BOOM);
        minecraft.getSoundManager().play(new SimpleSoundInstance(SkylinersRegistry.ROCKET_SHOCKWAVE.get().getLocation(), SoundSource.BLOCKS, volume,
            1.0F, RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
        CameraShake.blast(strength);
    }

    static Vec3 exhaust(AutopilotBlockEntity rocket) {
        BoundingBox frame = rocket.frame();
        return frame == null ? Vec3.atCenterOf(rocket.getBlockPos())
            : new Vec3((frame.minX() + frame.maxX() + 1) / 2.0, frame.minY(), (frame.minZ() + frame.maxZ() + 1) / 2.0);
    }

    private static void once(Minecraft minecraft, AutopilotBlockEntity rocket, Supplier<SoundEvent> outside, Supplier<SoundEvent> aboard,
                             float volume, boolean inside) {
        EngineRoar.once(minecraft, exhaust(rocket), outside.get(), aboard.get(), volume, inside, EngineRoar.ABOARD_SHARE);
    }

    private static final class Engines {
        private float heard = EngineRoar.UNHEARD;
        @Nullable
        private EngineRoar outside;
        @Nullable
        private EngineRoar aboard;
        @Nullable
        private EngineRoar near;
        private long litAt = NEVER;
        private long quietUntil = NEVER;
        private boolean boosted;

        void tick(Minecraft minecraft, AutopilotBlockEntity rocket, long now) {
            float thrust = RocketFlight.thrustOf(rocket);
            boolean inside = SableClient.isAboard(minecraft.player, rocket);
            if (heard == 0 && thrust > 0 && rocket.phase() == AutopilotBlockEntity.Phase.TAKEOFF) {
                litAt = now;
                once(minecraft, rocket, SkylinersRegistry.ROCKET_IGNITION, SkylinersRegistry.ROCKET_IGNITION_ABOARD, IGNITION_VOLUME, inside);
                if (inside) {
                    CameraShake.turbulence(LIFT_OFF_SHAKE, LIFT_OFF_SHAKE_TICKS);
                }
            }
            if (heard > 0 && thrust <= 0) {
                stopping(minecraft, rocket, inside, now);
            }
            heard = thrust;
            boolean boosting = thrust > 0 && RocketFlight.controlsOf(rocket).boosting(now);
            boost(minecraft, rocket, boosting, inside, now);
            boolean stopped = thrust <= 0;
            float share = Mth.clamp(thrust, 0, 1);
            float volume = stopped || now - litAt < IGNITION_LEAD ? 0 : boosting ? MOST_VOLUME : Mth.lerp(share, LEAST_VOLUME, MOST_VOLUME);
            float pitch = stopped ? EngineRoar.CUT_PITCH : Mth.lerp(share, LEAST_PITCH, MOST_PITCH) + (boosting ? BOOST_PITCH : 0);
            float step = stopped ? 1F / CUTOFF_FADE : now - litAt < IGNITION_LEAD + IGNITION_RISE ? 1F / IGNITION_RISE : EngineRoar.FADE;
            float pitchStep = stopped ? (MOST_PITCH - EngineRoar.CUT_PITCH) / CUTOFF_FADE : EngineRoar.PITCH_RATE;
            Vec3 at = exhaust(rocket);
            Vec3 exhaust = SableClient.toWorld(minecraft.level, at);
            float low = EngineRoar.lowness(minecraft.level, exhaust, NEAR_LOW, NEAR_HIGH);
            outside = EngineRoar.keep(minecraft, rocket, outside, SkylinersRegistry.ROCKET_ROAR.get(), at, false, inside ? 0 : volume, pitch, step,
                pitchStep);
            float nearVolume = inside ? 0 : volume * NEAR_SHARE * low;
            near = EngineRoar.keep(minecraft, rocket, near, SkylinersRegistry.ROCKET_ROAR_NEAR.get(), at, false, nearVolume, pitch, step, pitchStep);
            float aboardVolume = inside ? volume * EngineRoar.ABOARD_SHARE : 0;
            aboard = EngineRoar.keep(minecraft, rocket, aboard, SkylinersRegistry.ROCKET_ROAR_ABOARD.get(), at, true, aboardVolume, pitch, step,
                pitchStep);
            if (!inside && !stopped) {
                EngineRoar.shakeGround(minecraft, exhaust, low, GROUND_SHAKE, SHAKE_FELT);
            }
        }

        private void boost(Minecraft minecraft, AutopilotBlockEntity rocket, boolean boosting, boolean inside, long now) {
            if (boosting && !boosted) {
                once(minecraft, rocket, SkylinersRegistry.ROCKET_BOOST, SkylinersRegistry.ROCKET_BOOST_ABOARD, BOOST_VOLUME, inside);
                if (inside) {
                    CameraShake.turbulence(BOOST_SHAKE, RocketFlight.controlsOf(rocket).boostLeft(now));
                }
            }
            if (boosted && !boosting) {
                once(minecraft, rocket, SkylinersRegistry.BOOSTER_CUTOUT, SkylinersRegistry.BOOSTER_CUTOUT, BOOST_CUTOUT_VOLUME, inside);
            }
            boosted = boosting;
        }

        private void stopping(Minecraft minecraft, AutopilotBlockEntity rocket, boolean inside, long now) {
            if (now < quietUntil) {
                return;
            }
            quietUntil = now + AGAIN;
            if (rocket.phase() == AutopilotBlockEntity.Phase.LAND) {
                once(minecraft, rocket, SkylinersRegistry.ROCKET_TOUCHDOWN, SkylinersRegistry.ROCKET_TOUCHDOWN, TOUCHDOWN_VOLUME, inside);
            }
            float roaring = Mth.lerp(Mth.clamp(heard, 0, 1), LEAST_VOLUME, MOST_VOLUME);
            once(minecraft, rocket, SkylinersRegistry.ROCKET_CUTOFF, SkylinersRegistry.ROCKET_CUTOFF_ABOARD, roaring, inside);
        }
    }
}
