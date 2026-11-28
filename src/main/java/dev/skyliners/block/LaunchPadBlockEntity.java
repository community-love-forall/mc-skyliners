package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LaunchPadBlockEntity extends BlockEntity {
    private static final Loaded<LaunchPadBlockEntity> LOADED = new Loaded<>(LaunchPadBlockEntity.class, true);
    private static final int ROWS_UNDER = 7;
    private static final int ROWS_OVER = 3;

    private int half;
    private Direction along = Direction.SOUTH;

    public LaunchPadBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LAUNCH_PAD_HUB_ENTITY.get(), pos, state);
    }

    @Nullable
    public static LaunchPadBlockEntity under(Level level, BlockPos at) {
        LaunchPadBlockEntity nearest = null;
        double closest = Double.MAX_VALUE;
        for (LaunchPadBlockEntity pad : LOADED.in(level)) {
            double away = pad.getBlockPos().distSqr(at);
            if (pad.covers(at) && away < closest) {
                nearest = pad;
                closest = away;
            }
        }
        return nearest;
    }

    private boolean covers(BlockPos at) {
        BlockPos from = at.subtract(worldPosition);
        return Math.abs(from.getX()) <= half && Math.abs(from.getZ()) <= half && from.getY() >= -ROWS_UNDER && from.getY() <= ROWS_OVER;
    }

    public void laid(int half, Direction along) {
        this.half = half;
        this.along = along;
    }

    public Direction along() {
        return along;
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Half", half);
        tag.putString("Along", along.getName());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        half = tag.getInt("Half");
        Direction named = Direction.byName(tag.getString("Along"));
        along = named != null && named.getAxis().isHorizontal() ? named : Direction.SOUTH;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
