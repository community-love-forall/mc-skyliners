package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class AirlockDoors {
    public static final int SLIDE_TICKS = 30;
    private static final int CYCLE_TICKS = 60;
    private static final int CLEAR_CHECK_TICKS = 10;
    private static final int PANEL_REACH = 8;
    private static final int PANEL_RISE = 2;
    private static final int PUFFS = 10;
    private static final double PUFF_SPREAD = 0.6;
    private static final double PUFF_SPEED = 0.03;
    private static final float HISS_VOLUME = 0.8F;
    private static final float SEAL_VOLUME = 0.8F;
    private static final float CHIME_VOLUME = 1.0F;

    private final RocketStairsBlockEntity keeper;
    private final BlockPos corner;
    private final Direction out;
    private final Direction right;
    private final int width;
    private final int rows;
    private boolean open;
    private int ticks;
    private int lastTicks;
    private int cycling;
    private boolean held;
    private int cooldown;

    AirlockDoors(RocketStairsBlockEntity keeper, BlockPos corner, Direction out, Direction right, int width, int rows) {
        this.keeper = keeper;
        this.corner = corner;
        this.out = out;
        this.right = right;
        this.width = width;
        this.rows = rows;
    }

    public BlockPos corner() {
        return keeper.getBlockPos().offset(corner);
    }

    public Direction out() {
        return out;
    }

    public Direction right() {
        return right;
    }

    public int width() {
        return width;
    }

    public int rows() {
        return rows;
    }

    public float openness(float partialTick) {
        float done = Mth.clamp(Mth.lerp(partialTick, lastTicks, ticks) / SLIDE_TICKS, 0, 1);
        return done * done * (3 - 2 * done);
    }

    boolean shut() {
        return !open && ticks == 0 && cycling == 0;
    }

    boolean held() {
        return held;
    }

    boolean shutting() {
        return !open && cycling == 0;
    }

    private boolean clear() {
        return open && ticks == SLIDE_TICKS;
    }

    void set(ServerLevel level, boolean toOpen) {
        if (toOpen && !open) {
            cycling = 0;
            startOpening(level);
        } else if (!toOpen && (open || cycling > 0)) {
            startShutting(level);
        }
    }

    void cycle(ServerLevel level, BlockPos panel) {
        if (shut()) {
            cycling = CYCLE_TICKS;
            AirlockPanelBlock.cycleEffects(level, panel);
            show(level, AirlockPanelBlock.Cycle.CYCLING);
            keeper.sync();
        } else if (clear()) {
            startShutting(level);
        } else {
            level.playSound(null, panel, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, AirlockPanelBlock.BUSY_VOLUME, 1.0F);
        }
    }

    private void startOpening(ServerLevel level) {
        open = true;
        held = false;
        if (ticks == 0) {
            sound(level, SkylinersRegistry.AIRLOCK_CYCLE.get(), HISS_VOLUME);
            Vec3 foot = Vec3.atBottomCenterOf(middle());
            level.sendParticles(ParticleTypes.CLOUD, foot.x, foot.y, foot.z, PUFFS, PUFF_SPREAD, 0, PUFF_SPREAD, PUFF_SPEED);
        }
        leaves(level, true);
        show(level, AirlockPanelBlock.Cycle.CYCLING);
        keeper.sync();
    }

    private void startShutting(ServerLevel level) {
        open = false;
        cycling = 0;
        if (ticks == 0) {
            show(level, AirlockPanelBlock.Cycle.SEALED);
        } else if (anyoneInDoorway(level)) {
            hold(level);
        } else {
            show(level, AirlockPanelBlock.Cycle.CYCLING);
        }
        keeper.sync();
    }

    private void hold(ServerLevel level) {
        held = true;
        cooldown = CLEAR_CHECK_TICKS;
        level.playSound(null, middle(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, StandClear.WAITING_VOLUME,
            StandClear.WAITING_PITCH);
        show(level, AirlockPanelBlock.Cycle.CLEAR);
        keeper.sync();
    }

    void tick(ServerLevel level) {
        lastTicks = ticks;
        if (cycling > 0) {
            if (--cycling == 0) {
                startOpening(level);
            }
            return;
        }
        if (held) {
            waitForClear(level);
            return;
        }
        if (open && ticks < SLIDE_TICKS) {
            ticks++;
            if (ticks == SLIDE_TICKS) {
                level.playSound(null, middle(), SkylinersRegistry.AIRLOCK_CLEAR.get(), SoundSource.BLOCKS, CHIME_VOLUME, 1.0F);
                show(level, AirlockPanelBlock.Cycle.CLEAR);
            }
        } else if (!open && ticks > 0) {
            closeIn(level);
        }
    }

    private void closeIn(ServerLevel level) {
        if (anyoneInDoorway(level)) {
            hold(level);
            return;
        }
        ticks--;
        if (ticks == 0) {
            leaves(level, false);
            sound(level, SoundEvents.IRON_TRAPDOOR_CLOSE, SEAL_VOLUME);
            show(level, AirlockPanelBlock.Cycle.SEALED);
            keeper.sync();
        }
    }

    private void waitForClear(ServerLevel level) {
        if (ticks < SLIDE_TICKS) {
            ticks++;
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        cooldown = CLEAR_CHECK_TICKS;
        if (!anyoneInDoorway(level)) {
            held = false;
            show(level, AirlockPanelBlock.Cycle.CYCLING);
            keeper.sync();
        }
    }

    void clientTick() {
        lastTicks = ticks;
        if (cycling > 0) {
            cycling--;
            return;
        }
        boolean opening = open || held;
        ticks = Math.clamp(ticks + (opening ? 1 : -1), 0, SLIDE_TICKS);
    }

    private void leaves(ServerLevel level, boolean toOpen) {
        for (int column = 0; column < width; column++) {
            for (int row = 0; row < rows; row++) {
                leaf(level, block(column, row), toOpen);
            }
        }
    }

    private static void leaf(ServerLevel level, BlockPos at, boolean toOpen) {
        BlockState state = level.getBlockState(at);
        if (state.getBlock() instanceof AirlockDoorBlock && state.getValue(AirlockDoorBlock.OPEN) != toOpen) {
            level.setBlock(at, state.setValue(AirlockDoorBlock.OPEN, toOpen), Block.UPDATE_ALL);
        }
    }

    private BlockPos block(int column, int row) {
        return corner().relative(right, column).above(row);
    }

    private BlockPos middle() {
        return block(width / 2, 0);
    }

    private boolean anyoneInDoorway(ServerLevel level) {
        AABB doorway = AABB.encapsulatingFullBlocks(block(0, 0), block(width - 1, rows - 1));
        return AirstairControllerBlockEntity.anyoneIn(level, keeper.getBlockPos(), List.of(doorway));
    }

    private void show(ServerLevel level, AirlockPanelBlock.Cycle cycle) {
        BlockPos middle = middle();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-PANEL_REACH, -PANEL_RISE, -PANEL_REACH), middle.offset(PANEL_REACH, PANEL_RISE, PANEL_REACH))) {
            AirlockPanelBlock.show(level, at, cycle);
        }
    }

    boolean near(BlockPos pos) {
        BlockPos middle = middle();
        return Math.abs(pos.getX() - middle.getX()) <= PANEL_REACH && Math.abs(pos.getY() - middle.getY()) <= PANEL_RISE
            && Math.abs(pos.getZ() - middle.getZ()) <= PANEL_REACH;
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume) {
        level.playSound(null, middle(), sound, SoundSource.BLOCKS, volume, 1.0F);
    }

    void save(CompoundTag tag) {
        tag.put("Corner", NbtUtils.writeBlockPos(corner));
        tag.putString("Out", out.getSerializedName());
        tag.putString("Right", right.getSerializedName());
        tag.putInt("Width", width);
        tag.putInt("Rows", rows);
        tag.putBoolean("Open", open);
        tag.putInt("Ticks", ticks);
        tag.putInt("Cycling", cycling);
        tag.putBoolean("Held", held);
    }

    static AirlockDoors load(RocketStairsBlockEntity keeper, @Nullable AirlockDoors before, CompoundTag tag, Rotation turn) {
        Direction out = Direction.byName(tag.getString("Out"));
        Direction right = Direction.byName(tag.getString("Right"));
        AirlockDoors doors = new AirlockDoors(keeper, Turning.turn(NbtUtils.readBlockPos(tag, "Corner").orElse(BlockPos.ZERO), turn),
            turn.rotate(out == null ? Direction.NORTH : out), turn.rotate(right == null ? Direction.WEST : right),
            Math.max(1, tag.getInt("Width")), Math.max(1, tag.getInt("Rows")));
        doors.open = tag.getBoolean("Open");
        int told = Math.clamp(tag.getInt("Ticks"), 0, SLIDE_TICKS);
        doors.ticks = before == null ? told : ToldTicks.count(keeper.getLevel(), before.ticks, told, doors.open || tag.getBoolean("Held"));
        doors.lastTicks = before != null && doors.ticks == before.ticks ? before.lastTicks : doors.ticks;
        doors.cycling = Math.clamp(tag.getInt("Cycling"), 0, CYCLE_TICKS);
        doors.held = tag.getBoolean("Held");
        return doors;
    }
}
