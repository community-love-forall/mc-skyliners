package dev.skyliners.client;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.RocketFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class RocketExhaust {
    private static final int PUFFS = 48;
    private static final int LEAST_PUFFS = 12;
    private static final double ACROSS = 0.55;
    private static final double SPEED = 0.85;
    private static final double SPEED_SPREAD = 0.2;
    private static final double SIDEWAYS = 0.12;
    private static final double BOOST_PUFFS = 1.5;
    private static final int CORE_FLAMES = 8;
    private static final double CORE_ACROSS = 0.25;
    private static final double CORE_SPEED = 1.2;

    private RocketExhaust() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused() || !SkylinersConfig.ROCKET_PLUMES.get()) {
            return;
        }
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(level)) {
            if (autopilot.craft() == Craft.ROCKET && autopilot.built() && RocketFlight.thrustOf(autopilot) > 0) {
                plume(level, autopilot);
            }
        }
    }

    private static void plume(ClientLevel level, AutopilotBlockEntity rocket) {
        BoundingBox frame = rocket.frame();
        if (frame == null) {
            return;
        }
        Vec3 footAmongBlocks = RocketRoar.exhaust(rocket);
        Vec3 foot = SableClient.toWorld(level, footAmongBlocks);
        Vec3 back = foot.subtract(SableClient.toWorld(level, footAmongBlocks.add(0, 1, 0)));
        Vec3 right = SableClient.toWorld(level, footAmongBlocks.add(1, 0, 0)).subtract(foot);
        Vec3 ahead = SableClient.toWorld(level, footAmongBlocks.add(0, 0, 1)).subtract(foot);
        double scale = RocketSilhouette.scaleOf(rocket.getBlockPos().getY() - frame.minY());
        double across = RocketSilhouette.body(RocketSilhouette.height() / 2) * scale * ACROSS;
        boolean boosting = RocketFlight.controlsOf(rocket).boosting(level.getGameTime());
        int puffs = (int) Math.round(Math.max(LEAST_PUFFS, PUFFS * Mth.clamp(RocketFlight.thrustOf(rocket), 0, 1)) * (boosting ? BOOST_PUFFS : 1));
        RandomSource random = level.getRandom();
        if (boosting) {
            core(level, foot, back.scale(SPEED * scale * CORE_SPEED), right, ahead, across * CORE_ACROSS);
        }
        for (int puff = 0; puff < puffs; puff++) {
            double way = random.nextDouble() * Mth.TWO_PI;
            Vec3 side = right.scale(Math.cos(way)).add(ahead.scale(Math.sin(way)));
            Vec3 at = foot.add(side.scale(across * Math.sqrt(random.nextDouble())));
            double speed = SPEED * scale * (1 + SPEED_SPREAD * (2 * random.nextDouble() - 1));
            Vec3 going = back.scale(speed).add(side.scale(SPEED * scale * SIDEWAYS * random.nextDouble()));
            level.addAlwaysVisibleParticle(SkylinersRegistry.ROCKET_EXHAUST.get(), true, at.x, at.y, at.z, going.x, going.y, going.z);
        }
    }

    private static void core(ClientLevel level, Vec3 foot, Vec3 going, Vec3 right, Vec3 ahead, double across) {
        RandomSource random = level.getRandom();
        for (int flame = 0; flame < CORE_FLAMES; flame++) {
            double way = random.nextDouble() * Mth.TWO_PI;
            Vec3 at = foot.add(right.scale(Math.cos(way)).add(ahead.scale(Math.sin(way))).scale(across * random.nextDouble()));
            level.addAlwaysVisibleParticle(ParticleTypes.SOUL_FIRE_FLAME, true, at.x, at.y, at.z, going.x, going.y, going.z);
        }
    }
}
