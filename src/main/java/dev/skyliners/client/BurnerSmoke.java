package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;

public enum BurnerSmoke {
    PARTICLES,
    ALL,
    NONE;

    private static final int DECREASED_LEAVES_OUT = 3;

    public static boolean puffs(RandomSource random) {
        return switch (SkylinersClientConfig.BURNER_SMOKE.get()) {
            case PARTICLES -> byParticles(random);
            case ALL -> true;
            case NONE -> false;
        };
    }

    private static boolean byParticles(RandomSource random) {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> true;
            case DECREASED -> random.nextInt(DECREASED_LEAVES_OUT) != 0;
            case MINIMAL -> false;
        };
    }
}
