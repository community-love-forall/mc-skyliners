package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class Relays {
    public interface Driven {
        void drive(Level level, BlockPos pos, BlockState state, int signal);
    }

    private Relays() {
    }

    public static void drive(Level level, BlockPos origin, List<BlockPos> offsets, int power) {
        drive(level, origin, offsets, power, true);
    }

    public static void drive(Level level, BlockPos origin, List<BlockPos> offsets, int power, boolean synced) {
        for (BlockPos offset : offsets) {
            drive(level, origin, offset, power, synced);
        }
    }

    public static void drive(Level level, BlockPos origin, BlockPos offset, int power, boolean synced) {
        int signal = Mth.clamp(power, 0, 15);
        BlockPos pos = origin.offset(offset);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof Driven driven) {
            driven.drive(level, pos, state, signal);
        } else if (isRelay(state) && state.getValue(ThrustRelayBlock.POWER) != signal) {
            level.setBlock(pos, state.setValue(ThrustRelayBlock.POWER, signal), synced ? Block.UPDATE_ALL : Block.UPDATE_NEIGHBORS);
        }
    }

    public static int total(Level level, BlockPos origin, List<BlockPos> offsets) {
        int total = 0;
        for (BlockPos offset : offsets) {
            BlockState state = level.getBlockState(origin.offset(offset));
            total += isRelay(state) ? state.getValue(ThrustRelayBlock.POWER) : 0;
        }
        return total;
    }

    public static void spread(Level level, BlockPos origin, List<BlockPos> offsets, int total, boolean synced) {
        int count = offsets.size();
        int each = total / Math.max(1, count);
        for (int i = 0; i < count; i++) {
            drive(level, origin, offsets.get(i), each + (i < total - each * count ? 1 : 0), synced);
        }
    }

    private static final int SPREAD_STEPS = 64;

    public static void spreadEvenly(Level level, BlockPos origin, List<BlockPos> offsets, int total, boolean synced) {
        int count = offsets.size();
        int each = total / Math.max(1, count);
        int over = total - each * count;
        for (int i = 0; i < count; i++) {
            drive(level, origin, offsets.get(i), each + (spreadRank(i, count) < over ? 1 : 0), synced);
        }
    }

    private static int spreadRank(int index, int count) {
        long taken = 0;
        int rank = 0;
        for (int step = 0; rank < count && step < SPREAD_STEPS; step++) {
            int at = (int) ((Integer.reverse(step) & 0xFFFFFFFFL) * count >>> 32);
            if ((taken & 1L << at) != 0) {
                continue;
            }
            if (at == index) {
                return rank;
            }
            taken |= 1L << at;
            rank++;
        }
        return count;
    }

    public static boolean isRelay(BlockState state) {
        return state.getBlock() instanceof ThrustRelayBlock;
    }

    public static boolean isLink(BlockState state) {
        return isRelay(state) || state.getBlock() instanceof Driven;
    }

    public static ListTag write(List<BlockPos> offsets) {
        ListTag list = new ListTag();
        offsets.forEach(offset -> list.add(NbtUtils.writeBlockPos(offset)));
        return list;
    }

    public static List<BlockPos> read(ListTag list) {
        List<BlockPos> offsets = new ArrayList<>();
        for (Tag entry : list) {
            if (entry instanceof IntArrayTag array && array.getAsIntArray().length == 3) {
                int[] xyz = array.getAsIntArray();
                offsets.add(new BlockPos(xyz[0], xyz[1], xyz[2]));
            }
        }
        return List.copyOf(offsets);
    }
}
