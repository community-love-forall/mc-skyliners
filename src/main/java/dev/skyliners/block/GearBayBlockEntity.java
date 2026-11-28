package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;

public class GearBayBlockEntity extends RetractableLegBlockEntity {
    public static final int RAISE_TICKS = 160;
    public static final int LOWER_TICKS = 120;
    private static final float HYDRAULICS_VOLUME = 3.0F;
    private static final int TIRES_BELOW = 1;

    public GearBayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.GEAR_BAY_ENTITY.get(), pos, state);
    }

    @Override
    protected int raiseTicks() {
        return RAISE_TICKS;
    }

    @Override
    protected int lowerTicks() {
        return LOWER_TICKS;
    }

    @Override
    protected SoundEvent sound(boolean raising) {
        return raising ? SkylinersRegistry.GEAR_RETRACT.get() : SkylinersRegistry.GEAR_EXTEND.get();
    }

    @Override
    protected float volume() {
        return HYDRAULICS_VOLUME;
    }

    @Override
    protected int reachBelow() {
        return TIRES_BELOW;
    }
}
