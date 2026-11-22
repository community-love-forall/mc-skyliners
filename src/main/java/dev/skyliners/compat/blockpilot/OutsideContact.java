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

/**
 * What of an airframe's outside hangs in the air, looked for in its layout before it is built, as the
 * {@code skyliners:floating} query asks. A block on the outside, standing in the open air on at least one side, is held
 * where the shares of its sides lying against its neighbours come to half a side or more: a light against a cover block
 * cut away behind it, or a garland cube in front of a slope, meets nearly nothing there, with daylight showing between
 * them, while a block set into the skin meets what is round it on several sides. Two findings: the loose blocks, which
 * are not held, and the floating ones, which touch nothing joined to the rest of the airframe even at a sliver, so a
 * whole group can hang free of it. Shapes are the blocks' outlines, which for a hull cut to its curve are its cut in
 * quarter-block steps (see {@link dev.skyliners.block.ShellGeometry}); an outline a pixel or two short of a side still
 * meets what is beside it there, as no gap shows. What is walked through, a climbing rope hanging clear of the sides of
 * the hatch it is climbed through, is left out.
 */
final class OutsideContact {
    /**
     * How much of its sides a block has to lie against its neighbours to be held, in shares of a side added up over
     * them all: half of one, whether it stands on that side or is set in among them, meeting them on several.
     */
    private static final double HELD_SHARE = 0.5;
    /** How near a side of its block an outline must come to meet what is beside it there, out of the block's width. */
    private static final double NEAR_SIDE = 2.0 / 16;

    /** A block found hanging, where it stands in the layout and what it is. */
    record Hanging(BlockPos at, BlockState state) {
    }

    /** The loose blocks and the floating ones, each lowest first. */
    record Findings(List<Hanging> loose, List<Hanging> floating) {
    }

    /** Every block of the layout but its air, and the air it hands over, inside its hull. */
    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final Set<BlockPos> air = new HashSet<>();
    private final Map<BlockState, VoxelShape> shapes = new HashMap<>();
    /** What of each state's outline comes near each side of its block, by both. */
    private final Map<Side, VoxelShape> sides = new HashMap<>();
    /** How much of a state's side lies against another past it, and whether any does, by both and the side. */
    private final Map<Contact, Double> meeting = new HashMap<>();
    private final Map<Contact, Boolean> touching = new HashMap<>();

    /** A state, a side of its block and the state beside it there. */
    private record Contact(BlockState state, Direction side, BlockState beside) {
    }

    /** A state and a side of its block. */
    private record Side(BlockState state, Direction side) {
    }

    private OutsideContact(Layout layout) {
        layout.inOrder(this::take);
    }

    /** What of a layout's outside hangs in the air. */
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

    /** Whether a block stands in the open air on a side: beside a place the layout neither fills nor hands air for. */
    private boolean outside(BlockPos at) {
        for (Direction side : Direction.values()) {
            BlockPos beside = at.relative(side);
            if (!blocks.containsKey(beside) && !air.contains(beside)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a block is held by its neighbours (see {@link #HELD_SHARE}). */
    private boolean held(BlockPos at, BlockState state) {
        double met = 0;
        for (Direction side : Direction.values()) {
            BlockState beside = blocks.get(at.relative(side));
            met += beside == null ? 0 : meeting.computeIfAbsent(new Contact(state, side, beside), this::meets);
        }
        return met >= HELD_SHARE;
    }

    /**
     * The blocks joined, through blocks touching at least a sliver of a side, to the greatest number of the layout's
     * blocks: the airframe itself, whatever hangs apart from it left out.
     */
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

    /** How much of a state's side lies against the state beside it there, out of the whole side it reaches. */
    private double meets(Contact contact) {
        VoxelShape own = side(contact.state(), contact.side());
        double whole = area(own);
        return whole > 0 ? area(Shapes.join(own, side(contact.beside(), contact.side().getOpposite()), BooleanOp.AND)) / whole : 0;
    }

    /** Whether any of a state's side lies against the state beside it there. */
    private boolean touch(Contact contact) {
        return Shapes.joinIsNotEmpty(side(contact.state(), contact.side()), side(contact.beside(), contact.side().getOpposite()), BooleanOp.AND);
    }

    /**
     * What of a state's outline comes near a side of its block, seen against that side: the part within
     * {@link #NEAR_SIDE} of it, run right through the block.
     */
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

    /** A box reaching from one place to another along an axis, as it was across it. */
    private static AABB along(AABB box, Direction.Axis axis, double min, double max) {
        return switch (axis) {
            case X -> box.setMinX(min).setMaxX(max);
            case Y -> box.setMinY(min).setMaxY(max);
            case Z -> box.setMinZ(min).setMaxZ(max);
        };
    }

    /** Whether a state is walked through: a climbing rope, climbed from inside its block. */
    private static boolean walkedThrough(BlockState state) {
        try {
            return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
        } catch (RuntimeException unaskable) {
            return false;
        }
    }

    /**
     * A state's outline, asked for away from any level; a whole block for one that cannot be asked so, which then
     * counts as resting wherever it stands rather than failing the query.
     */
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

    /**
     * The area of a block's side a shape seen against it covers, out of 1: it runs right through the block, so its
     * volume.
     */
    private static double area(VoxelShape face) {
        return face.toAabbs().stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
    }
}
