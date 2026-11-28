package dev.skyliners.autopilot;

import dev.skyliners.block.BurnerLeverBlock;
import dev.skyliners.block.HelmBlock;
import dev.skyliners.block.TelegraphBlock;
import dev.skyliners.block.Turning;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinControls {
    private static final double RING_MARGIN = 0.05;

    record Setting(double lever, double elevator, double port, double starboard, double rudder) {
        static final Setting AT_REST = new Setting(-1, 0, 0, 0, 0);
        static final Setting FLOATING = new Setting(0, 0, 0, 0, 0);
    }

    @Nullable
    private BlockPos rudder;
    @Nullable
    private BlockPos elevator;
    @Nullable
    private BlockPos port;
    @Nullable
    private BlockPos starboard;
    @Nullable
    private BlockPos lever;
    private final Map<BlockPos, BlockState> seen = new HashMap<>();
    private boolean byHand;

    void wire(BlockPos rudder, BlockPos elevator, BlockPos port, BlockPos starboard, BlockPos lever) {
        this.rudder = rudder;
        this.elevator = elevator;
        this.port = port;
        this.starboard = starboard;
        this.lever = lever;
        seen.clear();
    }

    @Nullable
    Setting byHand(Level level, BlockPos origin) {
        if (lever == null) {
            return null;
        }
        if (!byHand && moved(level, origin)) {
            byHand = true;
        }
        return byHand ? read(level, origin) : null;
    }

    private boolean moved(Level level, BlockPos origin) {
        boolean moved = false;
        for (BlockPos offset : offsets()) {
            BlockState now = level.getBlockState(origin.offset(offset));
            BlockState was = seen.put(offset, now);
            moved |= was != null && !was.equals(now);
        }
        return moved;
    }

    private Setting read(Level level, BlockPos origin) {
        return new Setting(lever(level.getBlockState(origin.offset(lever))), helm(level, origin, elevator), telegraph(level, origin, port),
            telegraph(level, origin, starboard), helm(level, origin, rudder));
    }

    private static double lever(BlockState state) {
        return state.getBlock() instanceof BurnerLeverBlock ? BurnerLeverBlock.heat(state) : 0;
    }

    private static double helm(Level level, BlockPos origin, @Nullable BlockPos offset) {
        BlockState state = offset == null ? null : level.getBlockState(origin.offset(offset));
        return state != null && state.getBlock() instanceof HelmBlock ? HelmBlock.turn(state) : 0;
    }

    private static double telegraph(Level level, BlockPos origin, @Nullable BlockPos offset) {
        BlockState state = offset == null ? null : level.getBlockState(origin.offset(offset));
        return state != null && state.getBlock() instanceof TelegraphBlock ? state.getValue(TelegraphBlock.ORDER).thrust : 0;
    }

    void show(Level level, BlockPos origin, Setting setting) {
        byHand = false;
        if (lever == null) {
            return;
        }
        showLever(level, origin.offset(lever), setting.lever());
        showHelm(level, origin, elevator, setting.elevator());
        showHelm(level, origin, rudder, setting.rudder());
        showTelegraph(level, origin, port, setting.port());
        showTelegraph(level, origin, starboard, setting.starboard());
        for (BlockPos offset : offsets()) {
            seen.put(offset, level.getBlockState(origin.offset(offset)));
        }
    }

    void handOver(Level level, BlockPos origin, Setting setting) {
        show(level, origin, setting);
        byHand = lever != null;
    }

    private static void showLever(Level level, BlockPos pos, double heat) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof BurnerLeverBlock) {
            int notch = BurnerLeverBlock.FLOAT + (int) Math.round(Mth.clamp(heat, -1, 1) * BurnerLeverBlock.FLOAT);
            setQuietly(level, pos, state, state.setValue(BurnerLeverBlock.HEAT, notch));
        }
    }

    private static void showHelm(Level level, BlockPos origin, @Nullable BlockPos offset, double turn) {
        BlockState state = offset == null ? null : level.getBlockState(origin.offset(offset));
        if (state != null && state.getBlock() instanceof HelmBlock) {
            int notch = HelmBlock.MIDDLE + (int) Math.round(Mth.clamp(turn, -1, 1) * HelmBlock.MOST);
            setQuietly(level, origin.offset(offset), state, state.setValue(HelmBlock.TURN, notch));
        }
    }

    private static void showTelegraph(Level level, BlockPos origin, @Nullable BlockPos offset, double thrust) {
        BlockState state = offset == null ? null : level.getBlockState(origin.offset(offset));
        if (state == null || !(state.getBlock() instanceof TelegraphBlock)) {
            return;
        }
        TelegraphBlock.Order now = state.getValue(TelegraphBlock.ORDER);
        TelegraphBlock.Order nearest = TelegraphBlock.Order.nearest(thrust);
        if (Math.abs(thrust - nearest.thrust) + RING_MARGIN < Math.abs(thrust - now.thrust)) {
            TelegraphBlock.ring(level, origin.offset(offset), state.setValue(TelegraphBlock.ORDER, nearest));
        }
    }

    private static void setQuietly(Level level, BlockPos pos, BlockState was, BlockState now) {
        if (!was.equals(now)) {
            level.setBlock(pos, now, Block.UPDATE_ALL);
        }
    }

    private List<BlockPos> offsets() {
        List<BlockPos> offsets = new ArrayList<>();
        for (BlockPos offset : new BlockPos[] {rudder, elevator, port, starboard, lever}) {
            if (offset != null) {
                offsets.add(offset);
            }
        }
        return offsets;
    }

    void turn(Rotation turn) {
        rudder = Turning.turn(rudder, turn);
        elevator = Turning.turn(elevator, turn);
        port = Turning.turn(port, turn);
        starboard = Turning.turn(starboard, turn);
        lever = Turning.turn(lever, turn);
        seen.clear();
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        put(tag, "Rudder", rudder);
        put(tag, "Elevator", elevator);
        put(tag, "Port", port);
        put(tag, "Starboard", starboard);
        put(tag, "Lever", lever);
        tag.putBoolean("ByHand", byHand);
        return tag;
    }

    private static void put(CompoundTag tag, String key, @Nullable BlockPos offset) {
        if (offset != null) {
            tag.putLong(key, offset.asLong());
        }
    }

    void load(CompoundTag tag, Rotation turn) {
        rudder = Turning.turn(get(tag, "Rudder"), turn);
        elevator = Turning.turn(get(tag, "Elevator"), turn);
        port = Turning.turn(get(tag, "Port"), turn);
        starboard = Turning.turn(get(tag, "Starboard"), turn);
        lever = Turning.turn(get(tag, "Lever"), turn);
        byHand = tag.getBoolean("ByHand");
        seen.clear();
    }

    @Nullable
    private static BlockPos get(CompoundTag tag, String key) {
        return tag.contains(key) ? BlockPos.of(tag.getLong(key)) : null;
    }
}
