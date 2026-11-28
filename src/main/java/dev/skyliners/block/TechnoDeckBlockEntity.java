package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TechnoDeckBlockEntity extends BlockEntity {
    private static final Loaded<TechnoDeckBlockEntity> LOADED = new Loaded<>(TechnoDeckBlockEntity.class, true);

    @Nullable
    private BlockPos from;
    @Nullable
    private BlockPos to;
    private long scratchedAt = Long.MIN_VALUE;

    public TechnoDeckBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.TECHNO_DECK_ENTITY.get(), pos, state);
    }

    public static List<TechnoDeckBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void room(BlockPos from, BlockPos to) {
        this.from = from;
        this.to = to;
        setChanged();
    }

    @Nullable
    public BlockPos roomFrom() {
        return from == null || to == null ? null : BlockPos.min(from, to);
    }

    @Nullable
    public BlockPos roomTo() {
        return from == null || to == null ? null : BlockPos.max(from, to);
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

    public long scratchedAt() {
        return scratchedAt;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != TechnoDeckBlock.SCRATCHED || level == null) {
            return super.triggerEvent(id, param);
        }
        scratchedAt = level.getGameTime();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (from != null && to != null) {
            tag.put("From", NbtUtils.writeBlockPos(from));
            tag.put("To", NbtUtils.writeBlockPos(to));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        from = NbtUtils.readBlockPos(tag, "From").orElse(null);
        to = NbtUtils.readBlockPos(tag, "To").orElse(null);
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
