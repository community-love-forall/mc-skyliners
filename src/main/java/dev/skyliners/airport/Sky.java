package dev.skyliners.airport;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

public enum Sky {
    CLEAR(10_000), RAIN(4_000), SNOW(1_500), THUNDER(1_200);

    private final int visibility;

    Sky(int visibility) {
        this.visibility = visibility;
    }

    public int visibility() {
        return visibility;
    }

    public Component title() {
        return Component.translatable("weather.skyliners." + name().toLowerCase(Locale.ROOT));
    }

    public static Sky at(Level level, BlockPos pos) {
        if (!level.isRaining()) {
            return CLEAR;
        }
        Biome.Precipitation falling = level.getBiome(pos).value().getPrecipitationAt(pos);
        if (falling == Biome.Precipitation.NONE) {
            return CLEAR;
        }
        if (level.isThundering()) {
            return THUNDER;
        }
        return falling == Biome.Precipitation.SNOW ? SNOW : RAIN;
    }

    @Nullable
    public static Sky named(String saved) {
        for (Sky sky : values()) {
            if (sky.name().equals(saved)) {
                return sky;
            }
        }
        return null;
    }
}
