package dev.skyliners.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;

public final class BlastPuffParticle extends TextureSheetParticle {
    private static final int LEAST_LIGHT = 7;
    private static final double BOX_MARGIN = 1.5;
    private static final float SPIN = 0.006F;
    private static final float FIRE_GLOWS = 0.8F;
    private static final float EMBER_GLOWS = 0.7F;
    private static final float EXHAUST_GLOWS = 0.45F;
    private static final float FIREBALL_GLOWS = 0.7F;
    private static final float TRAIL_GLOWS = 0.08F;
    private static final float DECREASED_SHARE = 0.5F;

    public enum Kind {
        SMOKE,
        FIRE,
        WAVE,
        EMBER,
        EXHAUST,
        CLOUD,
        FOG,
        TRAIL,
        FLAME,
        FIREBALL,
        SOOT
    }

    private record Look(int lifetime, int lifetimeMore, float size, float sizeMore, float growth, float opacity, float fadeIn, float fadeOut,
                        float dragAcross, float dragUp, float fall, float shade) {
        static Look of(Kind kind, RandomSource random) {
            return switch (kind) {
                case SMOKE -> new Look(240, 160, 2.6F, 2.0F, 0.8F, 0.82F, 0.08F, 0.55F, 0.985F, 0.996F, 0, 0.30F + random.nextFloat() * 0.32F);
                case FIRE -> new Look(120, 60, 2.2F, 1.8F, 0.9F, 0.95F, 0.06F, 0.60F, 0.985F, 0.996F, 0, 0);
                case WAVE -> new Look(40, 20, 3.0F, 2.0F, 1.2F, 0.88F, 0.10F, 0.45F, 0.965F, 0.97F, 0, 0.66F + random.nextFloat() * 0.18F);
                case EMBER -> new Look(60, 60, 0.5F, 0.6F, 0.4F, 0.9F, 0.05F, 0.45F, 0.98F, 0.98F, 0.012F, random.nextFloat());
                case EXHAUST -> new Look(18, 12, 1.5F, 1.0F, 2.4F, 0.95F, 0.03F, 0.5F, 0.95F, 0.95F, 0, 0);
                case CLOUD -> new Look(110, 90, 2.8F, 2.4F, 1.5F, 0.86F, 0.06F, 0.55F, 0.955F, 0.975F, 0, 0.80F + random.nextFloat() * 0.18F);
                case FOG -> new Look(360, 80, 3.2F, 1.4F, 0.9F, 0.34F, 0.05F, 0.5F, 0.985F, 0.992F, 0, 0.78F + random.nextFloat() * 0.12F);
                case TRAIL -> new Look(50, 30, 0.3F, 0.2F, 3.5F, 0.72F, 0.01F, 0.4F, 0.92F, 0.92F, -0.002F, 0.78F + random.nextFloat() * 0.15F);
                case FLAME -> new Look(3, 3, 0.25F, 0.15F, 0.8F, 0.95F, 0.01F, 0.3F, 0.8F, 0.8F, 0, 0);
                case FIREBALL -> new Look(12, 10, 0.8F, 0.8F, 1.6F, 0.95F, 0.02F, 0.5F, 0.82F, 0.84F, -0.01F, 0);
                case SOOT -> new Look(70, 50, 0.9F, 0.8F, 1.8F, 0.8F, 0.06F, 0.5F, 0.88F, 0.9F, -0.004F, 0.18F + random.nextFloat() * 0.2F);
            };
        }
    }

    private final Kind kind;
    private final Look look;
    private final float size;
    private final float spin;
    private AABB box;

