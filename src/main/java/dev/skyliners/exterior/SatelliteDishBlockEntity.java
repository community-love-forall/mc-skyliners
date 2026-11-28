package dev.skyliners.exterior;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Loaded;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SatelliteDishBlockEntity extends BlockEntity {
    public static final int REACH_BLOCKS = 2;
    private static final Loaded<SatelliteDishBlockEntity> LOADED = new Loaded<>(SatelliteDishBlockEntity.class, true);

    public SatelliteDishBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SATELLITE_DISH_ENTITY.get(), pos, state);
    }

    public static boolean reaches(Level level, BlockPos low, BlockPos high) {
        return LOADED.anyNear(level, low, high, REACH_BLOCKS);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }
}
