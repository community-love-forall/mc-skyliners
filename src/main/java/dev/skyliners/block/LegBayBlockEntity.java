package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;

public class LegBayBlockEntity extends RetractableLegBlockEntity {
    public static final int RAISE_TICKS = 120;
    public static final int LOWER_TICKS = 100;
    private static final float HYDRAULICS_VOLUME = 2.0F;
    private static final int FOOT_BELOW = 0;
    private static final float PITCH_SPREAD = 0.06F;
    private static final int PITCHES = 5;
    public static final int MOST_REACH = 4;

    public LegBayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LEG_BAY_ENTITY.get(), pos, state);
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
        return raising ? SkylinersRegistry.FREIGHTER_LEGS_UP.get() : SkylinersRegistry.FREIGHTER_LEGS_DOWN.get();
    }

    @Override
    protected float volume() {
        return HYDRAULICS_VOLUME;
    }

    @Override
    protected int reachBelow() {
        return FOOT_BELOW;
    }

    @Override
    protected int mostReach() {
        return MOST_REACH;
    }

    @Override
    protected BlockState extension() {
        return SkylinersRegistry.LANDING_GEAR.get().defaultBlockState();
    }

    @Override
    protected float pitch() {
        int step = Math.floorMod(worldPosition.hashCode(), PITCHES) - PITCHES / 2;
        return 1 + PITCH_SPREAD * step / (PITCHES / 2);
    }
}
