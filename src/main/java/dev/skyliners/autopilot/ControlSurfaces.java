package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.autopilot.AutopilotBlockEntity.Channel;
import dev.skyliners.block.Turning;
import dev.skyliners.compat.SableFlight;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;

public final class ControlSurfaces {
    private static final double AILERON_WORTH = 2.8e-4;
    private static final double ELEVATOR_WORTH = 3.9e-4;
    private static final double FLY_FROM = 1.3;
    private static final double FLY_UNTIL = 1.2;
    private static final double FOLLOW = 0.3;
    private static final int MOST_PER_TICK = 40;
    private static final int DEADBAND = 6;
    private static final int QUIET = Block.UPDATE_KNOWN_SHAPE;
    private static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final String SURFACES = "Surfaces";
    private static final String TURNED = "SurfacesTurned";
    private static final String PANELS = "SurfacePanels";
    private static final String SHOWN = "SurfacesShown";
    private static final int SHOWN_STEPS = 40;
    private static final int SHOW_EVERY = 2;
    private static final double FULL_SWING = 4;
    private static final double TRIM_SHARE = 1 / 200.0;

    public enum Axis {
        PITCH(Channel.PITCH_UP, Channel.PITCH_DOWN, ELEVATOR_WORTH, true), ROLL(Channel.ROLL_RIGHT, Channel.ROLL_LEFT, AILERON_WORTH, false);

        private final Channel positive;
        private final Channel negative;
        private final double worth;
        private final boolean paired;

        Axis(Channel positive, Channel negative, double worth, boolean paired) {
            this.positive = positive;
            this.negative = negative;
            this.worth = worth;
            this.paired = paired;
        }

        Channel channel(double way) {
            return way >= 0 ? positive : negative;
        }
    }

    record Jets(int pitch, int roll) {
    }

    public record Panel(Axis axis, int way, Vec3 inner, Vec3 outer, int rows, BlockState look) {
        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Axis", axis.name());
            tag.putInt("Way", way);
            saveVec(tag, "Inner", inner);
            saveVec(tag, "Outer", outer);
            tag.putInt("Rows", rows);
            tag.put("Look", NbtUtils.writeBlockState(look));
            return tag;
        }

        static Panel load(CompoundTag tag) {
            return new Panel(Axis.valueOf(tag.getString("Axis")), tag.getInt("Way"), loadVec(tag, "Inner"), loadVec(tag, "Outer"),
                tag.getInt("Rows"), NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Look")));
        }

        private static void saveVec(CompoundTag tag, String key, Vec3 vec) {
            tag.putDouble(key + "X", vec.x);
            tag.putDouble(key + "Y", vec.y);
            tag.putDouble(key + "Z", vec.z);
        }

        private static Vec3 loadVec(CompoundTag tag, String key) {
            return new Vec3(tag.getDouble(key + "X"), tag.getDouble(key + "Y"), tag.getDouble(key + "Z"));
        }
    }

    private Map<Channel, List<BlockPos>> blocks = new EnumMap<>(Channel.class);
    private final Map<Axis, Integer> turned = new EnumMap<>(Map.of(Axis.PITCH, 0, Axis.ROLL, 0));
    private final Map<Axis, Double> followed = new EnumMap<>(Map.of(Axis.PITCH, 0.0, Axis.ROLL, 0.0));
    private final Map<Channel, double[]> reach = new EnumMap<>(Channel.class);
    private boolean fast;
    private List<Panel> panels = List.of();
    private final Map<Axis, Double> giving = new EnumMap<>(Map.of(Axis.PITCH, 0.0, Axis.ROLL, 0.0));
    private final Map<Axis, Double> trimmed = new EnumMap<>(Map.of(Axis.PITCH, Double.NaN, Axis.ROLL, Double.NaN));
    private final Map<Axis, Integer> shown = new EnumMap<>(Map.of(Axis.PITCH, 0, Axis.ROLL, 0));
    private long shownAt;

    public static Direction rest(Channel channel) {
        return channel == Channel.PITCH_DOWN ? Direction.DOWN : Direction.UP;
    }

