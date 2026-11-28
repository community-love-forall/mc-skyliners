package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BannerCleatBlockEntity extends BlockEntity {
    private static final Loaded<BannerCleatBlockEntity> LOADED = new Loaded<>(BannerCleatBlockEntity.class, true);

    public BannerCleatBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BANNER_CLEAT_ENTITY.get(), pos, state);
    }

    public static List<BannerCleatBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public boolean streaming() {
        return getBlockState().getValue(BannerCleatBlock.STREAMING);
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
