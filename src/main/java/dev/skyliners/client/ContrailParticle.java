package dev.skyliners.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class ContrailParticle extends TextureSheetParticle {
    private static final int LIFETIME = 300;
    private static final float START_SIZE = 0.8F;
    private static final float END_SIZE = 4.5F;
    private static final float OPACITY = 0.75F;
    private final double standsFor;

    ContrailParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, double standsFor) {
        super(level, x, y, z);
        pickSprite(sprites);
        this.standsFor = Math.max(1, standsFor);
        lifetime = LIFETIME - random.nextInt(LIFETIME / 4);
        hasPhysics = false;
        gravity = 0;
        xd = (random.nextDouble() - 0.5) * 0.004;
        yd = 0;
        zd = (random.nextDouble() - 0.5) * 0.004;
        quadSize = START_SIZE;
        alpha = opacity(0);
    }

    @Override
    public void tick() {
        super.tick();
        float age = (float) this.age / lifetime;
        quadSize = START_SIZE + (END_SIZE - START_SIZE) * (float) Math.sqrt(age / 2);
        alpha = opacity(age);
    }

    private float opacity(float age) {
        return (float) (1 - Math.pow(1 - OPACITY * (1 - age), standsFor));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new ContrailParticle(level, x, y, z, sprites, dx);
        }
    }
}
