package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class PlugDoorBlockEntity extends BlockEntity {
    private static final int SWING_TICKS = 25;
    private static final int LOOK_TICKS = 10;
    private static final int VILLAGER_LINGER = 40;
    private static final double APPROACH = 1.25;
    private static final double MOVING = 0.5;
    private static final float CLEAR = 0.1F;
    private static final float PLUG = PlugDoorBlock.DEPTH / 16F + CLEAR;
    private static final int BULGE = 2;
    private static final float HISS_VOLUME = 0.8F;
    private static final float LATCH_VOLUME = 0.9F;
    private static final float UNLATCH_PITCH = 1.25F;

    private boolean open;
    private int ticks;
    private int lastTicks;
    private boolean held;
    private boolean powered;
    private boolean forVillagers;
    private int villagersGone;
    private float standoff = Float.NaN;
    private boolean parked;

    public PlugDoorBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.PLUG_DOOR_ENTITY.get(), pos, state);
    }

    @Nullable
    public static PlugDoorBlockEntity of(BlockGetter level, BlockPos part) {
        BlockState state = level.getBlockState(part);
        if (!PlugDoorBlock.isDoor(state)) {
            return null;
        }
        return level.getBlockEntity(PlugDoorBlock.controller(state, part)) instanceof PlugDoorBlockEntity door ? door : null;
    }

    public float progress(float partialTick) {
        return Mth.lerp(partialTick, lastTicks, ticks) / SWING_TICKS;
    }

    public int rows() {
        return level == null ? 0 : PlugDoorBlock.rows(level, worldPosition);
    }

    public float standoff() {
        if (Float.isNaN(standoff) && level != null) {
            standoff = standoff(level, worldPosition);
        }
        return Float.isNaN(standoff) ? 0 : standoff;
    }

    private static float standoff(BlockGetter level, BlockPos controller) {
        BlockState state = level.getBlockState(controller);
        int rows = PlugDoorBlock.rows(level, controller);
        PlugDoorBlock.Hinge hinge = state.getValue(PlugDoorBlock.HINGE);
        if (hinge == PlugDoorBlock.Hinge.TOP) {
            return bulge(level, controller, state, 0, PlugDoorBlock.COLUMNS - 1, rows, rows);
        }
        int from = hinge == PlugDoorBlock.Hinge.RIGHT ? PlugDoorBlock.COLUMNS : -PlugDoorBlock.COLUMNS;
        return PLUG + bulge(level, controller, state, from, from + PlugDoorBlock.COLUMNS - 1, 0, rows - 1);
    }

    private static float bulge(BlockGetter level, BlockPos controller, BlockState door, int fromColumn, int toColumn, int fromRow, int toRow) {
        Direction out = door.getValue(PlugDoorBlock.FACING);
        Direction right = PlugDoorBlock.right(door);
        float bulge = 0;
        for (int column = fromColumn; column <= toColumn; column++) {
            for (int row = fromRow; row <= toRow; row++) {
                bulge = bulgeAt(level, controller, out, right, column, row, bulge);
            }
        }
        return bulge;
    }

    private static float bulgeAt(BlockGetter level, BlockPos controller, Direction out, Direction right, int column, int row, float bulge) {
        for (int depth = 1; depth <= BULGE; depth++) {
            BlockPos at = controller.relative(right, column).above(row).relative(out, depth);
            BlockState state = level.getBlockState(at);
            if (state.is(Aboard.AIRFRAME)) {
                bulge = Math.max(bulge, depth - 1 + outermost(level, at, state, out));
            }
        }
        return bulge;
    }

    private static float outermost(BlockGetter level, BlockPos pos, BlockState state, Direction out) {
        float most = Float.NEGATIVE_INFINITY;
        int shape = ShellBlock.shape(state);
        if (shape != ShellGeometry.WHOLE) {
            for (ShellGeometry.Face face : ShellGeometry.faces(shape)) {
                for (float[] corner : face.corners()) {
                    most = Math.max(most, outward(out, corner[0], corner[2]));
                }
            }
            return most;
        }
        for (AABB box : state.getShape(level, pos).toAabbs()) {
            most = Math.max(most, Math.max(outward(out, box.minX, box.minZ), outward(out, box.maxX, box.maxZ)));
        }
        return most;
    }

    private static float outward(Direction out, double x, double z) {
        double across = out.getAxis() == Direction.Axis.X ? x : z;
        return (float) (out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? across : 1 - across);
    }

    public void use() {
        forVillagers = false;
        move(!open);
    }

    public void set(boolean open) {
        forVillagers = false;
        move(open);
    }

    void signal() {
        if (level == null) {
            return;
        }
        boolean signal = false;
        for (BlockPos part : PlugDoorBlock.parts(level, worldPosition)) {
            signal |= signalAt(level, part);
        }
        if (signal != powered) {
            powered = signal;
            setChanged();
            set(signal);
        }
    }

    private static boolean signalAt(Level level, BlockPos part) {
        for (Direction side : Direction.values()) {
            BlockPos next = part.relative(side);
            Block block = level.getBlockState(next).getBlock();
            if (!(block instanceof ThrustRelayBlock) && !(block instanceof AirstairControllerBlock) && level.getSignal(next, side) > 0) {
                return true;
            }
        }
        return false;
    }

    private void move(boolean open) {
        if (open == this.open || level == null) {
            return;
        }
        this.open = open;
        held = false;
        sound(SkylinersRegistry.PLUG_DOOR_HISS.get(), HISS_VOLUME, 1.0F);
        if (open) {
            sound(SkylinersRegistry.PLUG_DOOR_LATCH.get(), LATCH_VOLUME, UNLATCH_PITCH);
            clear(true);
        }
        sync();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        if (level != null) {
            Vec3 middle = middle();
            level.playSound(null, middle.x, middle.y, middle.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    private void clear(boolean clear) {
        if (level == null) {
            return;
        }
        for (BlockPos part : PlugDoorBlock.parts(level, worldPosition)) {
            BlockState state = level.getBlockState(part);
            if (state.getValue(PlugDoorBlock.OPEN) != clear) {
                level.setBlock(part, state.setValue(PlugDoorBlock.OPEN, clear), Block.UPDATE_ALL);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PlugDoorBlockEntity door) {
        if (level instanceof ServerLevel server) {
            door.tick(server);
        }
    }

    private void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), LOOK_TICKS) == 0) {
            villagers(level);
        }
        lastTicks = ticks;
        settle();
        if (open) {
            if (ticks < SWING_TICKS) {
                ticks++;
                setChanged();
            }
            if (ticks == SWING_TICKS && !parked) {
                park(level);
            }
            return;
        }
        if (ticks == 0) {
            if (getBlockState().getValue(PlugDoorBlock.OPEN)) {
                clear(false);
            }
            return;
        }
        boolean blocked = inTheWay(level);
        if (blocked != held) {
            held = blocked;
            if (held) {
                sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0F, 0.7F);
            }
            sync();
        }
        if (held) {
            return;
        }
        if (ticks == SWING_TICKS) {
            unpark();
        }
        ticks--;
        setChanged();
        if (ticks == 0) {
            sound(SkylinersRegistry.PLUG_DOOR_LATCH.get(), LATCH_VOLUME, 1.0F);
            clear(false);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, PlugDoorBlockEntity door) {
        door.lastTicks = door.ticks;
        door.settle();
        if (door.held) {
            return;
        }
        door.ticks = Math.clamp(door.ticks + (door.open ? 1 : -1), 0, SWING_TICKS);
    }

    private void settle() {
        if (ticks == 0) {
            standoff = Float.NaN;
        }
    }

    private void villagers(ServerLevel level) {
        boolean near = villagerAt(level);
        villagersGone = near ? 0 : Math.min(villagersGone + LOOK_TICKS, VILLAGER_LINGER);
        boolean still = SableFlight.velocity(level, middle()).length() <= MOVING;
        if (near && still && !open && ticks == 0) {
            forVillagers = true;
            move(true);
        } else if (open && forVillagers && (villagersGone >= VILLAGER_LINGER || !still)) {
            forVillagers = false;
            move(false);
        }
    }

    private boolean villagerAt(ServerLevel level) {
        AABB approach = across(-1 - APPROACH, APPROACH).inflate(0, 0.5, 0);
        List<Villager> near = level.getEntitiesOfClass(Villager.class, around(level, APPROACH + 1),
            villager -> villager.isAlive() && !villager.isPassenger());
        for (Villager villager : near) {
            if (approach.contains(SableFlight.toPlot(level, worldPosition, villager.position(), false))) {
                return true;
            }
        }
        return false;
    }

    private List<BlockPos> panelBlocks() {
        BlockState state = getBlockState();
        PlugDoorBlock.Hinge hinge = state.getValue(PlugDoorBlock.HINGE);
        List<BlockPos> blocks = new ArrayList<>();
        if (hinge == PlugDoorBlock.Hinge.TOP) {
            return blocks;
        }
        Direction out = state.getValue(PlugDoorBlock.FACING);
        Direction right = PlugDoorBlock.right(state);
        int first = hinge == PlugDoorBlock.Hinge.RIGHT ? PlugDoorBlock.COLUMNS : -PlugDoorBlock.COLUMNS;
        int depth = (int) Math.floor(panelInside());
        for (int row = 0; row < rows(); row++) {
            for (int column = first; column < first + PlugDoorBlock.COLUMNS; column++) {
                blocks.add(worldPosition.relative(right, column).above(row).relative(out, depth));
            }
        }
        return blocks;
    }

    private double panelInside() {
        return 1 - PlugDoorBlock.DEPTH / 16.0 + standoff();
    }

    private void park(ServerLevel level) {
        parked = true;
        double inside = panelInside();
        int from = Math.min((int) Math.floor((inside - Math.floor(inside)) * 16), 16 - PlugDoorBlock.DEPTH);
        BlockState panel = ParkedPanelBlock.of(SkylinersRegistry.PARKED_PANEL.get().defaultBlockState(),
            getBlockState().getValue(PlugDoorBlock.FACING), from);
        for (BlockPos at : panelBlocks()) {
            if (level.getBlockState(at).isAir()) {
                level.setBlock(at, panel, Block.UPDATE_ALL);
            }
        }
    }

    void unpark() {
        parked = false;
        if (level == null || level.isClientSide) {
            return;
        }
        for (BlockPos at : panelBlocks()) {
            if (level.getBlockState(at).getBlock() instanceof ParkedPanelBlock) {
                level.removeBlock(at, false);
            }
        }
    }

    boolean holds(BlockPos panel) {
        return ticks == SWING_TICKS && panelBlocks().contains(panel);
    }

    private boolean inTheWay(ServerLevel level) {
        AABB panel = across(-PlugDoorBlock.DEPTH / 16.0, standoff());
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, around(level, 1), LivingEntity::isAlive)) {
            if (panel.intersects(inPlot(level, entity))) {
                return true;
            }
        }
        return false;
    }

    private AABB inPlot(ServerLevel level, Entity entity) {
        Vec3 centre = SableFlight.toPlot(level, worldPosition, entity.getBoundingBox().getCenter(), false);
        return AABB.ofSize(centre, entity.getBbWidth(), entity.getBbHeight(), entity.getBbWidth());
    }

    private AABB around(ServerLevel level, double reach) {
        Vec3 middle = SableFlight.toWorld(level, middle());
        double across = PlugDoorBlock.COLUMNS / 2.0 + reach;
        return new AABB(middle, middle).inflate(across, PlugDoorBlock.MOST_ROWS / 2.0 + reach, across);
    }

    private AABB doorway() {
        Direction right = PlugDoorBlock.right(getBlockState());
        BlockPos corner = worldPosition.relative(right, PlugDoorBlock.COLUMNS - 1).above(Math.max(rows(), 1) - 1);
        return AABB.encapsulatingFullBlocks(worldPosition, corner);
    }

    private AABB across(double from, double to) {
        AABB doorway = doorway();
        Direction out = getBlockState().getValue(PlugDoorBlock.FACING);
        Direction.Axis axis = out.getAxis();
        int step = out.getAxisDirection().getStep();
        double face = step > 0 ? doorway.max(axis) : doorway.min(axis);
        double a = face + step * from;
        double b = face + step * to;
        return switch (axis) {
            case X -> new AABB(Math.min(a, b), doorway.minY, doorway.minZ, Math.max(a, b), doorway.maxY, doorway.maxZ);
            case Z -> new AABB(doorway.minX, doorway.minY, Math.min(a, b), doorway.maxX, doorway.maxY, Math.max(a, b));
            case Y -> doorway;
        };
    }

    private Vec3 middle() {
        return doorway().getCenter();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Open", open);
        tag.putInt("Ticks", ticks);
        tag.putBoolean("Held", held);
        tag.putBoolean("Powered", powered);
        tag.putBoolean("ForVillagers", forVillagers);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        open = tag.getBoolean("Open");
        int count = ToldTicks.count(level, ticks, Math.clamp(tag.getInt("Ticks"), 0, SWING_TICKS), open);
        lastTicks = count == ticks ? lastTicks : count;
        ticks = count;
        held = tag.getBoolean("Held");
        powered = tag.getBoolean("Powered");
        forVillagers = tag.getBoolean("ForVillagers");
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
