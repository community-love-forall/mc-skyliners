package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public class RocketStairsBlockEntity extends BlockEntity implements Airstairs, BoardingAirstairs.Keeper {
    private static final Loaded<RocketStairsBlockEntity> LOADED = new Loaded<>(RocketStairsBlockEntity.class);
    private static final int WATCH_TICKS = 10;
    private static final double MOVING = 1.0;
    private static final int STILL_LOOKS = 4;
    private static final int WAITING_CHIME = 40;

    @Nullable
    private BoardingAirstairs stairs;
    @Nullable
    private AirlockDoors doors;
    private boolean flown;
    private int stillLooks;
    private boolean holding;

    public RocketStairsBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ROCKET_STAIRS_ENTITY.get(), pos, state);
    }

    public void rigAirstairs(BlockPos head, Direction out, Direction right, int width, int rise, int sections,
                             List<AirstairControllerBlockEntity.Step> hatch, float hatchInset, int mouth) {
        stairs = new BoardingAirstairs(this, head, out, right, rise, sections, width, new Hatch(hatch), new BoardingAirstairs.Bay(hatchInset, mouth));
        flown = true;
        setChanged();
    }

    public void rigDoors(BlockPos corner, Direction out, Direction right, int width, int rows) {
        doors = new AirlockDoors(this, corner, out, right, width, rows);
        setChanged();
    }

    @Nullable
    public AirlockDoors doors() {
        return doors;
    }

    @Nullable
    static RocketStairsBlockEntity doorsBy(ServerLevel level, BlockPos panel) {
        for (RocketStairsBlockEntity keeper : LOADED.in(level)) {
            if (keeper.doors != null && keeper.doors.near(panel)) {
                return keeper;
            }
        }
        return null;
    }

    void workDoors(ServerLevel level, BlockPos panel) {
        if (doors == null) {
            return;
        }
        if (flying(level, worldPosition)) {
            refuse(level, panel);
            return;
        }
        if (doors.shut() && stairs != null && stairs.stowed()) {
            flown = false;
            go(level, true);
            if (stairs.down()) {
                return;
            }
        }
        doors.cycle(level, panel);
    }

    private static void refuse(ServerLevel level, BlockPos at) {
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, BoardingAirstairs.REFUSED_VOLUME, BoardingAirstairs.REFUSED_PITCH);
    }

    @Override
    public void doorTo(ServerLevel level, boolean open) {
        if (doors != null) {
            doors.set(level, open);
        }
    }

    static void press(ServerLevel level, BlockPos button) {
        List<RocketStairsBlockEntity> flights = flights(level, button);
        if (flights.isEmpty() || flying(level, button)) {
            refuse(level, button);
            return;
        }
        boolean anyDown = flights.stream().anyMatch(flight -> flight.stairs.down());
        for (RocketStairsBlockEntity flight : flights) {
            flight.flown = false;
            flight.go(level, !anyDown);
        }
    }

    private static List<RocketStairsBlockEntity> flights(ServerLevel level, BlockPos button) {
        AutopilotBlockEntity rocket = AutopilotBlockEntity.framedBy(level, button, Craft.ROCKET);
        BoundingBox frame = rocket == null ? null : rocket.frame();
        if (frame == null) {
            return level.getBlockEntity(button) instanceof RocketStairsBlockEntity own && own.stairs != null ? List.of(own) : List.of();
        }
        return LOADED.in(level).stream().filter(flight -> flight.stairs != null && frame.isInside(flight.getBlockPos())).toList();
    }

    private static boolean flying(ServerLevel level, BlockPos pos) {
        if (SableFlight.velocity(level, Vec3.atCenterOf(pos)).length() > MOVING) {
            return true;
        }
        AutopilotBlockEntity rocket = AutopilotBlockEntity.framedBy(level, pos, Craft.ROCKET);
        return rocket != null && rocket.phase() != AutopilotBlockEntity.Phase.OFF;
    }

    public static boolean holdsCountdown(ServerLevel level, BlockPos autopilotAt) {
        BoundingBox frame = level.getBlockEntity(autopilotAt) instanceof AutopilotBlockEntity autopilot ? autopilot.frame() : null;
        if (frame == null) {
            return false;
        }
        for (RocketStairsBlockEntity flight : LOADED.in(level)) {
            if (flight.stairs != null && frame.isInside(flight.getBlockPos()) && !flight.closedUp()) {
                return true;
            }
        }
        return false;
    }

    private boolean closedUp() {
        return stairs != null && stairs.stowed() && (doors == null || doors.shut());
    }

    private void go(ServerLevel level, boolean toDown) {
        if (stairs != null) {
            stairs.go(level, toDown);
            sync();
        }
    }

    void serverTick(ServerLevel level) {
        if (stairs == null) {
            return;
        }
        if (level.getGameTime() % WATCH_TICKS == 0) {
            watch(level);
        }
        stairs.tick(level);
        if (doors != null) {
            doors.tick(level);
        }
        tellHolding(level);
    }

    private void tellHolding(ServerLevel level) {
        AutopilotBlockEntity rocket = AutopilotBlockEntity.framedBy(level, worldPosition, Craft.ROCKET);
        boolean now = rocket != null && rocket.phase() == AutopilotBlockEntity.Phase.TAKEOFF && (stairs.held() || doors != null && doors.held());
        if (now && !holding) {
            for (ServerPlayer player : Aboard.players(this)) {
                player.displayClientMessage(Component.translatable("message.skyliners.rocket.countdown_stairs"), true);
            }
        }
        if (now && level.getGameTime() % WAITING_CHIME == 0) {
            level.playSound(null, rocket.getBlockPos(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, StandClear.WAITING_VOLUME,
                StandClear.WAITING_PITCH);
        }
        holding = now;
    }

    void clientTick() {
        if (stairs != null) {
            stairs.clientTick();
        }
        if (doors != null) {
            doors.clientTick();
        }
    }

    private void watch(ServerLevel level) {
        if (flying(level, worldPosition)) {
            stillLooks = 0;
            flown = true;
            if (stairs.down()) {
                go(level, false);
            } else if (stairs.stowed() && doors != null && !doors.shutting()) {
                doors.set(level, false);
            }
            return;
        }
        stillLooks = flown && stairs.stowed() ? stillLooks + 1 : 0;
        if (stillLooks >= STILL_LOOKS && stairs.onGround(level)) {
            flown = false;
            go(level, true);
        }
    }

    @Nullable
    @Override
    public Frame frame() {
        return stairs == null ? null : stairs.frame();
    }

    @Nullable
    @Override
    public AirstairFlight.Motion motion(float partialTick) {
        return stairs == null ? null : stairs.motion(partialTick);
    }

    @Override
    public boolean holds(Level level, BlockPos pos) {
        return stairs != null && stairs.holds(level, pos);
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
        if (stairs != null) {
            CompoundTag airstairs = new CompoundTag();
            stairs.save(airstairs);
            tag.put("Airstairs", airstairs);
        }
        if (doors != null) {
            CompoundTag saved = new CompoundTag();
            doors.save(saved);
            tag.put("Doors", saved);
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        flown = tag.getBoolean("Flown");
        stairs = tag.contains("Airstairs") ? BoardingAirstairs.load(this, stairs, tag.getCompound("Airstairs"), turn, registries) : null;
        doors = tag.contains("Doors") ? AirlockDoors.load(this, doors, tag.getCompound("Doors"), turn) : null;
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
