package dev.skyliners.entity;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class ShipParticles {
    @FunctionalInterface
    public interface Spawner {
        void spawn(Entity source, ParticleOptions options, Vec3 at, Vec3 speed);
    }

    public static Spawner spawner = ShipParticles::plain;

    private ShipParticles() {
    }

    public static void give(Entity source, ParticleOptions options, Vec3 at, Vec3 speed) {
        spawner.spawn(source, options, at, speed);
    }

    public static void plain(Entity source, ParticleOptions options, Vec3 at, Vec3 speed) {
        source.level().addParticle(options, at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }
}
