package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.entity.LiftCar;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class LiftMachineBlockEntity extends BlockEntity {
    public static final int DOOR_TICKS = 10;
    private static final int OPEN_TICKS = 160;
    private static final int PICKED_TICKS = 20;
    private static final int CAR_MISSING = 40;
    private static final double ABOARD_ACROSS = 1.6;
    private static final double ABOARD_UP = 2.0;
    private static final int CAR_HALF = 1;
    private static final float CHIME_PITCH = 1.0F;

    public enum Phase {
        IDLE,
        FETCHING,
        OPENING,
        BOARDING,
        CLOSING,
        RIDING;

        static Phase named(String name) {
            if (name.equals("PARKED")) {
                return BOARDING;
            }
            for (Phase phase : values()) {
                if (phase.name().equals(name)) {
                    return phase;
                }
            }
            return IDLE;
        }
    }

    public record Landing(int depth, BlockPos door, BlockPos exit, int colour, String icon) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putInt("Depth", depth);
            tag.putLong("Door", door.asLong());
            tag.putLong("Exit", exit.asLong());
            tag.putInt("Colour", colour);
            tag.putString("Icon", icon);
            return tag;
        }

        static Landing load(CompoundTag tag) {
            return new Landing(tag.getInt("Depth"), BlockPos.of(tag.getLong("Door")), BlockPos.of(tag.getLong("Exit")), tag.getInt("Colour"),
                tag.getString("Icon"));
        }

        Landing turned(Rotation turn) {
            return new Landing(depth, door.rotate(turn), exit.rotate(turn), colour, icon);
        }
    }

    private final List<Landing> landings = new ArrayList<>();
    @Nullable
    private UUID car;
    private int missing;
    private Phase phase = Phase.IDLE;
    private int at;
    private int target = -1;
    private int ticks;
    private int lasts = OPEN_TICKS;
    private boolean goingUp;
    private final Set<Integer> calls = new LinkedHashSet<>();
    private int sliding = -1;
    private int slid;
    private boolean doorsLookedOver;
    private boolean shaftFilled;

    public LiftMachineBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIFT_MACHINE_ENTITY.get(), pos, state);
    }

    public void configure(List<Landing> built, Rotation turn) {
        landings.clear();
        built.forEach(landing -> landings.add(landing.turned(turn)));
        shaftFilled = false;
        at = 0;
        target = -1;
        phase = Phase.IDLE;
        changed();
    }

    public List<Landing> landings() {
        return List.copyOf(landings);
    }

    public int at() {
        return at;
    }

    public int target() {
        return target;
    }

    public Phase phase() {
        return phase;
    }

    public boolean goingUp() {
        return goingUp;
    }

    public boolean call(ServerLevel level, int from) {
        if (from < 0 || from >= landings.size()) {
            return false;
        }
        if (phase == Phase.IDLE) {
            return ask(level, from, from);
        }
        if ((phase == Phase.FETCHING || phase == Phase.OPENING) && at == from) {
            return true;
        }
        if (phase == Phase.BOARDING && at == from) {
            if (target < 0 || target == at) {
                lasts = Math.max(lasts, ticks + OPEN_TICKS);
                changed();
            }
            return true;
        }
        calls.add(from);
        return true;
    }

    public boolean coming(int landing) {
        return phase == Phase.FETCHING && at == landing || calls.contains(landing);
    }

    private void answerCalls(ServerLevel level) {
        Iterator<Integer> waiting = calls.iterator();
        if (waiting.hasNext()) {
            int next = waiting.next();
            waiting.remove();
            call(level, next);
        }
    }

    public boolean inside(BlockPos at, int landing) {
        if (landing < 0 || landing >= landings.size()) {
            return false;
        }
        return across(at.subtract(worldPosition)) < across(landings.get(landing).door());
    }

    private static int across(BlockPos offset) {
        return Math.max(Math.abs(offset.getX()), Math.abs(offset.getZ()));
    }

    public boolean ask(ServerLevel level, int from, int to) {
        if (from < 0 || from >= landings.size() || to < 0 || to >= landings.size()) {
            return false;
        }
        if (phase == Phase.IDLE) {
            target = to;
            if (at == from) {
                enter(someoneInCar(level) ? Phase.CLOSING : Phase.OPENING);
            } else {
                LiftCar running = car(level);
                goingUp = landings.get(from).depth() < landings.get(at).depth();
                at = from;
                enter(Phase.FETCHING);
                if (running != null) {
                    running.ride(level, landings.get(from).depth());
                }
            }
            changed();
            return true;
        }
        if ((phase == Phase.BOARDING || phase == Phase.OPENING) && at == from) {
            target = to;
            lasts = Math.min(lasts, ticks + PICKED_TICKS);
            changed();
            return true;
        }
        return false;
    }

    static void tick(ServerLevel level, BlockPos pos, LiftMachineBlockEntity lift) {
        if (lift.landings.isEmpty()) {
            return;
        }
        LiftCar running = lift.carOrNew(level);
        if (running == null) {
            return;
        }
        if (!lift.shaftFilled) {
            lift.shaftFilled = true;
            lift.fillShaft(level);
        }
        lift.ticks++;
        lift.doorsSlid(level);
        lift.step(level, running);
        running.hold(level, pos);
    }

    private void step(ServerLevel level, LiftCar running) {
        switch (phase) {
            case IDLE -> {
            }
            case FETCHING, RIDING -> arriving(level, running);
            case OPENING -> opening(level, running);
            case BOARDING -> boarding(level, running);
            case CLOSING -> {
                if (ticks >= DOOR_TICKS) {
                    closed(level, running);
                }
            }
        }
    }

    private void opening(ServerLevel level, LiftCar running) {
        if (ticks >= DOOR_TICKS) {
            enter(Phase.BOARDING);
        }
    }

    private void arriving(ServerLevel level, LiftCar running) {
        if (!running.arrived()) {
            return;
        }
        if (phase == Phase.RIDING) {
            at = target;
            target = -1;
        }
        sound(level, goingUp ? SkylinersRegistry.LIFT_CHIME_UP.get() : SkylinersRegistry.LIFT_CHIME_DOWN.get(), CHIME_PITCH);
        enter(Phase.OPENING);
        changed();
    }

    private void boarding(ServerLevel level, LiftCar running) {
        boolean picked = target >= 0 && target != at;
        boolean waited = !calls.isEmpty();
        boolean someone = someoneInCar(level);
        int stays = waited && !someone ? Math.min(lasts, PICKED_TICKS) : lasts;
        if (ticks < stays || !picked && someone && !waited || doorwayTaken(level)) {
            return;
        }
        enter(Phase.CLOSING);
        doors(level, at, false);
        sound(level, SkylinersRegistry.LIFT_DOOR_SOUND.get(), 1.0F);
    }

    private void closed(ServerLevel level, LiftCar running) {
        if (target >= 0 && target != at && someoneInCar(level)) {
            goingUp = landings.get(target).depth() < landings.get(at).depth();
            enter(Phase.RIDING);
            running.ride(level, landings.get(target).depth());
            sound(level, SkylinersRegistry.LIFT_START.get(), 1.0F);
        } else {
            target = -1;
            enter(Phase.IDLE);
            answerCalls(level);
        }
        changed();
    }

    private boolean someoneInCar(ServerLevel level) {
        return !inCar(level).isEmpty();
    }

    private List<ServerPlayer> inCar(ServerLevel level) {
        Vec3 floor = Vec3.atBottomCenterOf(worldPosition.below(landings.get(at).depth()));
        List<ServerPlayer> found = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            Vec3 off = SableFlight.toPlot(level, worldPosition, player.position(), false).subtract(floor);
            boolean onFloor = Math.abs(off.x) < ABOARD_ACROSS && Math.abs(off.z) < ABOARD_ACROSS && off.y > -0.5 && off.y < ABOARD_UP;
            if (onFloor && !player.isSpectator() && player.getVehicle() == null) {
                found.add(player);
            }
        }
        return found;
    }

    private void fillShaft(ServerLevel level) {
        for (BlockPos cell : shaftCells()) {
            if (level.getBlockState(cell).isAir()) {
                level.setBlock(cell, SkylinersRegistry.LIFT_FLOOR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    public void clearShaft(ServerLevel level) {
        for (BlockPos cell : shaftCells()) {
            if (level.getBlockState(cell).is(SkylinersRegistry.LIFT_FLOOR.get())) {
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private List<BlockPos> shaftCells() {
        List<BlockPos> cells = new ArrayList<>();
        if (landings.isEmpty()) {
            return cells;
        }
        BlockPos bottom = worldPosition.below(landings.getFirst().depth() + 1).offset(-CAR_HALF, 0, -CAR_HALF);
        BlockPos top = worldPosition.below(landings.getLast().depth() + 1).offset(CAR_HALF, 0, CAR_HALF);
        for (BlockPos cell : BlockPos.betweenClosed(bottom, top)) {
            cells.add(cell.immutable());
        }
        return cells;
    }

    private boolean doorwayTaken(ServerLevel level) {
        BlockPos door = worldPosition.offset(landings.get(at).door());
        AABB doorway = new AABB(door).expandTowards(0, 1, 0).inflate(0.1);
        for (ServerPlayer player : level.players()) {
            Vec3 seen = SableFlight.toPlot(level, worldPosition, player.position(), false);
            if (player.getVehicle() == null && doorway.inflate(player.getBbWidth() / 2).contains(seen)) {
                return true;
            }
        }
        return false;
    }

    private void doors(ServerLevel level, int landing, boolean open) {
        BlockPos lower = worldPosition.offset(landings.get(landing).door());
        for (BlockPos door : List.of(lower, lower.above())) {
            BlockState state = level.getBlockState(door);
            if (state.getBlock() instanceof LiftDoorBlock && state.getValue(LiftDoorBlock.OPEN) != open) {
                level.setBlock(door, state.setValue(LiftDoorBlock.OPEN, open).setValue(LiftDoorBlock.SLIDING, true), Block.UPDATE_ALL);
                sliding = landing;
                slid = 0;
            }
        }
    }

    private void doorsSlid(ServerLevel level) {
        if (!doorsLookedOver) {
            doorsLookedOver = true;
            for (int landing = 0; landing < landings.size(); landing++) {
                standStill(level, landing);
            }
        }
        if (sliding >= 0 && ++slid >= DOOR_TICKS) {
            standStill(level, sliding);
            sliding = -1;
        }
    }

    private void standStill(ServerLevel level, int landing) {
        BlockPos lower = worldPosition.offset(landings.get(landing).door());
        for (BlockPos door : List.of(lower, lower.above())) {
            BlockState state = level.getBlockState(door);
            if (state.getBlock() instanceof LiftDoorBlock && state.getValue(LiftDoorBlock.SLIDING)) {
                level.setBlock(door, state.setValue(LiftDoorBlock.SLIDING, false), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void sound(ServerLevel level, SoundEvent sound, float pitch) {
        BlockPos door = worldPosition.offset(landings.get(at).door());
        level.playSound(null, door, sound, SoundSource.BLOCKS, 1.0F, pitch);
    }

    private void enter(Phase next) {
        if (next == Phase.OPENING && level instanceof ServerLevel server) {
            calls.remove(at);
            doors(server, at, true);
            sound(server, SkylinersRegistry.LIFT_DOOR_SOUND.get(), 1.0F);
        }
        phase = next;
        ticks = 0;
        lasts = OPEN_TICKS;
        changed();
    }

    @Nullable
    private LiftCar carOrNew(ServerLevel level) {
        LiftCar found = car(level);
        if (found != null) {
            missing = 0;
            return found;
        }
        if (car != null && ++missing < CAR_MISSING) {
            return null;
        }
        LiftCar fresh = new LiftCar(SkylinersRegistry.LIFT_CAR.get(), level);
        fresh.hold(level, worldPosition);
        fresh.standAt(landings.get(Math.min(at, landings.size() - 1)).depth());
        level.addFreshEntity(fresh);
        car = fresh.getUUID();
        missing = 0;
        if (phase == Phase.FETCHING || phase == Phase.RIDING) {
            enter(Phase.OPENING);
        }
        setChanged();
        return fresh;
    }

    @Nullable
    private LiftCar car(ServerLevel level) {
        Entity found = car == null ? null : level.getEntity(car);
        return found instanceof LiftCar lift && !lift.isRemoved() ? lift : null;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShown(tag);
        if (car != null) {
            tag.putUUID("Car", car);
        }
        tag.putString("Phase", phase.name());
        tag.putInt("Target", target);
    }

    private void saveShown(CompoundTag tag) {
        ListTag saved = new ListTag();
        landings.forEach(landing -> saved.add(landing.save()));
        tag.put("Landings", saved);
        tag.putInt("At", at);
        tag.putInt("Going", target);
        tag.putBoolean("GoingUp", goingUp);
        tag.putString("Shown", phase.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        landings.clear();
        for (Tag entry : tag.getList("Landings", Tag.TAG_COMPOUND)) {
            landings.add(Landing.load((CompoundTag) entry));
        }
        at = Math.max(0, Math.min(tag.getInt("At"), landings.size() - 1));
        car = tag.hasUUID("Car") ? tag.getUUID("Car") : car;
        goingUp = tag.getBoolean("GoingUp");
        if (tag.contains("Phase")) {
            settle(Phase.named(tag.getString("Phase")), tag.getInt("Target"));
        } else {
            phase = Phase.named(tag.getString("Shown"));
            target = tag.contains("Going") ? tag.getInt("Going") : -1;
        }
    }

    private void settle(Phase saved, int savedTarget) {
        boolean onItsWay = saved == Phase.RIDING || saved == Phase.FETCHING;
        if (onItsWay && savedTarget >= 0 && savedTarget < landings.size() && saved == Phase.RIDING) {
            at = savedTarget;
        }
        phase = onItsWay ? Phase.OPENING : saved;
        target = onItsWay ? -1 : savedTarget;
        ticks = 0;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
