package dev.skyliners.client;

import dev.skyliners.entity.ShipParticles;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3d;

public final class CarriedParticles {
    private static final int MOST = 512;
    private static final double TICKS_A_SECOND = 20;
    private static final List<Carried> CARRIED = new ArrayList<>();

    private record Carried(Particle particle, Entity source) {
    }

    private CarriedParticles() {
    }

    public static void spawn(Entity source, ParticleOptions options, Vec3 at, Vec3 speed) {
        boolean allShown = Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL;
        if (!allShown || CARRIED.size() >= MOST || SableClient.ride(source) == null) {
            ShipParticles.plain(source, options, at, speed);
            return;
        }
        Particle particle = Minecraft.getInstance().particleEngine.createParticle(options, at.x, at.y, at.z, speed.x, speed.y, speed.z);
        if (particle != null) {
            CARRIED.add(new Carried(particle, source));
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        CARRIED.removeIf(carried -> !carried.particle().isAlive() || carried.source().isRemoved());
        Map<Entity, Vec3> steps = new IdentityHashMap<>();
        for (Carried carried : CARRIED) {
            Vec3 step = steps.computeIfAbsent(carried.source(), CarriedParticles::step);
            carried.particle().move(step.x, step.y, step.z);
        }
    }

    private static Vec3 step(Entity source) {
        SableClient.Ride ride = SableClient.ride(source);
        if (ride == null) {
            return Vec3.ZERO;
        }
        Vector3d velocity = ride.velocity();
        return new Vec3(velocity.x, velocity.y, velocity.z).scale(1 / TICKS_A_SECOND);
    }
}
