package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.RocketDustRing;
import dev.skyliners.autopilot.RocketPlume;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

public final class RocketPlumeParticles {
    private static final int PUFFS = 14;
    private static final int LINGERING = 3;
    private static final double SLOWEST_ROLL = 0.25;
    private static final double FASTEST_ROLL = 0.85;
    private static final double RISE = 0.06;
    private static final int FLAME_SPOTS = 6;
    private static final int FLAMES_A_SPOT = 4;
    private static final int SPARKS = 2;
    private static final double FLAME_SPREAD = 0.6;
    private static final int RING_PUFFS = 40;
    private static final double DUST_HIGH = 3.5;
    private static final double LIFT = 0.06;
    private static final double TOSS = 0.22;

    private RocketPlumeParticles() {
    }

    public static void show(RocketPlume plume) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null && plume.falling()) {
            flames(level, plume);
        } else if (level != null) {
            clouds(level, plume);
        }
    }

    public static void ring(RocketDustRing ring) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int puff = 0; puff < RING_PUFFS; puff++) {
            double way = (puff + random.nextDouble()) * Mth.TWO_PI / RING_PUFFS;
            double x = ring.x() + Math.cos(way) * ring.front();
            double z = ring.z() + Math.sin(way) * ring.front();
            double y = dustFloor(level, ring, x, z) + random.nextDouble() * DUST_HIGH;
            double rise = puff % 3 == 0 ? TOSS : LIFT * (1 + random.nextDouble());
            level.addParticle(SkylinersRegistry.ROCKET_DUST.get(), true, x, y, z, Math.cos(way) * ring.speed(), rise, Math.sin(way) * ring.speed());
        }
    }

    private static double dustFloor(ClientLevel level, RocketDustRing ring, double x, double z) {
        double top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return top - ring.y() > RocketDustRing.HIGHEST_GROUND ? ring.y() : top;
    }

    private static void clouds(ClientLevel level, RocketPlume plume) {
        RandomSource random = level.getRandom();
        for (int puff = 0; puff < PUFFS; puff++) {
            double way = random.nextDouble() * Mth.TWO_PI;
            double speed = Mth.lerp(random.nextDouble(), SLOWEST_ROLL, FASTEST_ROLL);
            double outX = Math.cos(way);
            double outZ = Math.sin(way);
            double from = plume.round() * random.nextDouble();
            ParticleOptions kind = puff < LINGERING ? ParticleTypes.CAMPFIRE_COSY_SMOKE : SkylinersRegistry.ROCKET_CLOUD.get();
            level.addParticle(kind, true, plume.x() + outX * from, plume.y(), plume.z() + outZ * from, outX * speed,
                RISE * (1 + random.nextDouble()), outZ * speed);
        }
    }

    private static void flames(ClientLevel level, RocketPlume plume) {
        RandomSource random = level.getRandom();
        for (int spot = 0; spot < FLAME_SPOTS + SPARKS; spot++) {
            double way = random.nextDouble() * Mth.TWO_PI;
            double x = plume.x() + Math.cos(way) * plume.round();
            double z = plume.z() + Math.sin(way) * plume.round();
            boolean spark = spot >= FLAME_SPOTS;
            for (int i = 0; i < (spark ? 1 : FLAMES_A_SPOT); i++) {
                level.addParticle(spark ? ParticleTypes.LAVA : ParticleTypes.FLAME, true, x + random.nextGaussian() * FLAME_SPREAD,
                    plume.y() + random.nextGaussian() * FLAME_SPREAD / 4, z + random.nextGaussian() * FLAME_SPREAD, 0, 0, 0);
            }
        }
    }
}
