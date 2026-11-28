package dev.skyliners.floorwindow;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Turning;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FloorWindowBlockEntity extends BlockEntity {
    private static final BlockState PLAIN_FLOOR = Blocks.SMOOTH_STONE.defaultBlockState();

    private BlockPos toMiddle = BlockPos.ZERO;
    private BlockState floor = PLAIN_FLOOR;
    private BlockState replaced = Blocks.AIR.defaultBlockState();
    private int shaft;
    private int size = WindowDisc.FULL;
    private BlockPos toCentre = BlockPos.ZERO;
    private double opened = Double.NaN;
    private double drawnAt = Double.NaN;

    public FloorWindowBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FLOOR_WINDOW_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos toMiddle, BlockState floor, BlockState replaced) {
        configure(toMiddle, floor, replaced, 0);
    }

    public void configure(BlockPos toMiddle, BlockState floor, BlockState replaced, int shaftDepth) {
        configure(toMiddle, floor, replaced, shaftDepth, WindowDisc.FULL, toMiddle.multiply(2));
    }

    public void configure(BlockPos toMiddle, BlockState floor, BlockState replaced, int shaftDepth, int size, BlockPos toCentre) {
        this.toMiddle = toMiddle.immutable();
        this.floor = floor;
        this.replaced = replaced;
        this.shaft = Math.max(0, shaftDepth);
        this.size = WindowDisc.sized(size);
        this.toCentre = toCentre.immutable();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public BlockPos middle() {
        return worldPosition.offset(toMiddle);
    }

    public BlockPos toMiddle() {
        return toMiddle;
    }

    public BlockState floor() {
        return floor;
    }

    public int shaft() {
        return shaft;
    }

    public int size() {
        return size;
    }

    public double radius() {
        return WindowDisc.radius(size);
    }

    public BlockPos toCentre() {
        return toCentre;
    }

    public List<BlockPos> disc() {
        return WindowDisc.blocks(worldPosition, toCentre, size, FloorWindowBlock.out(getBlockState()));
    }

    public BlockState replaced() {
        return replaced;
    }

    public double toward(double ticks, boolean open, double perTick) {
        double target = open ? 1 : 0;
        if (Double.isNaN(opened)) {
            opened = target;
        }
        double since = Double.isNaN(drawnAt) ? 0 : Math.max(0, ticks - drawnAt);
        drawnAt = ticks;
        double step = perTick * since;
        opened = opened < target ? Math.min(target, opened + step) : Math.max(target, opened - step);
        return opened;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("MiddleX", toMiddle.getX());
        tag.putInt("MiddleY", toMiddle.getY());
        tag.putInt("MiddleZ", toMiddle.getZ());
        tag.put("Floor", NbtUtils.writeBlockState(floor));
        tag.put("Replaced", NbtUtils.writeBlockState(replaced));
        tag.putInt("Shaft", shaft);
        tag.putInt("Size", size);
        tag.putInt("CentreX", toCentre.getX());
        tag.putInt("CentreY", toCentre.getY());
        tag.putInt("CentreZ", toCentre.getZ());
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turned = Turning.since(tag, getBlockState());
        BlockPos saved = new BlockPos(tag.getInt("MiddleX"), tag.getInt("MiddleY"), tag.getInt("MiddleZ"));
        toMiddle = Turning.turn(saved, turned);
        size = tag.contains("Size") ? WindowDisc.sized(tag.getInt("Size")) : WindowDisc.FULL;
        BlockPos centre = tag.contains("CentreX") ? new BlockPos(tag.getInt("CentreX"), tag.getInt("CentreY"), tag.getInt("CentreZ")) : saved.multiply(2);
        toCentre = Turning.turn(centre, turned);
        floor = tag.contains("Floor") ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Floor")) : PLAIN_FLOOR;
        replaced = tag.contains("Replaced") ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Replaced"))
            : Blocks.AIR.defaultBlockState();
        if (floor.isAir()) {
            floor = PLAIN_FLOOR;
        }
        shaft = Math.max(0, tag.getInt("Shaft"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
