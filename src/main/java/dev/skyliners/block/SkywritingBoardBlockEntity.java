package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Course;
import dev.skyliners.autopilot.SetAutopilot;
import dev.skyliners.skywriting.SkyShape;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SkywritingBoardBlockEntity extends BlockEntity {
    private static final Loaded<SkywritingBoardBlockEntity> LOADED = new Loaded<>(SkywritingBoardBlockEntity.class, true);
    private static final double WRITING_SPEED = 4;
    private static final double LEAD = 30;
    private static final double CAPTURE = 24;
    private static final double LOOKAHEAD = 60;
    private static final double ASTRAY = 200;
    private static final long ABANDONED = 20;

    @Nullable
    private SkyShape shape;
    private boolean pending;
    private final List<Vec3> path = new ArrayList<>();
    private int next;
    private boolean smoking;
    private long steered;
    @Nullable
    private Orders orders;
    @Nullable
    private BlockPos smoke;

    private record Orders(double altitude, double speed, double heading, AutopilotBlockEntity.Lateral lateral, double pinX, double pinZ,
                          double radius) {
        static Orders of(AutopilotBlockEntity autopilot) {
            return new Orders(autopilot.targetAltitude(), autopilot.targetSpeed(), autopilot.targetHeading(), autopilot.lateral(), autopilot.orbitX(),
                autopilot.orbitZ(), autopilot.orbitRadius());
        }
    }

    public SkywritingBoardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SKYWRITING_BOARD_ENTITY.get(), pos, state);
    }

    public static List<SkywritingBoardBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public void rig(BlockPos smoke) {
        this.smoke = smoke;
        setChanged();
    }

    @Nullable
    public BlockPos smoke() {
        return smoke;
    }

    @Nullable
    public SkyShape shape() {
        return shape;
    }

    public boolean writing() {
        return shape != null && smoking;
    }

    void press(ServerLevel level, SkyShape pressed) {
        if (pressed == shape) {
            stop(level, false);
            return;
        }
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, worldPosition);
        if (autopilot == null || !flyingLevel(autopilot)) {
            play(level, SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F);
            return;
        }
        shape = pressed;
        pending = true;
        smoking = false;
        steered = level.getGameTime();
        play(level, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.2F);
        changed();
    }

    private static boolean flyingLevel(AutopilotBlockEntity autopilot) {
        AutopilotBlockEntity.Phase phase = autopilot.phase();
        return (phase == AutopilotBlockEntity.Phase.CLIMB || phase == AutopilotBlockEntity.Phase.CRUISE || phase == AutopilotBlockEntity.Phase.DESCENT)
            && !autopilot.comingIn();
    }

    @Nullable
    public Course.Steer steer(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, double heading) {
        if (shape == null) {
            return null;
        }
        steered = level.getGameTime();
        if (pending) {
            layOut(autopilot, middle, heading);
        }
        if (!flyingLevel(autopilot) || !Orders.of(autopilot).equals(orders)) {
            stop(level, false);
            return null;
        }
        while (next < path.size() && horizontal(path.get(next), middle) < CAPTURE) {
            next++;
        }
        if (!smoking && next > 0) {
            smoking = true;
            changed();
        }
        if (next >= path.size()) {
            finish(level, autopilot, heading);
            return null;
        }
        if (horizontal(path.get(next), middle) > ASTRAY) {
            stop(level, false);
            return null;
        }
        Vec3 target = ahead(middle);
        return new Course.Steer(Mth.wrapDegrees(Math.toDegrees(Math.atan2(-(target.x - middle.x), target.z - middle.z))), WRITING_SPEED);
    }

    void serverTick(ServerLevel level) {
        if (shape != null && level.getGameTime() - steered > ABANDONED) {
            stop(level, false);
        }
    }

    private void layOut(AutopilotBlockEntity autopilot, Vec3 middle, double heading) {
        double yaw = Math.toRadians(heading);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 starboard = new Vec3(-forward.z, 0, forward.x);
        Vec3 start = new Vec3(middle.x, 0, middle.z).add(forward.scale(LEAD));
        path.clear();
        for (Vec3 point : shape.path()) {
            path.add(start.add(starboard.scale(point.x)).add(forward.scale(point.z)));
        }
        next = 0;
        pending = false;
        orders = Orders.of(autopilot);
    }

    private Vec3 ahead(Vec3 middle) {
        for (int k = next; k < path.size(); k++) {
            if (horizontal(path.get(k), middle) >= LOOKAHEAD) {
                return path.get(k);
            }
        }
        return path.get(path.size() - 1);
    }

    private static double horizontal(Vec3 point, Vec3 middle) {
        return Math.hypot(point.x - middle.x, point.z - middle.z);
    }

    private void finish(ServerLevel level, AutopilotBlockEntity autopilot, double heading) {
        stop(level, true);
        AutopilotBlockEntity.Settings now = autopilot.offered();
        int bearing = Math.floorMod((int) Math.round(heading + 180), 360);
        autopilot.set(SetAutopilot.Action.FLY, new AutopilotBlockEntity.Settings(now.speed(), now.altitude(), bearing, AutopilotBlockEntity.Lateral.HEADING,
            now.circle(), now.destination(), false));
    }

    private void stop(ServerLevel level, boolean done) {
        shape = null;
        pending = false;
        path.clear();
        smoking = false;
        play(level, done ? SoundEvents.NOTE_BLOCK_BELL.value() : SoundEvents.NOTE_BLOCK_BASS.value(), done ? 1 : 0.6F);
        changed();
    }

    private void play(ServerLevel level, SoundEvent sound, float pitch) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, pitch);
    }

    private void changed() {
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
        if (smoke != null) {
            tag.put("Smoke", NbtUtils.writeBlockPos(smoke));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        smoke = NbtUtils.readBlockPos(tag, "Smoke").orElse(null);
        if (tag.contains("Shape")) {
            shape = named(tag.getString("Shape"));
            smoking = tag.getBoolean("Smoking");
        }
    }

    @Nullable
    private static SkyShape named(String name) {
        for (SkyShape each : SkyShape.values()) {
            if (each.name().equals(name)) {
                return each;
            }
        }
        return null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        tag.putString("Shape", shape == null ? "" : shape.name());
        tag.putBoolean("Smoking", smoking);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
