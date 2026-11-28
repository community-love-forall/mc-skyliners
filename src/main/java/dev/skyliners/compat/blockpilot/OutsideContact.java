package dev.skyliners.compat.blockpilot;

import dev.skyliners.airframe.Layout;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class OutsideContact {
    private static final double HELD_SHARE = 0.5;
    private static final double NEAR_SIDE = 2.0 / 16;

    record Hanging(BlockPos at, BlockState state) {
    }

    record Findings(List<Hanging> loose, List<Hanging> floating) {
    }

    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final Set<BlockPos> air = new HashSet<>();
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();
    private final Map<Side, VoxelShape> sides = new HashMap<>();
    private final Map<Contact, Double> meeting = new HashMap<>();
    private final Map<Contact, Boolean> touching = new HashMap<>();

    private record Contact(BlockState state, Direction side, BlockState beside) {
    }

    private record Side(BlockState state, Direction side) {
    }

    private OutsideContact(Layout layout) {
        layout.inOrder(this::take);
    }

    static Findings of(Layout layout) {
        return new OutsideContact(layout).find();
    }

    private void take(BlockPos at, BlockState state) {
        if (state.isAir()) {
            air.add(at.immutable());
        } else {
            blocks.put(at.immutable(), state);
        }
    }

    private Findings find() {
        Set<BlockPos> joined = joinedToTheMost();
        List<Hanging> loose = new ArrayList<>();
        List<Hanging> floating = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> block : blocks.entrySet()) {
            BlockPos at = block.getKey();
            if (!outside(at) || shape(block.getValue()).isEmpty() || walkedThrough(block.getValue())) {
                continue;
            }
            if (!joined.contains(at)) {
                floating.add(new Hanging(at, block.getValue()));
            } else if (!held(at, block.getValue())) {
                loose.add(new Hanging(at, block.getValue()));
            }
        }
        Comparator<Hanging> lowestFirst = Comparator.comparingInt((Hanging hanging) -> hanging.at().getY())
            .thenComparingInt(hanging -> hanging.at().getZ()).thenComparingInt(hanging -> hanging.at().getX());
        loose.sort(lowestFirst);
        floating.sort(lowestFirst);
        return new Findings(loose, floating);
    }

    private boolean outside(BlockPos at) {
        for (Direction side : Direction.values()) {
            BlockPos beside = at.relative(side);
            if (!blocks.containsKey(beside) && !air.contains(beside)) {
                return true;
            }
        }
        return false;
    }

    private boolean held(BlockPos at, BlockState state) {
        double met = 0;
        for (Direction side : Direction.values()) {
            BlockState beside = blocks.get(at.relative(side));
            met += beside == null ? 0 : meeting.computeIfAbsent(new Contact(state, side, beside), this::meets);
        }
        return met >= HELD_SHARE;
    }

    private Set<BlockPos> joinedToTheMost() {
        Set<BlockPos> seen = new HashSet<>();
        Set<BlockPos> most = Set.of();
        for (BlockPos start : blocks.keySet()) {
            if (seen.add(start)) {
                Set<BlockPos> group = groupFrom(start, seen);
                most = group.size() > most.size() ? group : most;
            }
        }
        return most;
    }

    private Set<BlockPos> groupFrom(BlockPos start, Set<BlockPos> seen) {
        Set<BlockPos> group = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>(List.of(start));
        while (!next.isEmpty()) {
            BlockPos at = next.pop();
            group.add(at);
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (!seen.contains(beside) && touches(at, side, beside)) {
                    seen.add(beside);
                    next.push(beside);
                }
            }
        }
        return group;
    }

    private boolean touches(BlockPos at, Direction side, BlockPos beside) {
        BlockState there = blocks.get(beside);
        return there != null && touching.computeIfAbsent(new Contact(blocks.get(at), side, there), this::touch);
    }

    private double meets(Contact contact) {
        VoxelShape own = side(contact.state(), contact.side());
        double whole = area(own);
        return whole > 0 ? area(Shapes.join(own, side(contact.beside(), contact.side().getOpposite()), BooleanOp.AND)) / whole : 0;
    }

    private boolean touch(Contact contact) {
        return Shapes.joinIsNotEmpty(side(contact.state(), contact.side()), side(contact.beside(), contact.side().getOpposite()), BooleanOp.AND);
    }

    private VoxelShape side(BlockState state, Direction side) {
        return sides.computeIfAbsent(new Side(state, side), key -> nearSide(shape(key.state()), key.side()));
    }

    private static VoxelShape nearSide(VoxelShape outline, Direction side) {
        double from = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - NEAR_SIDE : 0;
        AABB near = along(new AABB(0, 0, 0, 1, 1, 1), side.getAxis(), from, from + NEAR_SIDE);
        VoxelShape seen = Shapes.empty();
        for (AABB box : Shapes.join(outline, Shapes.create(near), BooleanOp.AND).toAabbs()) {
            seen = Shapes.or(seen, Shapes.create(along(box, side.getAxis(), 0, 1)));
        }
        return seen;
    }

    private static AABB along(AABB box, Direction.Axis axis, double min, double max) {
        return switch (axis) {
            case X -> box.setMinX(min).setMaxX(max);
            case Y -> box.setMinY(min).setMaxY(max);
            case Z -> box.setMinZ(min).setMaxZ(max);
        };
    }

    private static boolean walkedThrough(BlockState state) {
        try {
            return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
        } catch (RuntimeException unaskable) {
            return false;
        }
    }

    private VoxelShape shape(BlockState state) {
        return shapes.computeIfAbsent(state, OutsideContact::outline);
    }

    private static VoxelShape outline(BlockState state) {
        try {
            return state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } catch (RuntimeException unaskable) {
            return Shapes.block();
        }
    }

    private static double area(VoxelShape face) {
        return face.toAabbs().stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
    }
}
