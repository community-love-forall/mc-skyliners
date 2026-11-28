package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SearchlightBlockEntity extends BlockEntity {
    private static final Loaded<SearchlightBlockEntity> LOADED = new Loaded<>(SearchlightBlockEntity.class, true);
    private static final double LEAST_DOWN = 0.15;
    private static final double TELL_SWING = 0.02;
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    private Vec3 aim = DOWN;
    private Vec3 told = DOWN;

    public SearchlightBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SEARCHLIGHT_ENTITY.get(), pos, state);
    }

    public static List<SearchlightBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public Vec3 aim() {
        return aim;
    }

    public boolean lit() {
        return getBlockState().getValue(SearchlightBlock.LIT);
    }

    public void point(Vec3 way) {
        Vec3 level = new Vec3(way.x, Math.min(way.y, -LEAST_DOWN), way.z);
        aim = level.lengthSqr() < 1.0E-6 ? DOWN : level.normalize();
        setChanged();
        if (aim.distanceTo(told) >= TELL_SWING) {
            told = aim;
            tell();
        }
    }

    public void light(boolean on) {
        if (level != null && lit() != on) {
            level.setBlock(worldPosition, getBlockState().setValue(SearchlightBlock.LIT, on), Block.UPDATE_ALL);
            told = aim;
            tell();
        }
    }

    private void tell() {
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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
        tag.putDouble("AimX", aim.x);
        tag.putDouble("AimY", aim.y);
        tag.putDouble("AimZ", aim.z);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Vec3 read = new Vec3(tag.getDouble("AimX"), tag.getDouble("AimY"), tag.getDouble("AimZ"));
        aim = read.lengthSqr() < 1.0E-6 ? DOWN : read.normalize();
        told = aim;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
