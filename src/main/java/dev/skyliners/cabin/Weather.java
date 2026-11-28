package dev.skyliners.cabin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.Vec3;

enum Weather {
    CLEAR(1, 1, 1),
    RAIN(Turbulence.RAIN_ONSET, Turbulence.RAIN_STRENGTH, Turbulence.RAIN_LENGTH),
    STORM(Turbulence.STORM_ONSET, Turbulence.STORM_STRENGTH, Turbulence.STORM_LENGTH);

    final double onset;
    final float strength;
    final double length;

    Weather(double onset, float strength, double length) {
        this.onset = onset;
        this.strength = strength;
        this.length = length;
    }

    static Weather at(ServerLevel level, Vec3 point) {
        BlockPos at = BlockPos.containing(point);
        if (!level.isRaining() || level.getBiome(at).value().getPrecipitationAt(at) == Biome.Precipitation.NONE) {
            return CLEAR;
        }
        return level.isThundering() ? STORM : RAIN;
    }
}
