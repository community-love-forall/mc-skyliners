package dev.skyliners.impact;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ShipHits {
    private static final double REFERENCE_MASS = 2500;
    private static final double LIGHTEST_SHARE = 2;
    private static final double HEAVIEST_SHARE = 0.5;
    private static final double MOST_GATHERED = 1.2;
    private static final double LET_UP = 0.01;
    private static final double JOLT_FULL_WITHIN = 4;
    private static final double JOLT_FADES_OVER = 40;
    private static final float JOLT_LEAST_SHARE = 0.3F;
    private static final double JOLT_OUTSIDE_REACH = 16;
    private static final float JOLT_OUTSIDE_SHARE = 0.4F;
    private static final double SEEN = 96;
    private static final double SPREAD = 0.25;
    private static final double SPARK_SPEED = 0.2;
    private static final double SMOKE_SPEED = 0.02;
    private static final double SENT_PER_VOLUME = 16;
    private static final float PITCH_WANDER = 0.08F;
    private static final Map<UUID, Gathered> GATHERED = new HashMap<>();

    public enum Shot {
        BOLT(0.3, 3, 0.2F, SkylinersRegistry.IMPACT_BOLT, 64, 1, ParticleTypes.ELECTRIC_SPARK, 10, ParticleTypes.SMOKE, 6),
        ROCKET(1.2, 8, 0.7F, SkylinersRegistry.IMPACT_ROCKET, 128, 1.05F, ParticleTypes.LAVA, 12, ParticleTypes.LARGE_SMOKE, 14),
        CROSSBOW_BOLT(0.15, 1.5, 0.12F, SkylinersRegistry.IMPACT_BOLT, 40, 1.15F, ParticleTypes.ELECTRIC_SPARK, 5, ParticleTypes.SMOKE, 3);

        private final double speed;
        private final double turn;
        private final float jolt;
        private final Supplier<SoundEvent> sound;
        private final double heard;
        private final float pitch;
        private final ParticleOptions spark;
        private final int sparks;
        private final ParticleOptions smoke;
        private final int puffs;

        Shot(double speed, double turn, float jolt, Supplier<SoundEvent> sound, double heard, float pitch, ParticleOptions spark, int sparks,
            ParticleOptions smoke, int puffs) {
            this.speed = speed;
            this.turn = turn;
            this.jolt = jolt;
            this.sound = sound;
            this.heard = heard;
            this.pitch = pitch;
            this.spark = spark;
            this.sparks = sparks;
            this.smoke = smoke;
            this.puffs = puffs;
        }
    }

    private ShipHits() {
    }

    public static boolean struck(ServerLevel level, BlockPos block, Vec3 at, Vec3 way, Shot shot, @Nullable UUID firedFrom) {
        UUID ship = SkylinersConfig.FREIGHTER_SHIP_HITS.get() ? SableFlight.bodyAt(level, block) : null;
        double mass = ship == null ? Double.NaN : SableFlight.massOf(level, ship);
        if (ship == null || ship.equals(firedFrom) || !(mass > 0) || way.lengthSqr() < Mth.EPSILON) {
            return false;
        }
        Vec3 inWorld = SableFlight.toWorld(level, at);
        double share = Mth.clamp(Math.sqrt(REFERENCE_MASS / mass), HEAVIEST_SHARE, LIGHTEST_SHARE);
        double taken = gather(ship, level.getGameTime(), shot.speed) / shot.speed;
        if (taken > 0) {
            SableFlight.strike(level, block, inWorld, way.normalize().scale(shot.speed * share * taken), Math.toRadians(shot.turn * share * taken));
        }
        Vec3 onHer = SableFlight.toPlot(level, block, inWorld, false);
        ring(level, onHer, inWorld, shot);
        jolt(level, ship, inWorld, shot);
        return true;
    }

    private static double gather(UUID ship, long now, double speed) {
        GATHERED.values().removeIf(gathered -> gathered.left(now) <= 0);
        Gathered before = GATHERED.get(ship);
        double gathered = before == null ? 0 : before.left(now);
        double given = Math.min(speed, Math.max(0, MOST_GATHERED - gathered));
        GATHERED.put(ship, new Gathered(gathered + given, now));
        return given;
    }

    private static void ring(ServerLevel level, Vec3 at, Vec3 inWorld, Shot shot) {
        float pitch = shot.pitch * (1 + (level.getRandom().nextFloat() * 2 - 1) * PITCH_WANDER);
        level.playSound(null, at.x, at.y, at.z, shot.sound.get(), SoundSource.BLOCKS, (float) (shot.heard / SENT_PER_VOLUME), pitch);
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(inWorld) <= SEEN) {
                level.sendParticles(player, shot.spark, true, at.x, at.y, at.z, shot.sparks, SPREAD, SPREAD, SPREAD, SPARK_SPEED);
                level.sendParticles(player, shot.smoke, true, at.x, at.y, at.z, shot.puffs, SPREAD, SPREAD, SPREAD, SMOKE_SPEED);
            }
        }
    }

    private static void jolt(ServerLevel level, UUID ship, Vec3 at, Shot shot) {
        for (ServerPlayer player : level.players()) {
            double away = player.getEyePosition().distanceTo(at);
            float strength = ship.equals(SableFlight.ridden(player)) ? aboard(away) : outside(away);
            if (strength > 0) {
                PacketDistributor.sendToPlayer(player, new ImpactJolt(shot.jolt * strength));
            }
        }
    }

    private static float aboard(double away) {
        double fade = Mth.clamp((away - JOLT_FULL_WITHIN) / JOLT_FADES_OVER, 0, 1);
        return (float) Mth.lerp(fade, 1, JOLT_LEAST_SHARE);
    }

    private static float outside(double away) {
        return away >= JOLT_OUTSIDE_REACH ? 0 : JOLT_OUTSIDE_SHARE * (float) (1 - away / JOLT_OUTSIDE_REACH);
    }

    private record Gathered(double speed, long at) {
        double left(long now) {
            return now < at ? 0 : speed - (now - at) * LET_UP;
        }
    }
}
