package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.entity.Rover;
import dev.skyliners.item.RoverRemoteItem;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class RoverBayBlockEntity extends BlockEntity {
    public static final Loaded<RoverBayBlockEntity> LOADED = new Loaded<>(RoverBayBlockEntity.class);
    public static final int DOOR_TICKS = 40;
    private static final int ROVER_LOST = 30 * 20;
    private static final int WAITING_BEEP = 40;
    private static final int REFUSED_TICKS = 40;
    private static final int RATCHET_TICKS = 5;
    private static final float RATCHET_VOLUME = 0.6F;
    private static final float MOTOR_VOLUME = 0.8F;
    private static final float LATCH_VOLUME = 0.9F;
    private static final float REFUSED_PITCH = 0.5F;
    private static final float CLICK_VOLUME = 0.5F;
    private static final float CLICK_PITCH = 1.6F;
    private static final float HANDED_VOLUME = 0.5F;
    private static final float HANDED_PITCH = 1.2F;
    private static final double STILL = 0.3;
    private static final double UPRIGHT = 0.99;
    private static final float ANSWER_VOLUME = 0.6F;
    private static final float GOING_PITCH = 1.5F;
    private static final float HOME_PITCH = 0.9F;
    private static final float NOTHING_PITCH = 0.7F;
    private static final float WAIT_PITCH = 1.0F;

    public enum Trolley {
        OVER_PLATFORM, AT_TIP, WITH_ROVER;

        static Trolley named(String name) {
            for (Trolley trolley : values()) {
                if (trolley.name().equals(name)) {
                    return trolley;
                }
            }
            return OVER_PLATFORM;
        }
    }

    @Nullable
    private UUID rover;
    private boolean open;
    private int ticks;
    private int lastTicks;
    @Nullable
    private BlockPos panel;
    private int missing;
    private Trolley trolley = Trolley.OVER_PLATFORM;
    private long refusedUntil;
    private boolean holding;

    public RoverBayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ROVER_BAY_ENTITY.get(), pos, state);
    }

    public void wirePanel(BlockPos offset) {
        panel = offset;
        setChanged();
    }

    @Nullable
    public UUID roverId() {
        return rover;
    }

    public Direction facing() {
        return getBlockState().getValue(RoverHatchBlock.FACING);
    }

    public float progress(float partialTick) {
        return Mth.lerp(partialTick, lastTicks, ticks) / DOOR_TICKS;
    }

    public Trolley trolley() {
        return trolley;
    }

    @Nullable
    public static RoverBayBlockEntity wiredTo(Level level, BlockPos panel) {
        for (RoverBayBlockEntity bay : LOADED.in(level)) {
            if (bay.panel != null && bay.worldPosition.offset(bay.panel).equals(panel)) {
                return bay;
            }
        }
        return null;
    }

    public static boolean holdsCountdown(ServerLevel level, BlockPos autopilotAt) {
        BoundingBox frame = level.getBlockEntity(autopilotAt) instanceof AutopilotBlockEntity autopilot ? autopilot.frame() : null;
        if (frame == null) {
            return false;
        }
        for (RoverBayBlockEntity bay : LOADED.in(level)) {
            if (frame.isInside(bay.worldPosition) && !bay.ready(Rover.find(level, bay.rover))) {
                return true;
            }
        }
        return false;
    }

    private boolean ready(@Nullable Rover found) {
        return found != null && found.state() == Rover.State.STOWED && ticks == 0 && !open;
    }

    void serverTick(ServerLevel level) {
        Direction out = facing();
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.ROCKET);
        boolean counting = autopilot != null && autopilot.phase() != AutopilotBlockEntity.Phase.OFF;
        Rover found = Rover.find(level, rover);
        boolean ticking = found != null && found.ticking(level);
        missing = ticking ? 0 : missing + 1;
        if (found == null && (rover == null || missing > ROVER_LOST && counting)) {
            found = make(level, out);
        }
        if (found != null) {
            found.hold(level, worldPosition, out, (double) ticks / DOOR_TICKS);
            recall(found, counting, ticking);
        }
        tellHolding(level, autopilot, counting && !ready(found));
        moveDoor(level, found == null ? open : found.state() != Rover.State.STOWED);
        windWinch(level, found);
        showTrolley(found);
        showStatus(level, found);
    }

    private void recall(Rover found, boolean counting, boolean ticking) {
        if (!counting) {
            found.release();
        } else if (ticking) {
            found.comeHome(true);
        } else if (missing > ROVER_LOST) {
            found.stowNow();
        }
    }

    void clientTick() {
        lastTicks = ticks;
        ticks = Mth.clamp(ticks + (open ? 1 : -1), 0, DOOR_TICKS);
    }

    private boolean countingDown(ServerLevel level) {
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.ROCKET);
        return autopilot != null && autopilot.phase() != AutopilotBlockEntity.Phase.OFF;
    }

    private Rover make(ServerLevel level, Direction out) {
        Rover made = Rover.stowedIn(level, worldPosition, out);
        level.addFreshEntity(made);
        rover = made.getUUID();
        missing = 0;
        setChanged();
        return made;
    }

    private void tellHolding(ServerLevel level, @Nullable AutopilotBlockEntity autopilot, boolean now) {
        if (now && !holding) {
            for (ServerPlayer player : Aboard.players(this)) {
                player.displayClientMessage(Component.translatable("message.skyliners.rover.countdown_holding"), true);
            }
        }
        if (now && autopilot != null && level.getGameTime() % WAITING_BEEP == 0) {
            level.playSound(null, autopilot.getBlockPos(), SkylinersRegistry.ROVER_START.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        holding = now;
    }

    private void moveDoor(ServerLevel level, boolean wanted) {
        lastTicks = ticks;
        if (wanted != open) {
            open = wanted;
            if (open) {
                clearDoorway(level, true);
            } else {
                RoverPlatformBlock.takeUp(level, worldPosition, facing());
            }
            level.playSound(null, worldPosition, SkylinersRegistry.AIRSTAIR_MOTOR.get(), SoundSource.BLOCKS, MOTOR_VOLUME, 1.0F);
            sync();
        }
        int next = Mth.clamp(ticks + (open ? 1 : -1), 0, DOOR_TICKS);
        if (next == ticks) {
            if (open) {
                RoverPlatformBlock.lay(level, worldPosition, facing());
            }
            return;
        }
        ticks = next;
        setChanged();
        if (ticks == 0 || ticks == DOOR_TICKS) {
            level.playSound(null, worldPosition, SkylinersRegistry.AIRSTAIR_LATCH.get(), SoundSource.BLOCKS, LATCH_VOLUME, 1.0F);
            if (ticks == 0) {
                clearDoorway(level, false);
            }
            sync();
        }
    }

    boolean holdsPlatform(BlockPos pos) {
        return open && RoverPlatformBlock.holds(worldPosition, facing(), pos);
    }

    private void clearDoorway(ServerLevel level, boolean clear) {
        BlockState own = getBlockState();
        for (int part = 0; part < RoverHatchBlock.COLUMNS * RoverHatchBlock.ROWS; part++) {
            BlockPos at = RoverHatchBlock.part(own, worldPosition, part % RoverHatchBlock.COLUMNS, part / RoverHatchBlock.COLUMNS);
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof RoverHatchBlock && state.getValue(RoverHatchBlock.OPEN) != clear) {
                level.setBlock(at, state.setValue(RoverHatchBlock.OPEN, clear), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void windWinch(ServerLevel level, @Nullable Rover found) {
        if (found != null && found.onTheHook() && level.getGameTime() % RATCHET_TICKS == 0) {
            level.playSound(null, worldPosition, SkylinersRegistry.CRANE_RATCHET.get(), SoundSource.BLOCKS, RATCHET_VOLUME, 1.0F);
        }
    }

    private void showTrolley(@Nullable Rover found) {
        if (found == null) {
            return;
        }
        Trolley now = found.onTheHook() ? Trolley.WITH_ROVER : found.state() == Rover.State.OUT ? Trolley.AT_TIP : Trolley.OVER_PLATFORM;
        if (now != trolley) {
            trolley = now;
            sync();
        }
    }

    private void showStatus(ServerLevel level, @Nullable Rover found) {
        if (panel == null) {
            return;
        }
        BlockPos at = worldPosition.offset(panel);
        BlockState state = level.getBlockState(at);
        if (!state.is(SkylinersRegistry.ROVER_PANEL.get())) {
            return;
        }
        RoverPanelBlock.Status status;
        if (level.getGameTime() < refusedUntil) {
            status = RoverPanelBlock.Status.REFUSED;
        } else if (ready(found)) {
            status = RoverPanelBlock.Status.READY;
        } else if (found != null && found.state() == Rover.State.OUT) {
            status = RoverPanelBlock.Status.OUT;
        } else {
            status = RoverPanelBlock.Status.BUSY;
        }
        if (state.getValue(RoverPanelBlock.STATUS) != status) {
            level.setBlock(at, state.setValue(RoverPanelBlock.STATUS, status), Block.UPDATE_CLIENTS);
        }
    }

    void press(ServerPlayer player, RoverPanelBlock.Button button) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        server.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, CLICK_VOLUME,
            CLICK_PITCH);
        switch (button) {
            case DEPLOY -> deploy(server, player);
            case HOME -> callHome(server, player);
            case REMOTE -> handRemote(server, player);
        }
    }

    public void deploy(ServerLevel level, ServerPlayer player) {
        Rover found = answering(level, player);
        if (found == null) {
            return;
        }
        if (found.state() != Rover.State.STOWED) {
            tell(player, found.state() == Rover.State.OUT ? "already_out" : "busy");
            return;
        }
        if (!standing(level)) {
            refuse(level, player, "not_still");
            return;
        }
        found.deploy();
        tell(player, "deploying");
    }

    private void callHome(ServerLevel level, ServerPlayer player) {
        Rover found = answering(level, player);
        if (found == null) {
            return;
        }
        switch (found.state()) {
            case OUT -> {
                found.comeHome(false);
                tell(player, "coming_home");
            }
            case STOWED -> tell(player, "already_home");
            default -> tell(player, "busy");
        }
    }

    private void handRemote(ServerLevel level, ServerPlayer player) {
        Rover found = answering(level, player);
        if (found == null) {
            return;
        }
        if (RoverRemoteItem.carries(player, found.getUUID())) {
            tell(player, "has_remote");
            return;
        }
        player.getInventory().placeItemBackInInventory(RoverRemoteItem.pairedWith(found));
        tell(player, "remote_given");
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, HANDED_VOLUME, HANDED_PITCH);
    }

    void pair(ItemStack remote, ServerPlayer player) {
        if (level instanceof ServerLevel server) {
            Rover found = answering(server, player);
            if (found != null) {
                RoverRemoteItem.pair(remote, found, player);
            }
        }
    }

    @Nullable
    private Rover answering(ServerLevel level, ServerPlayer player) {
        Rover found = Rover.find(level, rover);
        if (found == null && (rover == null || missing > ROVER_LOST)) {
            found = make(level, facing());
        }
        if (found == null) {
            refuse(level, player, "no_answer");
        }
        return found;
    }

    private boolean standing(ServerLevel level) {
        if (countingDown(level)) {
            return false;
        }
        SableFlight.State state = SableFlight.read(this, facing());
        return state == null || state.velocity().length() < STILL && state.up().y > UPRIGHT;
    }

    private void refuse(ServerLevel level, ServerPlayer player, String why) {
        refusedUntil = level.getGameTime() + REFUSED_TICKS;
        tell(player, why);
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, REFUSED_PITCH);
    }

    private static void tell(ServerPlayer player, String what) {
        answer(player, what);
    }

    public static void answer(ServerPlayer player, String what) {
        player.displayClientMessage(Component.translatable("message.skyliners.rover." + what), true);
        switch (what) {
            case "deploying", "remote_given" -> note(player, SoundEvents.NOTE_BLOCK_CHIME, GOING_PITCH);
            case "coming_home" -> note(player, SoundEvents.NOTE_BLOCK_CHIME, HOME_PITCH);
            case "already_out", "already_home", "has_remote", "unpaired" -> note(player, SoundEvents.NOTE_BLOCK_PLING, NOTHING_PITCH);
            case "busy" -> note(player, SoundEvents.NOTE_BLOCK_BASS, WAIT_PITCH);
            default -> {
            }
        }
    }

    private static void note(ServerPlayer player, Holder<SoundEvent> sound, float pitch) {
        player.playNotifySound(sound.value(), SoundSource.BLOCKS, ANSWER_VOLUME, pitch);
    }

    private void sync() {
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
        if (rover != null) {
            tag.putUUID("Rover", rover);
        }
        tag.putBoolean("Open", open);
        tag.putInt("Ticks", ticks);
        tag.putString("Trolley", trolley.name());
        if (panel != null) {
            Turning.save(tag, getBlockState());
            tag.putLong("Panel", panel.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rover = tag.hasUUID("Rover") ? tag.getUUID("Rover") : null;
        open = tag.getBoolean("Open");
        int count = ToldTicks.count(level, ticks, Mth.clamp(tag.getInt("Ticks"), 0, DOOR_TICKS), open);
        lastTicks = count == ticks ? lastTicks : count;
        ticks = count;
        trolley = Trolley.named(tag.getString("Trolley"));
        Rotation turn = Turning.since(tag, getBlockState());
        panel = tag.contains("Panel") ? Turning.turn(BlockPos.of(tag.getLong("Panel")), turn) : null;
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
