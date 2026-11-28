package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public class BoardingStairsBlockEntity extends BlockEntity implements Airstairs, BoardingAirstairs.Keeper {
    private static final Loaded<BoardingStairsBlockEntity> LOADED = new Loaded<>(BoardingStairsBlockEntity.class);
    private static final int ROW_TICKS = 3;
    private static final int WATCH_TICKS = 10;
    private static final double MOVING = 1.0;
    private static final int STILL_LOOKS = 4;
    private static final float MOTOR_VOLUME = 0.9F;
    private static final float LATCH_VOLUME = 1.0F;
    private static final Predicate<BlockState> IN_THE_WAY = state -> !state.isAir() && !state.canBeReplaced();

    private record Fold(BlockPos at, BlockState down, BlockState up) {
    }

    private final List<Fold> folds = new ArrayList<>();
    private final List<Integer> rows = new ArrayList<>();
    private boolean down = true;
    private int laid;
    private boolean flown;
    private int stillLooks;
    @Nullable
    private BoardingAirstairs belly;

    public BoardingStairsBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BOARDING_STAIRS_ENTITY.get(), pos, state);
    }

    public void rigAirstairs(BlockPos head, Direction out, Direction right, int rise, int sections, List<AirstairControllerBlockEntity.Step> hatch) {
        folds.clear();
        rows.clear();
        belly = new BoardingAirstairs(this, head, out, right, rise, sections, AirstairFlight.WIDTH, new Hatch(hatch), null);
        flown = true;
        setChanged();
    }

    private void sortRows() {
        rows.clear();
        folds.stream().map(fold -> fold.at().getY()).distinct().sorted(Comparator.reverseOrder()).forEach(rows::add);
    }

    static void press(ServerLevel level, BlockPos button) {
        List<BoardingStairsBlockEntity> flights = flights(level, button);
        if (flights.isEmpty()) {
            return;
        }
        if (moving(level, button)) {
            level.playSound(null, button, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
            return;
        }
        boolean anyDown = flights.stream().anyMatch(BoardingStairsBlockEntity::isDown);
        for (BoardingStairsBlockEntity flight : flights) {
            flight.flown = false;
            flight.go(level, !anyDown);
        }
    }

    private static List<BoardingStairsBlockEntity> flights(ServerLevel level, BlockPos button) {
        AutopilotBlockEntity zeppelin = AutopilotBlockEntity.zeppelinFraming(level, button);
        BoundingBox frame = zeppelin == null ? null : zeppelin.frame();
        if (frame == null) {
            return level.getBlockEntity(button) instanceof BoardingStairsBlockEntity own ? List.of(own) : List.of();
        }
        return LOADED.in(level).stream().filter(flight -> frame.isInside(flight.getBlockPos())).toList();
    }

    private static boolean moving(Level level, BlockPos pos) {
        return SableFlight.velocity(level, Vec3.atCenterOf(pos)).length() > MOVING;
    }

    private boolean isDown() {
        return belly != null ? belly.down() : down && !folds.isEmpty();
    }

    private boolean isAway() {
        return belly != null ? belly.stowed() : laid == 0;
    }

    private void go(ServerLevel level, boolean toDown) {
        if (belly != null) {
            belly.go(level, toDown);
            sync();
            return;
        }
        if (folds.isEmpty() || toDown == down) {
            return;
        }
        down = toDown;
        sound(level, SkylinersRegistry.AIRSTAIR_MOTOR.get(), MOTOR_VOLUME);
        setChanged();
    }

    void serverTick(ServerLevel level) {
        if (belly == null && folds.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now % WATCH_TICKS == 0) {
            watch(level);
        }
        if (belly != null) {
            belly.tick(level);
        } else if (now % ROW_TICKS == 0) {
            step(level);
        }
    }

    void clientTick() {
        if (belly != null) {
            belly.clientTick();
        }
    }

    private void watch(ServerLevel level) {
        if (moving(level, worldPosition)) {
            stillLooks = 0;
            if (isDown()) {
                flown = true;
                go(level, false);
            }
            return;
        }
        stillLooks = flown && !isDown() && isAway() ? stillLooks + 1 : 0;
        if (stillLooks >= STILL_LOOKS && onGround(level)) {
            flown = false;
            go(level, true);
        }
    }

    private void step(ServerLevel level) {
        if (down && laid < rows.size()) {
            if (blocked(level, rows.get(laid))) {
                finish(level);
                return;
            }
            lay(level, rows.get(laid), true);
            laid++;
            if (laid == rows.size()) {
                finish(level);
            }
        } else if (!down && laid > 0) {
            laid--;
            lay(level, rows.get(laid), false);
            if (laid == 0) {
                finish(level);
            }
        }
    }

    private void finish(ServerLevel level) {
        sound(level, SkylinersRegistry.AIRSTAIR_LATCH.get(), LATCH_VOLUME);
        if (down) {
            laid = rows.size();
        }
        setChanged();
    }

    private void lay(ServerLevel level, int row, boolean toDown) {
        for (Fold fold : folds) {
            if (fold.at().getY() == row) {
                level.setBlock(worldPosition.offset(fold.at()), toDown ? fold.down() : fold.up(), Block.UPDATE_ALL);
            }
        }
    }

    private boolean blocked(ServerLevel level, int row) {
        for (Fold fold : folds) {
            if (fold.at().getY() == row && fold.up().isAir() && !fold.down().isAir() && solidInWorld(level, worldPosition.offset(fold.at()))) {
                return true;
            }
        }
        return false;
    }

    private boolean onGround(ServerLevel level) {
        if (belly != null) {
            return belly.onGround(level);
        }
        int lowest = rows.get(rows.size() - 1);
        for (Fold fold : folds) {
            if (fold.at().getY() == lowest && solidInWorld(level, worldPosition.offset(fold.at()).below())) {
                return true;
            }
        }
        return false;
    }

    private static boolean solidInWorld(ServerLevel level, BlockPos pos) {
        return IN_THE_WAY.test(level.getBlockState(BlockPos.containing(SableFlight.toWorld(level, Vec3.atCenterOf(pos)))));
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1.0F);
    }

    @Nullable
    @Override
    public Frame frame() {
        return belly == null ? null : belly.frame();
    }

    @Nullable
    @Override
    public AirstairFlight.Motion motion(float partialTick) {
        return belly == null ? null : belly.motion(partialTick);
    }

    @Override
    public boolean holds(Level level, BlockPos pos) {
        return belly != null && belly.holds(level, pos);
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
        ListTag list = new ListTag();
        for (Fold fold : folds) {
            CompoundTag saved = new CompoundTag();
            saved.put("At", NbtUtils.writeBlockPos(fold.at()));
            saved.put("Down", NbtUtils.writeBlockState(fold.down()));
            saved.put("Up", NbtUtils.writeBlockState(fold.up()));
            list.add(saved);
        }
        tag.put("Folds", list);
        tag.putBoolean("StairsDown", down);
        tag.putInt("Laid", laid);
        tag.putBoolean("Flown", flown);
        if (belly != null) {
            CompoundTag airstairs = new CompoundTag();
            belly.save(airstairs);
            tag.put("Airstairs", airstairs);
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        folds.clear();
        for (Tag entry : tag.getList("Folds", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            BlockPos at = Turning.turn(NbtUtils.readBlockPos(saved, "At").orElse(BlockPos.ZERO), turn);
            BlockState toDown = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), saved.getCompound("Down")).rotate(turn);
            BlockState toUp = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), saved.getCompound("Up")).rotate(turn);
            folds.add(new Fold(at, toDown, toUp));
        }
        sortRows();
        down = !tag.contains("StairsDown") || tag.getBoolean("StairsDown");
        laid = tag.contains("Laid") ? Math.min(tag.getInt("Laid"), rows.size()) : rows.size();
        flown = tag.getBoolean("Flown");
        belly = tag.contains("Airstairs") ? BoardingAirstairs.load(this, belly, tag.getCompound("Airstairs"), turn, registries) : null;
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
