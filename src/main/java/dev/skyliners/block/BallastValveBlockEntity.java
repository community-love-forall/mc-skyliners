package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.VoiceLength;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BallastValveBlockEntity extends BlockEntity {
    private static final Loaded<BallastValveBlockEntity> LOADED = new Loaded<>(BallastValveBlockEntity.class, true);
    private static final long NONE = Long.MIN_VALUE;
    public static final int HOLD_FAST = 10;
    public static final int POUR_FROM = 30;
    public static final int POUR_TO = 90;
    public static final int CALL = 110;
    public static final int RELEASE = 130;
    public static final int GONE = 220;
    private static final long STEADY_MILLIS = 45;
    private static final int STEADY_TICKS = 10;
    private static final long WAIT_MOST = 200;
    private static final long QUIET_MOST = 320;
    private static final int CALL_LENGTH = 40;
    private static final long ABANDONED = 5;
    private static final float BELL_VOLUME = 2;
    private static final float WHISTLE_VOLUME = 3;
    private static final float WATER_VOLUME = 3;
    private static final float CALL_VOLUME = 4;

    public record Station(BlockPos stand, BlockPos faces, @Nullable BlockPos line) {
    }

    private final List<Station> stations = new ArrayList<>();
    @Nullable
    private BlockPos outlet;
    private long asked = NONE;
    private long started = NONE;
    private long held = NONE;
    private long lastTickMillis;
    private int steadyTicks;

    public BallastValveBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BALLAST_VALVE_ENTITY.get(), pos, state);
    }

    public static List<BallastValveBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void rig(List<Station> stations, BlockPos outlet) {
        this.stations.clear();
        this.stations.addAll(stations);
        this.outlet = outlet;
        setChanged();
    }

    @Nullable
    public BlockPos outlet() {
        return outlet;
    }

    public boolean rigged() {
        return outlet != null && !stations.isEmpty();
    }

    public void ask(long now) {
        asked = now;
        held = now;
        if (started != NONE) {
            started = NONE;
            changed();
        }
    }

    private void start(ServerLevel level, long now) {
        asked = NONE;
        started = now;
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, worldPosition);
        if (autopilot != null) {
            autopilot.holdFloor(CALL + VoiceLength.ticks(SkylinersRegistry.UP_SHIP_CALL, CALL_LENGTH));
        }
        changed();
    }

    private boolean ready(ServerLevel level, long waited) {
        boolean steady = steadyTicks >= STEADY_TICKS || waited >= WAIT_MOST - 1;
        return steady && (quiet(level) || waited >= WAIT_MOST + QUIET_MOST - 1);
    }

    private boolean quiet(ServerLevel level) {
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, worldPosition);
        return autopilot == null || autopilot.quiet();
    }

    private void cancel() {
        asked = NONE;
        started = NONE;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean waiting(long now) {
        return asked != NONE && now >= asked && now - asked < WAIT_MOST + QUIET_MOST;
    }

    public boolean hold(long now) {
        held = now;
        long since = since(now);
        return waiting(now) || since >= 0 && since < RELEASE;
    }

    public long since(long now) {
        if (started == NONE || now < started || now - started >= GONE) {
            return -1;
        }
        return now - started;
    }

    void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        long millis = Util.getMillis();
        steadyTicks = lastTickMillis != 0 && millis - lastTickMillis >= STEADY_MILLIS ? steadyTicks + 1 : 0;
        lastTickMillis = millis;
        if (asked != NONE && ready(level, now - asked)) {
            start(level, now);
        }
        long since = since(now);
        boolean onTheLines = asked != NONE || since >= 0 && since < RELEASE;
        if (onTheLines && held != NONE && now - held > ABANDONED) {
            cancel();
            return;
        }
        if (since < 0 || outlet == null) {
            return;
        }
        BlockPos officer = officer();
        if (since == 0) {
            play(level, officer, SkylinersRegistry.LOOKOUT_BELL.get(), BELL_VOLUME);
        } else if (since == HOLD_FAST) {
            play(level, officer, SkylinersRegistry.HANDLER_WHISTLE_SHORT.get(), WHISTLE_VOLUME);
        } else if (since == POUR_FROM) {
            play(level, worldPosition.offset(outlet), SkylinersRegistry.WATER_BALLAST.get(), WATER_VOLUME);
        } else if (since == CALL) {
            level.playSound(null, officer, SkylinersRegistry.UP_SHIP_CALL.get(), SoundSource.VOICE, CALL_VOLUME, 1);
            play(level, officer, SkylinersRegistry.HANDLER_WHISTLE_LONG.get(), WHISTLE_VOLUME);
        } else if (since == RELEASE) {
            play(level, officer, SoundEvents.LEASH_KNOT_BREAK, WHISTLE_VOLUME);
        }
    }

    private BlockPos officer() {
        for (Station station : stations) {
            if (station.line() == null) {
                return worldPosition.offset(station.stand());
            }
        }
        return worldPosition;
    }

    private static void play(ServerLevel level, BlockPos at, SoundEvent sound, float volume) {
        level.playSound(null, at, sound, SoundSource.BLOCKS, volume, 1);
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
        ListTag saved = new ListTag();
        for (Station station : stations) {
            CompoundTag one = new CompoundTag();
            one.put("Stand", NbtUtils.writeBlockPos(station.stand()));
            one.put("Faces", NbtUtils.writeBlockPos(station.faces()));
            if (station.line() != null) {
                one.put("Line", NbtUtils.writeBlockPos(station.line()));
            }
            saved.add(one);
        }
        tag.put("Stations", saved);
        if (outlet != null) {
            tag.put("Outlet", NbtUtils.writeBlockPos(outlet));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stations.clear();
        for (Tag each : tag.getList("Stations", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) each;
            BlockPos stand = NbtUtils.readBlockPos(one, "Stand").orElse(null);
            if (stand != null) {
                stations.add(new Station(stand, NbtUtils.readBlockPos(one, "Faces").orElse(stand), NbtUtils.readBlockPos(one, "Line").orElse(null)));
            }
        }
        outlet = NbtUtils.readBlockPos(tag, "Outlet").orElse(null);
        started = tag.contains("Started") ? tag.getLong("Started") : NONE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (outlet != null) {
            tag.put("Outlet", NbtUtils.writeBlockPos(outlet));
        }
        tag.putLong("Started", started);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
