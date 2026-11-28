package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Course;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BoostButtonBlockEntity extends BlockEntity {
    private static final Loaded<BoostButtonBlockEntity> LOADED = new Loaded<>(BoostButtonBlockEntity.class);
    private static final int BOOST_TICKS = 200;
    private static final int REST_TICKS = 200;
    private static final long NONE = Long.MIN_VALUE;
    private static final int FULL_SIGNAL = 15;
    private static final float ROAR_VOLUME = 3;
    private static final float LOW_NOTE_VOLUME = 0.6F;

    private final List<BlockPos> boosters = new ArrayList<>();
    private long until = NONE;
    private double heading = Double.NaN;
    private boolean firing;

    public BoostButtonBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.BOOST_BUTTON_ENTITY.get(), pos, state);
    }

    public static List<BoostButtonBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void rig(List<BlockPos> offsets) {
        boosters.clear();
        boosters.addAll(offsets);
        setChanged();
    }

    void press(ServerLevel level) {
        long now = level.getGameTime();
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, worldPosition);
        boolean resting = until != NONE && now < until + REST_TICKS;
        if (autopilot == null || boosters.isEmpty() || !flyingLevel(autopilot) || resting) {
            sound(level, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), LOW_NOTE_VOLUME);
            return;
        }
        until = now + BOOST_TICKS;
        heading = Double.NaN;
        fire(level, true);
        sound(level, worldPosition, SkylinersRegistry.SPEED_BOOST.get(), ROAR_VOLUME);
        sound(level, worldPosition.offset(boosters.get(0)), SkylinersRegistry.SPEED_BOOST.get(), ROAR_VOLUME);
    }

    void serverTick(ServerLevel level) {
        if (firing && (until == NONE || level.getGameTime() >= until)) {
            fire(level, false);
        }
    }

    @Nullable
    public Course.Steer steer(ServerLevel level, AutopilotBlockEntity autopilot, double current) {
        if (!firing) {
            return null;
        }
        if (!flyingLevel(autopilot)) {
            until = level.getGameTime();
            fire(level, false);
            return null;
        }
        if (Double.isNaN(heading)) {
            heading = current;
        }
        return Course.Steer.holdingThrust(heading);
    }

    private void fire(ServerLevel level, boolean on) {
        boolean were = firing;
        firing = on;
        Relays.drive(level, worldPosition, boosters, on ? FULL_SIGNAL : 0);
        setChanged();
        if (were && !on && !boosters.isEmpty()) {
            sound(level, worldPosition, SkylinersRegistry.BOOSTER_CUTOUT.get(), ROAR_VOLUME);
            sound(level, worldPosition.offset(boosters.get(0)), SkylinersRegistry.BOOSTER_CUTOUT.get(), ROAR_VOLUME);
        }
    }

    private static boolean flyingLevel(AutopilotBlockEntity autopilot) {
        AutopilotBlockEntity.Phase phase = autopilot.phase();
        return (phase == AutopilotBlockEntity.Phase.CLIMB || phase == AutopilotBlockEntity.Phase.CRUISE || phase == AutopilotBlockEntity.Phase.DESCENT)
            && !autopilot.comingIn();
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent sound, float volume) {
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
        for (BlockPos offset : boosters) {
            CompoundTag one = new CompoundTag();
            one.put("At", NbtUtils.writeBlockPos(offset));
            saved.add(one);
        }
        tag.put("Boosters", saved);
        tag.putBoolean("Firing", firing);
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        boosters.clear();
        for (Tag entry : tag.getList("Boosters", Tag.TAG_COMPOUND)) {
            NbtUtils.readBlockPos((CompoundTag) entry, "At").ifPresent(offset -> boosters.add(Turning.turn(offset, turn)));
        }
        firing = tag.getBoolean("Firing");
    }
}
