package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class LedPanelBlockEntity extends BlockEntity {
    private static final Loaded<LedPanelBlockEntity> LOADED = new Loaded<>(LedPanelBlockEntity.class, true);
    public static final int WINDOWS_UNSET = -1;
    private static final long NOT_WAITING = -1;
    private static final int WINDOW_REACH = 3;

    @Nullable
    private BlockPos from;
    @Nullable
    private BlockPos to;
    @Nullable
    private BlockPos wedgeAxis;
    private float wedgeFrom;
    private float wedgeTo;
    private LedSetting setting = LedSetting.PLAIN;
    @Nullable
    private LedSetting waiting;
    private long waitingUntil;
    private int windows = WINDOWS_UNSET;
    private long windowsAt = NOT_WAITING;

    public LedPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LED_PANEL_ENTITY.get(), pos, state);
    }

    public static List<LedPanelBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void story(BlockPos from, BlockPos to, LedSetting setting) {
        this.from = from;
        this.to = to;
        this.setting = setting;
        setChanged();
    }

    public void room(BlockPos from, BlockPos to, BlockPos axis, float bearingFrom, float bearingTo, LedSetting setting) {
        story(from, to, setting);
        wedgeAxis = axis;
        wedgeFrom = bearingFrom;
        wedgeTo = bearingTo;
    }

    public record Wedge(BlockPos axis, float from, float to) {
        public boolean contains(BlockPos pos) {
            double bearing = Math.toDegrees(Math.atan2(pos.getX() - axis.getX(), axis.getZ() - pos.getZ()));
            return Mth.positiveModulo(bearing - from, 360.0) < Mth.positiveModulo((double) to - from, 360.0);
        }

        public static float turned(float bearing, Rotation turn) {
            return bearing + 90 * turn.ordinal();
        }
    }

    @Nullable
    public Wedge wedge() {
        return wedgeAxis == null ? null : new Wedge(worldPosition.offset(wedgeAxis), wedgeFrom, wedgeTo);
    }

    public LedSetting setting() {
        return setting;
    }

    public LedSetting next() {
        return waiting != null ? waiting : setting;
    }

    @Nullable
    public BoundingBox box() {
        return from == null || to == null ? null : BoundingBox.fromCorners(worldPosition.offset(from), worldPosition.offset(to));
    }

    public void change(UnaryOperator<LedSetting> change, int delay) {
        if (level == null || level.isClientSide) {
            return;
        }
        waiting = change.apply(next());
        waitingUntil = level.getGameTime() + delay;
        setChanged();
        if (delay <= 0) {
            tick();
        }
    }

    public int windows() {
        return windows;
    }

    public void dimWindows(int dim, int delay) {
        if (level == null || level.isClientSide) {
            return;
        }
        windows = dim;
        windowsAt = level.getGameTime() + delay;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void tick() {
        if (level == null) {
            return;
        }
        if (windowsAt != NOT_WAITING && level.getGameTime() >= windowsAt) {
            windowsAt = NOT_WAITING;
            setChanged();
            darkenWindows();
        }
        if (waiting == null || level.getGameTime() < waitingUntil) {
            return;
        }
        LedSetting now = waiting;
        waiting = null;
        if (now.brightness() != setting.brightness()) {
            light(now.brightness());
        }
        setting = now;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void light(int brightness) {
        BoundingBox box = box();
        if (box == null || level == null) {
            return;
        }
        Wedge wedge = wedge();
        for (int y : new int[]{box.minY(), box.maxY()}) {
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), y, box.minZ(), box.maxX(), y, box.maxZ())) {
                lightStrip(at.immutable(), brightness, wedge);
            }
        }
    }

    private void darkenWindows() {
        BoundingBox box = box();
        if (box == null || level == null) {
            return;
        }
        OvalWindowPieceBlock.dimWithin(level, new BoundingBox(box.minX() - WINDOW_REACH, box.minY(), box.minZ() - WINDOW_REACH,
            box.maxX() + WINDOW_REACH, box.maxY(), box.maxZ() + WINDOW_REACH), windows);
    }

    private void lightStrip(BlockPos at, int brightness, @Nullable Wedge wedge) {
        if (!level.isLoaded(at) || wedge != null && !wedge.contains(at)) {
            return;
        }
        BlockState state = level.getBlockState(at);
        if (state.getBlock() instanceof LedStripBlock && state.getValue(LedStripBlock.BRIGHTNESS) != brightness) {
            level.setBlock(at, state.setValue(LedStripBlock.BRIGHTNESS, brightness), Block.UPDATE_CLIENTS);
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
        if (from != null && to != null) {
            tag.put("From", NbtUtils.writeBlockPos(from));
            tag.put("To", NbtUtils.writeBlockPos(to));
            Turning.save(tag, getBlockState());
        }
        if (wedgeAxis != null) {
            tag.put("WedgeAxis", NbtUtils.writeBlockPos(wedgeAxis));
            tag.putFloat("WedgeFrom", wedgeFrom);
            tag.putFloat("WedgeTo", wedgeTo);
        }
        tag.put("Setting", setting.save());
        if (waiting != null) {
            tag.put("Waiting", waiting.save());
            tag.putLong("WaitingUntil", waitingUntil);
        }
        tag.putInt("Windows", windows);
        tag.putLong("WindowsAt", windowsAt);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        from = Turning.turn(NbtUtils.readBlockPos(tag, "From").orElse(null), turn);
        to = Turning.turn(NbtUtils.readBlockPos(tag, "To").orElse(null), turn);
        wedgeAxis = Turning.turn(NbtUtils.readBlockPos(tag, "WedgeAxis").orElse(null), turn);
        wedgeFrom = wedgeAxis == null ? 0 : Wedge.turned(tag.getFloat("WedgeFrom"), turn);
        wedgeTo = wedgeAxis == null ? 0 : Wedge.turned(tag.getFloat("WedgeTo"), turn);
        setting = LedSetting.load(tag.getCompound("Setting"), LedSetting.PLAIN);
        waiting = tag.contains("Waiting", Tag.TAG_COMPOUND) ? LedSetting.load(tag.getCompound("Waiting"), setting) : null;
        waitingUntil = tag.getLong("WaitingUntil");
        windows = tag.contains("Windows", Tag.TAG_INT) ? tag.getInt("Windows") : WINDOWS_UNSET;
        windowsAt = tag.contains("WindowsAt", Tag.TAG_LONG) ? tag.getLong("WindowsAt") : NOT_WAITING;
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
