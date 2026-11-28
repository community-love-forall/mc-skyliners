package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.RocketControls;
import dev.skyliners.autopilot.RocketFlight;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RocketControlBlockEntity extends BlockEntity {
    private static final int LOOK_TICKS = 4;
    private static final int PRESS_GAP = 6;
    private static final int BLINK_TICKS = 8;
    private static final float UNLINKED_VOLUME = 0.7F;
    private static final float UNLINKED_PITCH = 0.5F;
    private static final long NEVER = Long.MIN_VALUE / 2;

    @Nullable
    private BlockPos autopilot;
    private boolean linkChecked;
    private long lastPress = NEVER;
    private long blinkUntil = NEVER;

    public RocketControlBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ROCKET_CONTROL_ENTITY.get(), pos, state);
    }

    public void link(BlockPos offset) {
        autopilot = offset;
        linkChecked = true;
        setChanged();
    }

    @Nullable
    private AutopilotBlockEntity autopilot(ServerLevel level) {
        if (autopilot != null) {
            mendLink(level);
            BlockPos at = worldPosition.offset(autopilot);
            if (!level.isLoaded(at)) {
                return null;
            }
            if (level.getBlockEntity(at) instanceof AutopilotBlockEntity found) {
                return found;
            }
        }
        AutopilotBlockEntity nearest = AutopilotBlockEntity.nearest(level, worldPosition);
        if (nearest == null || nearest.craft() != Craft.ROCKET) {
            return null;
        }
        link(nearest.getBlockPos().subtract(worldPosition));
        return nearest;
    }

    private void mendLink(ServerLevel level) {
        if (!linkChecked && autopilot != null) {
            linkChecked = true;
            Turning.mend(level, worldPosition, List.of(autopilot), state -> state.is(SkylinersRegistry.AUTOPILOT.get()), this::turnLink);
        }
    }

    private void turnLink(Rotation turn) {
        autopilot = Turning.turn(autopilot, turn);
        setChanged();
    }

    void press(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        boolean held = now - lastPress < PRESS_GAP;
        lastPress = now;
        if (!held && getBlockState().getBlock() instanceof RocketControlBlock block) {
            block.use(level, worldPosition, getBlockState(), this, player);
        }
    }

    boolean ask(ServerLevel level, ServerPlayer player) {
        if (!(getBlockState().getBlock() instanceof RocketControlBlock block)) {
            return false;
        }
        AutopilotBlockEntity linked = autopilot(level);
        boolean taken = linked != null && RocketFlight.control(linked, block.control(), player);
        if (linked == null) {
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, UNLINKED_VOLUME, UNLINKED_PITCH);
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.no_autopilot"), true);
        }
        if (block.blinksAfter(taken)) {
            blinkUntil = level.getGameTime() + BLINK_TICKS;
        }
        refresh(level);
        return taken;
    }

    void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), LOOK_TICKS) == 0) {
            refresh(level);
        }
    }

    private void refresh(ServerLevel level) {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof RocketControlBlock block)) {
            return;
        }
        AutopilotBlockEntity linked = autopilot(level);
        RocketFlight rocket = linked != null ? linked.flight(RocketFlight.class) : null;
        RocketControls.Panel panel = rocket != null ? rocket.panel(linked) : RocketControls.Panel.NONE;
        BlockState shown = block.shown(state, panel, level.getGameTime() < blinkUntil);
        if (shown != state) {
            level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
            block.changed(level, worldPosition, state, shown);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (autopilot != null) {
            tag.putLong("Autopilot", autopilot.asLong());
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        autopilot = tag.contains("Autopilot") ? Turning.turn(BlockPos.of(tag.getLong("Autopilot")), Turning.since(tag, getBlockState())) : null;
    }
}
