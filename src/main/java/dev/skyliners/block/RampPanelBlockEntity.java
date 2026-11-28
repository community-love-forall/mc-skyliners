package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public class RampPanelBlockEntity extends BlockEntity implements BoardingRamp.Keeper {
    private static final Loaded<RampPanelBlockEntity> LOADED = new Loaded<>(RampPanelBlockEntity.class);
    private static final int WATCH_TICKS = 10;
    private static final double MOVING = 1.0;
    private static final int STILL_LOOKS = 4;
    private static final int WAITING_CHIME = 40;
    private static final double RAMP_HEARD = 16;
    private static final int REFUSED_TICKS = 40;
    private static final float PROMISE_VOLUME = 0.5F;

    @Nullable
    private BoardingRamp ramp;
    private boolean flown;
    private int stillLooks;
    private boolean holding;
    private long refusedUntil;
    private boolean promised;

    public RampPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.RAMP_PANEL_ENTITY.get(), pos, state);
    }

    public void rigRamp(BoardingRamp.Frame frame, List<AirstairControllerBlockEntity.Step> hatch) {
        ramp = new BoardingRamp(this, frame, new Hatch(hatch));
        flown = true;
        setChanged();
    }

    @Nullable
    public BoardingRamp ramp() {
        return ramp;
    }

    static boolean anyHolds(ServerLevel level, BlockPos pos) {
        for (RampPanelBlockEntity panel : LOADED.in(level)) {
            if (panel.ramp != null && panel.ramp.holds(level, pos)) {
                return true;
            }
        }
        return false;
    }

    public static boolean holdsTakeoff(ServerLevel level, BlockPos autopilotAt) {
        BoundingBox frame = level.getBlockEntity(autopilotAt) instanceof AutopilotBlockEntity autopilot ? autopilot.frame() : null;
        if (frame == null) {
            return false;
        }
        for (RampPanelBlockEntity panel : LOADED.in(level)) {
            if (panel.ramp != null && frame.isInside(panel.getBlockPos()) && !panel.ramp.stowed()) {
                return true;
            }
        }
        return false;
    }

    static void call(ServerLevel level, BlockPos button) {
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, button, Craft.FREIGHTER);
        BoundingBox frame = freighter == null ? null : freighter.frame();
        RampPanelBlockEntity panel = frame == null ? null : LOADED.in(level).stream()
            .filter(keeper -> keeper.ramp != null && frame.isInside(keeper.getBlockPos())).findFirst().orElse(null);
        if (panel == null) {
            level.playSound(null, button, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, BoardingAirstairs.REFUSED_VOLUME,
                BoardingAirstairs.REFUSED_PITCH);
            return;
        }
        panel.pressButton(level);
    }

    void pressButton(ServerLevel level) {
        press(level, RampPanelBlock.ACTION.action(ramp != null && ramp.down()));
    }

    void press(ServerLevel level, RampPanelBlock.Button button) {
        if (ramp != null && button == RampPanelBlock.Button.LOWER && landing(level)) {
            flown = true;
            promised = true;
            level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, PROMISE_VOLUME, 1.0F);
            return;
        }
        if (ramp == null || flying(level)) {
            refuse(level);
            return;
        }
        flown = false;
        promised = false;
        if (!ramp.go(level, button == RampPanelBlock.Button.LOWER)) {
            refusedUntil = level.getGameTime() + REFUSED_TICKS;
        }
        sync();
    }

    private void refuse(ServerLevel level) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, BoardingAirstairs.REFUSED_VOLUME,
            BoardingAirstairs.REFUSED_PITCH);
        refusedUntil = level.getGameTime() + REFUSED_TICKS;
    }

    private boolean landing(ServerLevel level) {
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.FREIGHTER);
        return freighter != null && (freighter.phase() == AutopilotBlockEntity.Phase.LAND || freighter.phase() == AutopilotBlockEntity.Phase.DESCENT);
    }

    private boolean cockpitQuiet(ServerLevel level) {
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.FREIGHTER);
        return freighter == null || freighter.quiet();
    }

    private boolean flying(ServerLevel level) {
        if (SableFlight.velocity(level, Vec3.atCenterOf(worldPosition)).length() > MOVING) {
            return true;
        }
        AutopilotBlockEntity freighter = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.FREIGHTER);
        return freighter != null && freighter.phase() != AutopilotBlockEntity.Phase.OFF;
    }

    void serverTick(ServerLevel level) {
        if (ramp == null) {
            return;
        }
        if (level.getGameTime() % WATCH_TICKS == 0) {
            watch(level);
        }
        ramp.tick(level);
        tellHolding(level);
        showStatus(level);
    }

    private void watch(ServerLevel level) {
        if (promised && (!ramp.stowed() || flying(level) && !landing(level))) {
            promised = false;
        }
        if (flying(level)) {
            stillLooks = 0;
            flown = true;
            if (ramp.down()) {
                ramp.go(level, false);
                sync();
            }
            return;
        }
        if (flown && ramp.held() && !ramp.down()) {
            flown = false;
            ramp.go(level, true);
            sync();
            return;
        }
        stillLooks = flown && ramp.stowed() ? stillLooks + 1 : 0;
        if (stillLooks < STILL_LOOKS || !cockpitQuiet(level)) {
            return;
        }
        promised = false;
        if (ramp.groundUnderFoot(level)) {
            flown = false;
            ramp.go(level, true);
            sync();
        }
    }

    private void tellHolding(ServerLevel level) {
        AutopilotBlockEntity freighter = ramp.held() ? AutopilotBlockEntity.framedBy(level, worldPosition, Craft.FREIGHTER) : null;
        boolean now = freighter != null && freighter.phase() == AutopilotBlockEntity.Phase.TAKEOFF;
        if (now && !holding) {
            for (ServerPlayer player : Aboard.players(this)) {
                player.displayClientMessage(Component.translatable("message.skyliners.freighter.takeoff_ramp"), true);
            }
        }
        if (now && level.getGameTime() % WAITING_CHIME == 0) {
            chimeAboard(level);
        }
        holding = now;
    }

    private void chimeAboard(ServerLevel level) {
        Vec3 here = SableFlight.toWorld(level, Vec3.atCenterOf(ramp.chimeFrom()));
        for (ServerPlayer player : Aboard.players(this)) {
            if (player.position().distanceTo(here) > RAMP_HEARD) {
                player.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, StandClear.WAITING_VOLUME,
                    StandClear.WAITING_PITCH);
            }
        }
    }

    private void showStatus(ServerLevel level) {
        RampPanelBlock.Status status = status(level);
        BlockState state = getBlockState();
        if (state.hasProperty(RampPanelBlock.STATUS) && state.getValue(RampPanelBlock.STATUS) != status) {
            level.setBlock(worldPosition, state.setValue(RampPanelBlock.STATUS, status), Block.UPDATE_CLIENTS);
        }
    }

    private RampPanelBlock.Status status(ServerLevel level) {
        if (level.getGameTime() < refusedUntil) {
            return RampPanelBlock.Status.REFUSED;
        }
        if (ramp.stowed()) {
            return promised ? RampPanelBlock.Status.BUSY : RampPanelBlock.Status.READY;
        }
        return ramp.landed() && ramp.down() && !ramp.held() ? RampPanelBlock.Status.DOWN : RampPanelBlock.Status.BUSY;
    }

    void clientTick() {
        if (ramp != null) {
            ramp.clientTick();
        }
    }

    @Override
    public void sync() {
        setChanged();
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
        tag.putBoolean("Flown", flown);
        if (ramp != null) {
            CompoundTag saved = new CompoundTag();
            ramp.save(saved);
            tag.put("Ramp", saved);
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        flown = tag.getBoolean("Flown");
        Rotation turn = Turning.since(tag, getBlockState());
        ramp = tag.contains("Ramp") ? BoardingRamp.load(this, ramp, tag.getCompound("Ramp"), turn, registries) : null;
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