    void wire(Map<Channel, List<BlockPos>> surfaces, List<Panel> panels) {
        blocks = new EnumMap<>(Channel.class);
        surfaces.forEach((channel, offsets) -> blocks.put(channel, List.copyOf(offsets)));
        this.panels = List.copyOf(panels);
        turned.replaceAll((axis, count) -> 0);
        reach.clear();
    }

    public List<Panel> panels() {
        return panels;
    }

    public double deflection(Axis axis) {
        return shown.get(axis) / (double) SHOWN_STEPS;
    }

    boolean showMoved(long now) {
        if (panels.isEmpty() || now - shownAt < SHOW_EVERY) {
            return false;
        }
        boolean moved = false;
        for (Axis axis : Axis.values()) {
            double steering = Mth.clamp((giving.get(axis) - trimmed.get(axis)) / FULL_SWING, -1, 1);
            int step = (int) Math.round(steering * SHOWN_STEPS);
            if (step != shown.get(axis)) {
                shown.put(axis, step);
                moved = true;
            }
        }
        if (moved) {
            shownAt = now;
        }
        return moved;
    }

    private void note(Axis axis, double gives, boolean flies) {
        giving.put(axis, gives);
        double trim = trimmed.get(axis);
        trimmed.put(axis, flies && !Double.isNaN(trim) ? trim + (gives - trim) * TRIM_SHARE : gives);
    }

    void turn(Rotation turn) {
        blocks.replaceAll((channel, offsets) -> Turning.turn(offsets, turn));
        reach.clear();
    }

    Jets fly(Level level, BlockPos origin, Direction nose, SableFlight.State state, double pitch, double roll, boolean upset) {
        if (reach.isEmpty()) {
            measure(nose);
        }
        boolean flies = flies(state, upset);
        double push = state.velocity().length() * state.air();
        return new Jets(take(level, origin, Axis.PITCH, pitch, push, flies), take(level, origin, Axis.ROLL, roll, push, flies));
    }

    void rest(Level level, BlockPos origin) {
        for (Axis axis : Axis.values()) {
            followed.put(axis, 0.0);
            note(axis, 0, false);
            if (turned.get(axis) != 0) {
                move(level, origin, axis, 0);
            }
        }
    }

    private boolean flies(SableFlight.State state, boolean upset) {
        double rotate = SkylinersConfig.AUTOPILOT_ROTATE_SPEED.get();
        double speed = state.velocity().length();
        fast = speed >= (fast ? FLY_UNTIL : FLY_FROM) * rotate;
        return fast && !upset && fitted() && SkylinersConfig.CONTROL_SURFACES.get();
    }

    private boolean fitted() {
        return blocks.values().stream().anyMatch(offsets -> !offsets.isEmpty());
    }

    private int take(Level level, BlockPos origin, Axis axis, double demand, double push, boolean flies) {
        double worth = axis.worth * push;
        double follow = followed.get(axis) + FOLLOW * ((flies ? demand : 0) - followed.get(axis));
        followed.put(axis, follow);
        int now = turned.get(axis);
        int wanted = flies && worth > 0 ? blocksFor(axis, follow / worth) : 0;
        if (Math.abs(wanted - now) >= DEADBAND || wanted == 0 && now != 0) {
            move(level, origin, axis, now + Mth.clamp(wanted - now, -MOST_PER_TICK, MOST_PER_TICK));
        }
        double gives = worth * given(axis, turned.get(axis));
        note(axis, gives, flies);
        return (int) Math.round(demand - gives);
    }

    private int blocksFor(Axis axis, double amount) {
        double[] worths = reach.getOrDefault(axis.channel(amount), new double[1]);
        int found = Arrays.binarySearch(worths, Math.abs(amount));
        int count = Math.min(found >= 0 ? found : -found - 1, worths.length - 1);
        if (axis.paired) {
            count -= count % 2;
        }
        return (int) Math.signum(amount) * count;
    }

