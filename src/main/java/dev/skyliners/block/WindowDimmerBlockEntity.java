package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class WindowDimmerBlockEntity extends BlockEntity {
    public static final int UNSET = -1;
    private static final int HAND_REACH = 16;
    private static final int HAND_ROWS = 4;

    @Nullable
    private BlockPos from;
    @Nullable
    private BlockPos to;
    private int windows = UNSET;

    public WindowDimmerBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.WINDOW_DIMMER_ENTITY.get(), pos, state);
    }

    public void story(BlockPos from, BlockPos to, int windows) {
        this.from = from;
        this.to = to;
        this.windows = windows;
        setChanged();
    }

    public int windows() {
        return windows;
    }

    public BoundingBox box() {
        if (from == null || to == null) {
            return new BoundingBox(worldPosition.getX() - HAND_REACH, worldPosition.getY() - HAND_ROWS, worldPosition.getZ() - HAND_REACH,
                worldPosition.getX() + HAND_REACH, worldPosition.getY() + HAND_ROWS, worldPosition.getZ() + HAND_REACH);
        }
        return BoundingBox.fromCorners(worldPosition.offset(from), worldPosition.offset(to));
    }

    void dim(int dim) {
        if (level == null || level.isClientSide) {
            return;
        }
        windows = dim;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        OvalWindowPieceBlock.dimWithin(level, box(), dim);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (from != null && to != null) {
            tag.put("From", NbtUtils.writeBlockPos(from));
            tag.put("To", NbtUtils.writeBlockPos(to));
            Turning.save(tag, getBlockState());
        }
        tag.putInt("Windows", windows);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        from = Turning.turn(NbtUtils.readBlockPos(tag, "From").orElse(null), turn);
        to = Turning.turn(NbtUtils.readBlockPos(tag, "To").orElse(null), turn);
        int saved = tag.contains("Windows", Tag.TAG_INT) ? tag.getInt("Windows") : UNSET;
        windows = saved >= 0 && saved <= OvalWindowPieceBlock.DARKEST ? saved : UNSET;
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
