package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class OrreryBlockEntity extends BlockEntity {
    public static Supplier<Boolean> clientSkyNearest = () -> null;
    private static final double DEFAULT_DROP = 6;
    private static final double DEFAULT_REACH = 3;
    public static final double REACH_MOST = 6;
    public static final double REACH_LEAST = 1.5;
    public static final double EXTENT = 1.2;
    private static final double OCULUS_CLEAR = 0.5;
    private static final double LINING_CLEAR = 0.2;

    private double drop = DEFAULT_DROP;
    private double reach = DEFAULT_REACH;
    @Nullable
    private BlockPos autopilot;

    public OrreryBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ORRERY_ENTITY.get(), pos, state);
    }

    public void configure(double sunDrop, double outermost, @Nullable BlockPos controlHead) {
        drop = sunDrop;
        reach = outermost;
        autopilot = controlHead;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public static double nearAxis(int x, int z) {
        return Math.hypot(Math.max(0, Math.abs(x) - 0.5), Math.max(0, Math.abs(z) - 0.5));
    }

    public static double reachIn(double oculus, double room) {
        return Math.min(REACH_MOST, Math.min(oculus - OCULUS_CLEAR, (room - LINING_CLEAR) / EXTENT));
    }

    public double drop() {
        return drop;
    }

    public double reach() {
        return reach;
    }

    @Nullable
    public BlockPos autopilot() {
        return autopilot;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("Drop", drop);
        tag.putDouble("Reach", reach);
        if (autopilot != null) {
            tag.put("Autopilot", NbtUtils.writeBlockPos(autopilot));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        drop = tag.contains("Drop") ? tag.getDouble("Drop") : DEFAULT_DROP;
        reach = tag.contains("Reach") ? tag.getDouble("Reach") : DEFAULT_REACH;
        autopilot = NbtUtils.readBlockPos(tag, "Autopilot").orElse(null);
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
