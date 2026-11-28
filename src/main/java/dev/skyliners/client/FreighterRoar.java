package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.FreighterFlight;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class FreighterRoar {
    private static final Map<AutopilotBlockEntity, Engines> FREIGHTERS = new WeakHashMap<>();
    private static final double LIFT_FULL = 0.5;
    private static final double LIFT_PART = 0.6;
    private static final double MAINS_PART = 0.6;
    private static final float LEAST_VOLUME = 0.5F;
    private static final float MOST_VOLUME = 1.0F;
    private static final float LEAST_PITCH = 0.85F;
    private static final float MOST_PITCH = 1.15F;
    private static final float HIGH_JETS = 0.2F;
    private static final float LOW_JETS = 1.0F;
    private static final double NEAR_LOW = 12;
    private static final double NEAR_HIGH = 48;
    private static final float IGNITION_VOLUME = 1.0F;
    private static final float SPOOL_VOLUME = 0.9F;
    private static final float LIFT_OFF_SHAKE = 0.5F;
    private static final int LIFT_OFF_SHAKE_TICKS = 50;
    private static final float GROUND_SHAKE = 0.6F;
    private static final double SHAKE_FELT = 50;
    private static final int CUT_FADE = 20;
    private static final int SPOOL_AGAIN = 100;
    private static final double FLYBY_WITHIN = 60;
    private static final double FLYBY_SPEED = 10;
    private static final int FLYBY_AGAIN = 200;
    private static final double BELLY_UP = 2;

    private FreighterRoar() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        EngineRoar.forEach(FREIGHTERS, Craft.FREIGHTER, Engines::new, (freighter, engines) -> engines.tick(minecraft, freighter));
    }

    private static float working(float lift, float mains) {
        return (float) Mth.clamp(LIFT_PART * lift / LIFT_FULL + MAINS_PART * mains, 0, 1);
    }

    private static final class Engines {
        private float heardLift = EngineRoar.UNHEARD;
        private float heardMains = EngineRoar.UNHEARD;
        private long ticks;
        @Nullable
        private EngineRoar roar;
        @Nullable
        private EngineRoar jets;
        @Nullable
        private EngineRoar aboard;
        private long spoolQuietUntil;
        private long flybyQuietUntil;
        @Nullable
        private Vec3 lastMiddle;
        private double lastDistance = Double.MAX_VALUE;

        void tick(Minecraft minecraft, AutopilotBlockEntity freighter) {
            ClientLevel level = minecraft.level;
            Vec3 middle = FreighterFlight.middleOf(freighter);
            if (middle == null) {
                return;
            }
            long now = ++ticks;
            float lift = FreighterFlight.liftOf(freighter);
            float mains = FreighterFlight.mainsOf(freighter);
            boolean inside = SableClient.isAboard(minecraft.player, freighter);
            Vec3 belly = new Vec3(middle.x, freighter.frame() == null ? middle.y : freighter.frame().minY() + BELLY_UP, middle.z);
            Vec3 stern = FreighterFlight.sternOf(freighter);
            lighting(minecraft, freighter, belly, stern, lift, mains, inside, now);
            heardLift = lift;
            heardMains = mains;
            boolean stopped = lift <= 0;
            float work = working(lift, mains);
            float volume = stopped ? 0 : Mth.lerp(work, LEAST_VOLUME, MOST_VOLUME);
            float pitch = stopped ? EngineRoar.CUT_PITCH : Mth.lerp(work, LEAST_PITCH, MOST_PITCH);
            float step = stopped ? 1F / CUT_FADE : EngineRoar.FADE;
            float pitchStep = stopped ? (MOST_PITCH - EngineRoar.CUT_PITCH) / CUT_FADE : EngineRoar.PITCH_RATE;
            Vec3 bellyInWorld = SableClient.toWorld(level, belly);
            float low = EngineRoar.lowness(level, bellyInWorld, NEAR_LOW, NEAR_HIGH);
            float blast = stopped ? 0 : Mth.lerp(low, HIGH_JETS, LOW_JETS);
            roar = EngineRoar.keep(minecraft, freighter, roar, SkylinersRegistry.FREIGHTER_ENGINE_ROAR.get(), stern, false, inside ? 0 : volume,
                pitch, step, pitchStep);
            jets = EngineRoar.keep(minecraft, freighter, jets, SkylinersRegistry.FREIGHTER_LIFT_JETS.get(), belly, false, inside ? 0 : blast, 1,
                step, 0);
            aboard = EngineRoar.keep(minecraft, freighter, aboard, SkylinersRegistry.FREIGHTER_ENGINE_IDLE.get(), middle, true,
                inside ? volume * EngineRoar.ABOARD_SHARE : 0, pitch, step, pitchStep);
            if (!inside && !stopped) {
                EngineRoar.shakeGround(minecraft, bellyInWorld, low, GROUND_SHAKE, SHAKE_FELT);
            }
            goingBy(minecraft, SableClient.toWorld(level, middle), middle, inside, now);
        }

        private void lighting(Minecraft minecraft, AutopilotBlockEntity freighter, Vec3 belly, Vec3 stern, float lift, float mains, boolean inside,
                              long now) {
            if (heardLift == 0 && lift > 0 && freighter.phase() == AutopilotBlockEntity.Phase.TAKEOFF) {
                SoundEvent thump = SkylinersRegistry.FREIGHTER_IGNITION.get();
                EngineRoar.once(minecraft, belly, thump, thump, IGNITION_VOLUME, inside, EngineRoar.ABOARD_SHARE);
                if (inside) {
                    CameraShake.turbulence(LIFT_OFF_SHAKE, LIFT_OFF_SHAKE_TICKS);
                }
            }
            if (heardMains == 0 && mains > 0 && now >= spoolQuietUntil) {
                spoolQuietUntil = now + SPOOL_AGAIN;
                SoundEvent spool = SkylinersRegistry.FREIGHTER_SPOOL.get();
                EngineRoar.once(minecraft, stern, spool, spool, SPOOL_VOLUME, inside, EngineRoar.ABOARD_SHARE);
            }
        }

        private void goingBy(Minecraft minecraft, Vec3 middleInWorld, Vec3 middle, boolean inside, long now) {
            double distance = minecraft.player.position().distanceTo(middleInWorld);
            double speed = lastMiddle == null ? 0 : middleInWorld.distanceTo(lastMiddle) * SharedConstants.TICKS_PER_SECOND;
            boolean closest = distance > lastDistance && lastDistance < FLYBY_WITHIN;
            if (closest && !inside && speed > FLYBY_SPEED && now >= flybyQuietUntil) {
                flybyQuietUntil = now + FLYBY_AGAIN;
                SoundEvent flyby = SkylinersRegistry.FREIGHTER_FLYBY.get();
                EngineRoar.once(minecraft, middle, flyby, flyby, MOST_VOLUME, false, EngineRoar.ABOARD_SHARE);
            }
            lastMiddle = middleInWorld;
            lastDistance = distance;
        }
    }
}
