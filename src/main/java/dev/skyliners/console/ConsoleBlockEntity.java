package dev.skyliners.console;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.Mount;
import dev.skyliners.block.MountedModule;
import dev.skyliners.block.Turning;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ConsoleBlockEntity extends BlockEntity {
    private static final long NEVER = Long.MIN_VALUE;

    @Nullable
    private ConsoleShape.Facet facet;
    @Nullable
    private BlockPos autopilot;
    private int toggles;
    private long touched = NEVER;
    @Nullable
    private VoxelShape deskShape;

    public ConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.CONSOLE_ENTITY.get(), pos, state);
    }

    public void arc(ConsoleShape.Facet slice, @Nullable BlockPos toAutopilot, Rotation rotation) {
        facet = slice.turned(rotation);
        autopilot = toAutopilot == null ? null : toAutopilot.rotate(rotation);
        deskShape = null;
        setChanged();
    }

    @Nullable
    public ConsoleShape.Facet facet() {
        return facet;
    }

    public ConsoleShape shape() {
        return ConsoleShape.of(getBlockState(), facet);
    }

    @Nullable
    public VoxelShape deskShape() {
        if (facet == null || MountedModule.of(getBlockState()) != Mount.FLOOR) {
            return null;
        }
        if (deskShape == null) {
            deskShape = shape().deskShape();
        }
        return deskShape;
    }

    @Nullable
    public AutopilotBlockEntity autopilot() {
        if (level == null) {
            return null;
        }
        if (autopilot == null) {
            return AutopilotBlockEntity.nearest(level, worldPosition);
        }
        return level.getBlockEntity(worldPosition.offset(autopilot)) instanceof AutopilotBlockEntity linked ? linked : null;
    }

    public boolean toggleUp(int toggle) {
        return (toggles & 1 << toggle) != 0;
    }

    public int toggles() {
        return toggles;
    }

    boolean flip(int toggle) {
        toggles ^= 1 << toggle;
        changed();
        return toggleUp(toggle);
    }

    public long touched() {
        return touched;
    }

    void touch(Level level) {
        touched = level.getGameTime();
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShown(tag);
    }

    private void saveShown(CompoundTag tag) {
        if (facet != null) {
            CompoundTag slice = new CompoundTag();
            slice.putDouble("MiddleX", facet.middleX());
            slice.putDouble("MiddleZ", facet.middleZ());
            slice.putDouble("Inner", facet.inner());
            slice.putDouble("Outer", facet.outer());
            slice.putDouble("From", facet.from());
            slice.putDouble("To", facet.to());
            slice.putBoolean("LeftEnd", facet.leftEnd());
            slice.putBoolean("RightEnd", facet.rightEnd());
            tag.put("Facet", slice);
        }
        if (autopilot != null) {
            tag.putLong("Autopilot", autopilot.asLong());
        }
        tag.putInt("Toggles", toggles);
        if (touched != NEVER) {
            tag.putLong("Touched", touched);
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        if (tag.contains("Facet")) {
            CompoundTag slice = tag.getCompound("Facet");
            facet = new ConsoleShape.Facet(slice.getDouble("MiddleX"), slice.getDouble("MiddleZ"), slice.getDouble("Inner"), slice.getDouble("Outer"),
                slice.getDouble("From"), slice.getDouble("To"), slice.getBoolean("LeftEnd"), slice.getBoolean("RightEnd")).turned(turn);
        } else {
            facet = null;
        }
        deskShape = null;
        autopilot = tag.contains("Autopilot") ? Turning.turn(BlockPos.of(tag.getLong("Autopilot")), turn) : null;
        toggles = tag.getInt("Toggles");
        touched = tag.contains("Touched") ? tag.getLong("Touched") : NEVER;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