    private double given(Axis axis, int count) {
        double[] worths = reach.getOrDefault(axis.channel(count), new double[1]);
        return Math.signum(count) * worths[Math.min(Math.abs(count), worths.length - 1)];
    }

    private void measure(Direction nose) {
        Direction right = nose.getClockWise();
        reach.clear();
        blocks.forEach((channel, offsets) -> reach.put(channel, worths(channel, offsets, right)));
    }

    private static double[] worths(Channel channel, List<BlockPos> offsets, Direction right) {
        boolean aileron = channel == Channel.ROLL_RIGHT || channel == Channel.ROLL_LEFT;
        double outermost = offsets.stream().mapToDouble(offset -> across(offset, right)).max().orElse(1);
        double[] worths = new double[offsets.size() + 1];
        for (int i = 0; i < offsets.size(); i++) {
            worths[i + 1] = worths[i] + (aileron ? across(offsets.get(i), right) / outermost : 1);
        }
        return worths;
    }

    private static double across(BlockPos offset, Direction right) {
        return Math.abs(offset.getX() * right.getStepX() + offset.getZ() * right.getStepZ());
    }

    private void move(Level level, BlockPos origin, Axis axis, int count) {
        int from = turned.get(axis);
        boolean positive = set(level, origin, axis.positive, Math.max(from, 0), Math.max(count, 0));
        boolean negative = set(level, origin, axis.negative, Math.max(-from, 0), Math.max(-count, 0));
        if (positive && negative) {
            turned.put(axis, count);
        }
    }

    private boolean set(Level level, BlockPos origin, Channel channel, int from, int to) {
        List<BlockPos> offsets = blocks.getOrDefault(channel, List.of());
        Direction facing = to > from ? rest(channel).getOpposite() : rest(channel);
        boolean loaded = true;
        for (int i = Math.min(from, to); i < Math.min(Math.max(from, to), offsets.size()); i++) {
            loaded &= face(level, origin.offset(offsets.get(i)), facing);
        }
        return loaded;
    }

    private static boolean face(Level level, BlockPos pos, Direction facing) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (SableFlight.lifts(state) && state.hasProperty(FACING) && state.getValue(FACING) != facing) {
            level.setBlock(pos, state.setValue(FACING, facing), QUIET);
        }
        return true;
    }

    void save(CompoundTag tag) {
        CompoundTag surfaces = new CompoundTag();
        blocks.forEach((channel, offsets) -> surfaces.putLongArray(channel.name(), offsets.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.put(SURFACES, surfaces);
        CompoundTag counts = new CompoundTag();
        turned.forEach((axis, count) -> counts.putInt(axis.name(), count));
        tag.put(TURNED, counts);
    }

    void load(CompoundTag tag, Rotation turn) {
        blocks = new EnumMap<>(Channel.class);
        CompoundTag surfaces = tag.getCompound(SURFACES);
        for (Channel channel : Channel.values()) {
            if (surfaces.contains(channel.name())) {
                List<BlockPos> offsets = Arrays.stream(surfaces.getLongArray(channel.name())).mapToObj(BlockPos::of).toList();
                blocks.put(channel, Turning.turn(offsets, turn));
            }
        }
        CompoundTag counts = tag.getCompound(TURNED);
        turned.replaceAll((axis, count) -> counts.getInt(axis.name()));
        reach.clear();
    }

    void saveShown(CompoundTag tag) {
        ListTag list = new ListTag();
        panels.forEach(panel -> list.add(panel.save()));
        tag.put(PANELS, list);
        tag.putIntArray(SHOWN, new int[]{shown.get(Axis.PITCH), shown.get(Axis.ROLL)});
    }

    void loadShown(CompoundTag tag) {
        if (tag.contains(PANELS)) {
            panels = tag.getList(PANELS, Tag.TAG_COMPOUND).stream().map(entry -> Panel.load((CompoundTag) entry)).toList();
        }
        int[] steps = tag.getIntArray(SHOWN);
        if (steps.length == 2) {
            shown.put(Axis.PITCH, steps[0]);
            shown.put(Axis.ROLL, steps[1]);
        }
    }
}
