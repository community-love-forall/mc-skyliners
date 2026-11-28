package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

public record StripPath(End first, End second) {
    private static final List<End> ENDS = everyEnd();
    public static final List<StripPath> ALL = everyPath();

    public record End(Direction face, Direction edge) {
        End turned(UnaryOperator<Direction> turn) {
            return new End(turn.apply(face), turn.apply(edge));
        }

        List<Joint> joints(BlockPos at) {
            BlockPos beside = at.relative(edge);
            return List.of(new Joint(beside, new End(face, edge.getOpposite()), false),
                new Joint(beside.relative(face), new End(edge.getOpposite(), face.getOpposite()), true));
        }
    }

    public record Joint(BlockPos at, End end, boolean round) {
    }

    public record Arm(Direction face, Direction edge) {
    }

    public static StripPath of(int index) {
        return ALL.get(index);
    }

    public int index() {
        return ALL.indexOf(this);
    }

    @Nullable
    public static StripPath between(End one, End other) {
        boolean ordered = ENDS.indexOf(one) < ENDS.indexOf(other);
        StripPath path = ordered ? new StripPath(one, other) : new StripPath(other, one);
        return ALL.contains(path) ? path : null;
    }

    public static StripPath straightFrom(End end, Direction face) {
        if (end.face() == face) {
            return between(end, new End(face, end.edge().getOpposite()));
        }
        return between(new End(face, end.face().getOpposite()), end);
    }

    public boolean has(End end) {
        return first.equals(end) || second.equals(end);
    }

    public List<End> ends() {
        return List.of(first, second);
    }

    public List<Direction> faces() {
        return first.face() == second.face() ? List.of(first.face()) : List.of(first.face(), second.face());
    }

    public List<Arm> arms() {
        if (first.face() == second.face()) {
            return List.of(new Arm(first.face(), first.edge()), new Arm(first.face(), second.edge()));
        }
        return List.of(new Arm(first.face(), first.edge()), new Arm(first.face(), second.face()),
            new Arm(second.face(), first.face()), new Arm(second.face(), second.edge()));
    }

    public StripPath turned(UnaryOperator<Direction> turn) {
        StripPath path = between(first.turned(turn), second.turned(turn));
        return path == null ? this : path;
    }

    private static boolean makesPath(End one, End other) {
        if (one.face() == other.face()) {
            return one.edge() != other.edge();
        }
        return one.face().getAxis() != other.face().getAxis() && one.edge() != other.face() && other.edge() != one.face();
    }

    private static List<End> everyEnd() {
        List<End> ends = new ArrayList<>();
        for (Direction face : Direction.values()) {
            ends.addAll(endsOf(face));
        }
        return List.copyOf(ends);
    }

    static List<End> endsOf(Direction face) {
        return Direction.stream().filter(edge -> edge.getAxis() != face.getAxis()).map(edge -> new End(face, edge)).toList();
    }

    private static List<StripPath> everyPath() {
        List<StripPath> paths = new ArrayList<>();
        for (int one = 0; one < ENDS.size(); one++) {
            End from = ENDS.get(one);
            ENDS.subList(one + 1, ENDS.size()).stream().filter(to -> makesPath(from, to)).forEach(to -> paths.add(new StripPath(from, to)));
        }
        return List.copyOf(paths);
    }
}
