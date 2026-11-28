package dev.skyliners.club;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Loaded;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BandstandBlockEntity extends BlockEntity {
    private static final Loaded<BandstandBlockEntity> LOADED = new Loaded<>(BandstandBlockEntity.class, true);

    public BandstandBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BANDSTAND_ENTITY.get(), pos, state);
    }

    public static List<BandstandBlockEntity> loaded(Level level) {
        return LOADED.in(level);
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
