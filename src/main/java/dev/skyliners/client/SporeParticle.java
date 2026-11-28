package dev.skyliners.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

public final class SporeParticle extends TextureSheetParticle {
    private static final int LIFETIME_FROM = 20;
    private static final int LIFETIME_TO = 40;
    private static final float SIZE = 0.09F;
    private static final double DRAG = 0.9;

    private final float size;

    private SporeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        lifetime = LIFETIME_FROM + random.nextInt(LIFETIME_TO - LIFETIME_FROM);
        gravity = 0;
        hasPhysics = false;
        friction = (float) DRAG;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        size = SIZE * (0.5F + random.nextFloat() * 0.5F);
        quadSize = size;
        float blue = 0.85F + random.nextFloat() * 0.15F;
        setColor(0.6F + random.nextFloat() * 0.3F, blue, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        float left = 1 - (float) age / lifetime;
        quadSize = size * left * (0.75F + 0.25F * random.nextFloat());
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new SporeParticle(level, x, y, z, xd, yd, zd, sprites);
        }
    }
}
