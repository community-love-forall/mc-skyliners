package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.Skyliners;
import dev.skyliners.airframe.AirframePalette;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class ZeppelinAssembly {
    private ZeppelinAssembly() {
    }

    public static List<BlockPos> blocks(ServerLevel level, BlockPos head, BoundingBox frame) {
        Set<Block> theirs = AirframePalette.balloon().blocks();
        List<BlockPos> blocks = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue next = new LongArrayFIFOQueue();
        seen.add(head.asLong());
        next.enqueue(head.asLong());
        while (!next.isEmpty()) {
            BlockPos pos = BlockPos.of(next.dequeueLong());
            blocks.add(pos);
            for (Direction side : Direction.values()) {
                spread(level, pos.relative(side), frame, theirs, seen, next);
            }
        }
        return blocks;
    }

    private static void spread(ServerLevel level, BlockPos beside, BoundingBox frame, Set<Block> theirs, LongOpenHashSet seen, LongArrayFIFOQueue next) {
        if (frame.isInside(beside) && seen.add(beside.asLong()) && aboard(level, beside, theirs)) {
            next.enqueue(beside.asLong());
        }
    }

    public static List<BlockPos> leftBehind(ServerLevel level, BlockPos head, BoundingBox frame) {
        Set<Block> theirs = AirframePalette.balloon().blocks();
        LongOpenHashSet assembled = new LongOpenHashSet();
        for (BlockPos pos : blocks(level, head, frame)) {
            assembled.add(pos.asLong());
        }
        List<BlockPos> left = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(frame.minX(), frame.minY(), frame.minZ(), frame.maxX(), frame.maxY(), frame.maxZ())) {
            if (!assembled.contains(pos.asLong()) && ours(level.getBlockState(pos), theirs)) {
                left.add(pos.immutable());
            }
        }
        return left;
    }

    public static List<BlockPos> stuckTo(ServerLevel level, BlockPos head, BoundingBox frame) {
        LongOpenHashSet assembled = new LongOpenHashSet();
        List<BlockPos> blocks = blocks(level, head, frame);
        blocks.forEach(pos -> assembled.add(pos.asLong()));
        LongOpenHashSet stuck = new LongOpenHashSet();
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : blocks) {
            stuckBeside(level, pos, frame, assembled, stuck, found);
        }
        return found;
    }

    private static void stuckBeside(ServerLevel level, BlockPos pos, BoundingBox frame, LongOpenHashSet assembled, LongOpenHashSet stuck, List<BlockPos> found) {
        for (Direction side : Direction.values()) {
            BlockPos beside = pos.relative(side);
            if (frame.isInside(beside) && !assembled.contains(beside.asLong()) && !level.getBlockState(beside).isAir() && stuck.add(beside.asLong())) {
                found.add(beside);
            }
        }
    }

    private static boolean aboard(ServerLevel level, BlockPos pos, Set<Block> theirs) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        return ours(state, theirs) || Aboard.insideHull(level, pos);
    }

    private static boolean ours(BlockState state, Set<Block> theirs) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Skyliners.MOD_ID) || theirs.contains(state.getBlock());
    }
}
