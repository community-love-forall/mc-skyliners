package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.turret.CannonRocket;
import dev.skyliners.turret.RocketBlast;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class CannonRockets {
    private static final double TRAIL_EVERY = 0.5;
    private static final int TRAIL_MOST = 8;
    private static final double TRAIL_DRIFT = 0.02;
    private static final double SMOKE_CLEAR_OF_EYE = 4;
    private static final double NOZZLE_BACK = 0.45;
    private static final int FLAMES = 2;
    private static final double FLAME_SPEED = 0.15;
    private static final int LAUNCH_PUFFS = 10;
    private static final int LAUNCH_FLAMES = 3;
    private static final double LAUNCH_PUFF_SPEED = 0.12;
    private static final int FIREBALLS = 20;
    private static final double FIREBALL_SPEED = 0.55;
    private static final int SOOT = 12;
    private static final double SOOT_SPEED = 0.2;
    private static final int SPARKS = 10;
    private static final double JOLT_REACH = 24;
    private static final float JOLT = 1.2F;
    private static final int JOLT_TICKS = 12;
    private static final float ROAR_VOLUME = 2.0F;
    private static final float ROAR_SHIFT = 0.07F;
    private static final float ROAR_HIGHEST = 1.35F;
    private static final float ROAR_LOWEST = 0.7F;

    private CannonRockets() {
    }

    public static void tick(CannonRocket rocket) {
        ClientLevel level = (ClientLevel) rocket.level();
        Vec3 before = new Vec3(rocket.xo, rocket.yo, rocket.zo);
        Vec3 nose = rocket.nose(1);
        if (rocket.flown(0) <= 1) {
            leaving(level, before, nose);
            Minecraft.getInstance().getSoundManager().play(new Roar(rocket));
        }
        if (rocket.burning()) {
            trail(level, before.subtract(nose.scale(NOZZLE_BACK)), rocket.position().subtract(nose.scale(NOZZLE_BACK)), nose);
        }
    }

    private static void leaving(ClientLevel level, Vec3 tube, Vec3 nose) {
        RandomSource random = level.random;
        for (int puff = 0; puff < LAUNCH_PUFFS; puff++) {
            Vec3 out = nose.scale(-1).add(scattered(random, 0.6)).normalize().scale(LAUNCH_PUFF_SPEED * (0.5 + random.nextDouble()));
            if (puff < LAUNCH_FLAMES) {
                level.addAlwaysVisibleParticle(SkylinersRegistry.CANNON_ROCKET_FLAME.get(), tube.x, tube.y, tube.z, out.x, out.y, out.z);
            } else {
                smoke(level, tube, out);
            }
        }
    }

    private static void trail(ClientLevel level, Vec3 from, Vec3 to, Vec3 nose) {
        RandomSource random = level.random;
        int puffs = Math.min(TRAIL_MOST, (int) Math.ceil(from.distanceTo(to) / TRAIL_EVERY));
        for (int puff = 0; puff < puffs; puff++) {
            smoke(level, from.lerp(to, (puff + random.nextDouble()) / puffs), scattered(random, TRAIL_DRIFT));
        }
        for (int flame = 0; flame < FLAMES; flame++) {
            Vec3 back = nose.scale(-FLAME_SPEED).add(scattered(random, TRAIL_DRIFT));
            level.addAlwaysVisibleParticle(SkylinersRegistry.CANNON_ROCKET_FLAME.get(), to.x, to.y, to.z, back.x, back.y, back.z);
        }
    }

    public static void blast(RocketBlast blast) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 at = blast.at();
        level.addAlwaysVisibleParticle(ParticleTypes.FLASH, at.x, at.y, at.z, 0, 0, 0);
        burst(level, SkylinersRegistry.CANNON_ROCKET_FIREBALL.get(), at, FIREBALLS, FIREBALL_SPEED);
        burst(level, SkylinersRegistry.CANNON_ROCKET_SOOT.get(), at, SOOT, SOOT_SPEED);
        for (int spark = 0; spark < SPARKS; spark++) {
            level.addAlwaysVisibleParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0, 0, 0);
        }
        double away = minecraft.gameRenderer.getMainCamera().getPosition().distanceTo(at);
        if (away < JOLT_REACH) {
            CameraShake.jolt(JOLT * (float) (1 - away / JOLT_REACH), JOLT_TICKS);
        }
    }

    private static void smoke(ClientLevel level, Vec3 at, Vec3 drift) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (eye.distanceToSqr(at) < SMOKE_CLEAR_OF_EYE * SMOKE_CLEAR_OF_EYE) {
            return;
        }
        level.addAlwaysVisibleParticle(SkylinersRegistry.CANNON_ROCKET_TRAIL.get(), at.x, at.y, at.z, drift.x, drift.y, drift.z);
    }

    private static void burst(ClientLevel level, ParticleOptions puff, Vec3 at, int count, double fastest) {
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            Vec3 out = scattered(random, 1).normalize().scale(fastest * (0.4 + 0.6 * random.nextDouble()));
            level.addAlwaysVisibleParticle(puff, at.x, at.y, at.z, out.x, out.y, out.z);
        }
    }

    private static Vec3 scattered(RandomSource random, double most) {
        return new Vec3((random.nextDouble() * 2 - 1) * most, (random.nextDouble() * 2 - 1) * most, (random.nextDouble() * 2 - 1) * most);
    }

    private static final class Roar extends AbstractTickableSoundInstance {
        private final CannonRocket rocket;

        Roar(CannonRocket rocket) {
            super(SkylinersRegistry.CANNON_ROCKET_FLIGHT.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.rocket = rocket;
            looping = true;
            delay = 0;
            volume = ROAR_VOLUME;
            follow();
        }

        @Override
        public void tick() {
            if (rocket.isRemoved() || !rocket.burning()) {
                stop();
                return;
            }
            follow();
        }

        private void follow() {
            Vec3 at = rocket.position();
            x = at.x;
            y = at.y;
            z = at.z;
            Vec3 toEar = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(at);
            double coming = toEar.lengthSqr() < Mth.EPSILON ? 0 : rocket.getDeltaMovement().dot(toEar.normalize());
            pitch = Mth.clamp(1 + (float) coming * ROAR_SHIFT, ROAR_LOWEST, ROAR_HIGHEST);
        }
    }
}