    private BlastPuffParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        pickSprite(sprites);
        this.kind = kind;
        look = Look.of(kind, random);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = kind == Kind.FOG;
        gravity = 0;
        lifetime = look.lifetime() + random.nextInt(look.lifetimeMore());
        size = look.size() + random.nextFloat() * look.sizeMore();
        spin = (random.nextFloat() - 0.5F) * 2 * SPIN;
        roll = random.nextFloat() * Mth.TWO_PI;
        oRoll = roll;
        appear(0);
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        move(xd, yd, zd);
        xd *= look.dragAcross();
        zd *= look.dragAcross();
        yd = yd * look.dragUp() - look.fall();
        roll += spin;
        appear((float) age / lifetime);
    }

    private void appear(float t) {
        quadSize = size * (1 + look.growth() * t);
        double reach = quadSize * BOX_MARGIN;
        box = new AABB(x - reach, y - reach, z - reach, x + reach, y + reach, z + reach);
        float fadeIn = Mth.clamp(t / look.fadeIn(), 0, 1);
        float fadeOut = Mth.clamp((1 - t) / (1 - look.fadeOut()), 0, 1);
        alpha = look.opacity() * fadeIn * fadeOut;
        switch (kind) {
            case FIRE, FIREBALL -> fire(t);
            case FLAME -> flame(t);
            case TRAIL -> trail(t);
            case SMOKE, SOOT -> {
                float shade = look.shade() * (0.78F + 0.22F * t);
                setColor(shade, shade, Math.min(1, shade * 1.04F));
            }
            case WAVE -> setColor(look.shade(), look.shade() * 0.96F, look.shade() * 0.90F);
            case EMBER -> {
                float heat = 1 - t;
                setColor(0.55F + 0.45F * heat, (0.18F + 0.35F * look.shade()) * heat, 0.04F * heat);
            }
            case EXHAUST -> exhaust(t);
            case CLOUD, FOG -> setColor(look.shade(), look.shade(), Math.min(1, look.shade() * 1.03F));
        }
    }

    private void fire(float t) {
        if (t < 0.12F) {
            float k = 1 - t / 0.12F;
            setColor(1, Mth.lerp(k, 0.45F, 0.88F), Mth.lerp(k, 0.08F, 0.50F));
        } else if (t < 0.8F) {
            float k = (t - 0.12F) / 0.68F;
            setColor(Mth.lerp(k, 1, 0.62F), Mth.lerp(k, 0.45F, 0.10F), Mth.lerp(k, 0.08F, 0.06F));
        } else {
            float k = (t - 0.8F) / 0.2F;
            setColor(Mth.lerp(k, 0.62F, 0.20F), Mth.lerp(k, 0.10F, 0.18F), Mth.lerp(k, 0.06F, 0.18F));
        }
    }

    private void exhaust(float t) {
        if (t < 0.3F) {
            float k = t / 0.3F;
            setColor(1, Mth.lerp(k, 0.95F, 0.55F), Mth.lerp(k, 0.75F, 0.12F));
        } else {
            float k = Math.min(1, (t - 0.3F) / 0.5F);
            setColor(Mth.lerp(k, 1, 0.72F), Mth.lerp(k, 0.55F, 0.70F), Mth.lerp(k, 0.12F, 0.68F));
        }
    }

    private void flame(float t) {
        setColor(1, Mth.lerp(t, 0.95F, 0.45F), Mth.lerp(t, 0.75F, 0.08F));
    }

    private void trail(float t) {
        float k = Mth.clamp(t / TRAIL_GLOWS, 0, 1);
        float shade = look.shade();
        setColor(Mth.lerp(k, 1, shade), Mth.lerp(k, 0.72F, shade), Mth.lerp(k, 0.4F, Math.min(1, shade * 1.03F)));
    }

    @Override
    protected int getLightColor(float partialTick) {
        if (burning()) {
            return LightTexture.FULL_BRIGHT;
        }
        int light = super.getLightColor(partialTick);
        int block = Math.max(LightTexture.block(light), LEAST_LIGHT);
        return LightTexture.pack(block, LightTexture.sky(light));
    }

    private boolean burning() {
        return switch (kind) {
            case FIRE -> age < lifetime * FIRE_GLOWS;
            case EMBER -> age < lifetime * EMBER_GLOWS;
            case EXHAUST -> age < lifetime * EXHAUST_GLOWS;
            case FIREBALL -> age < lifetime * FIREBALL_GLOWS;
            case TRAIL -> age < lifetime * TRAIL_GLOWS;
            case FLAME -> true;
            default -> false;
        };
    }

    @Override
    public AABB getRenderBoundingBox(float partialTicks) {
        return box;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, Kind kind) implements ParticleProvider<SimpleParticleType> {
        @Nullable
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            ParticleStatus setting = Minecraft.getInstance().options.particles().get();
            boolean dropped = setting == ParticleStatus.MINIMAL || setting == ParticleStatus.DECREASED && level.random.nextFloat() >= DECREASED_SHARE;
            return dropped ? null : new BlastPuffParticle(level, x, y, z, xd, yd, zd, sprites, kind);
        }
    }
}
