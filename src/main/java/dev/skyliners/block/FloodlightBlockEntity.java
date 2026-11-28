package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FloodlightBlockEntity extends BlockEntity {
    private static final Loaded<FloodlightBlockEntity> LOADED = new Loaded<>(FloodlightBlockEntity.class, true);
    private static final int LOOK_TICKS = 40;
    private static final float COMING_ON = 0.8F;
    private static final float TILT = (float) Math.toRadians(25);

    public FloodlightBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FLOODLIGHT_ENTITY.get(), pos, state);
    }

    public static List<FloodlightBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public boolean lit() {
        return getBlockState().getValue(FloodlightBlock.LIT);
    }

    public Vec3 aim() {
        Vec3 ahead = Vec3.atLowerCornerOf(getBlockState().getValue(FloodlightBlock.FACING).getNormal());
        return ahead.scale(Mth.sin(TILT)).add(0, -Mth.cos(TILT), 0);
    }

    void serverTick(ServerLevel level) {
        if (level.getGameTime() % LOOK_TICKS != 0 || lit()) {
            return;
        }
        level.setBlock(worldPosition, getBlockState().setValue(FloodlightBlock.LIT, true), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SkylinersRegistry.SEARCHLIGHT_ON.get(), SoundSource.BLOCKS, COMING_ON, 1.0F);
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
