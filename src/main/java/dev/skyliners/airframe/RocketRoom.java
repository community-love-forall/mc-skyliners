package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.CrewLockerBlock;
import dev.skyliners.block.CrewLockerBlockEntity;
import dev.skyliners.block.HaloLightBlock;
import dev.skyliners.block.LightTone;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

abstract class RocketRoom implements RocketPiece {
    private static final double FROM_SKIN = 2.5;
    private static final int WALKWAY = 1;
    private static final int WINDOW_FROM = 1;
    private static final int WINDOW_TO = 4;
    private static final int WINDOW_HALF = 2;
    private static final double WINDOW_CLEAR = 4;
    private static final int WAY_OUT_HALF = 1;
    private static final int LAMP_UP = 5;
    private static final double LAMPS_OUT = 5.5;
    protected static final BlockState WARM_LIGHT = SkylinersRegistry.HALO_LIGHT.get().defaultBlockState();
    protected static final BlockState NIGHT_LIGHT = SkylinersRegistry.HALO_LIGHT.get().defaultBlockState().setValue(HaloLightBlock.TONE, LightTone.COOL);
    private static final BlockState CABLE = SkylinersRegistry.LIGHT_CABLE.get().defaultBlockState();
    private static final long SCATTER_SEED = 0x526f6f6d73L;

    protected final RocketLayout layout;
    private final int story;

    RocketRoom(RocketLayout layout, int story) {
        this.layout = layout;
        this.story = story;
    }

    @Override
    public boolean wanted() {
        return layout.rooms() && layout.floors().size() > story;
    }

    protected RandomSource scatter() {
        return RandomSource.create(SCATTER_SEED + story);
    }

    protected int floor() {
        return layout.floors().get(story);
    }

    protected int top() {
        return layout.storyTop(story);
    }

    protected double wall() {
        return layout.radius() - 1;
    }

    protected boolean free(int x, int y, int z) {
        return free(x, y, z, 0);
    }

    protected boolean free(int x, int y, int z, double further) {
        if (!layout.isOpen(x, y, z) || !inRoom(x, y, z, further)) {
            return false;
        }
        return offTheWays(x, z, 0) && !beforeWindow(x, y, z);
    }

    protected boolean inRoom(int x, int y, int z, double further) {
        return layout.inFrom(x, y, z, FROM_SKIN + further);
    }

    protected static boolean offTheWays(int x, int z, int further) {
        int shaft = RocketLayout.SHAFT + WALKWAY + further;
        boolean byShaft = Math.abs(x) <= shaft && Math.abs(z) <= shaft;
        return !byShaft && !(Math.abs(x) <= WAY_OUT_HALF + further && z < 0);
    }

    protected boolean windowed() {
        return true;
    }

    protected boolean beforeWindow(int x, int y, int z) {
        if (!windowed()) {
            return false;
        }
        int up = y - floor();
        boolean inWindowRows = up >= WINDOW_FROM && up <= WINDOW_TO;
        boolean onAWay = Math.abs(x) <= WINDOW_HALF || Math.abs(z) <= WINDOW_HALF;
        return inWindowRows && onAWay && !layout.inFrom(x, y, z, WINDOW_CLEAR);
    }

    protected boolean put(int x, int y, int z, BlockState state) {
        if (!free(x, y, z)) {
            return false;
        }
        layout.set(x, y, z, state);
        return true;
    }

    protected void pendant(int x, int z, BlockState lamp) {
        int lowest = floor() + LAMP_UP;
        for (int y = lowest; y <= top(); y++) {
            if (!free(x, y, z)) {
                return;
            }
        }
        layout.set(x, lowest, z, lamp);
        for (int y = lowest + 1; y <= top(); y++) {
            layout.set(x, y, z, CABLE);
        }
    }

    protected void lightsRoundShaft() {
        for (double round = 45; round < 360; round += 90) {
            pendant(across(LAMPS_OUT, round), along(LAMPS_OUT, round), WARM_LIGHT);
        }
    }

    protected void seat(int x, int y, int z, Direction facing, DyeColor colour) {
        if (!free(x, y, z) || !free(x, y + 1, z)) {
            return;
        }
        BlockState seat = CabinSeatBlock.seat(SkylinersRegistry.BUSINESS_SEAT.get(), colour, facing);
        layout.set(x, y, z, seat);
        layout.set(x, y + 1, z, seat.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    protected void crewLocker(int x, int y, int z, Direction facing) {
        if (put(x, y, z, SkylinersRegistry.CREW_LOCKER.get().defaultBlockState().setValue(CrewLockerBlock.FACING, facing))) {
            layout.fit(new BlockPos(x, y, z), RocketRoom::stockLocker);
        }
    }

    private static void stockLocker(BlockEntity blockEntity, Rotation rotation) {
        if (blockEntity instanceof CrewLockerBlockEntity locker) {
            locker.setItem(0, new ItemStack(SkylinersRegistry.SPACE_HELMET.get()));
        }
    }

    protected boolean standing(int x, int y, int z, BlockState state) {
        BlockState under = layout.stateAt(x, y - 1, z);
        if (layout.isOpen(x, y - 1, z) || !under.getFluidState().isEmpty() || under.getBlock() instanceof CarpetBlock) {
            return false;
        }
        return put(x, y, z, state);
    }

    protected void stack(int x, int y, int z, BlockState state, int high) {
        int up = 0;
        while (up < high && standing(x, y + up, z, state)) {
            up++;
        }
    }

    protected void rug(int fromX, int fromZ, int toX, int toZ, BlockState carpet) {
        int y = floor() + 1;
        for (BlockPos at : BlockPos.betweenClosed(Math.min(fromX, toX), y, Math.min(fromZ, toZ), Math.max(fromX, toX), y, Math.max(fromZ, toZ))) {
            standing(at.getX(), y, at.getZ(), carpet);
        }
    }

    protected int corner() {
        int y = floor() + 1;
        int out = RocketQuarter.INNER;
        while (inRoom(out + 1, y, out + 1, 0)) {
            out++;
        }
        return out;
    }

    protected int reach(int along) {
        int y = floor() + 1;
        int out = RocketQuarter.INNER - 1;
        while (free(out + 1, y, along)) {
            out++;
        }
        return out;
    }

    protected static Direction facingOff(List<BlockPos> run, BlockPos at) {
        double round = roundOf(at.getX(), at.getZ());
        Direction in = inward(round);
        if (!run.contains(at.relative(in))) {
            return in;
        }
        double sin = Math.sin(Math.toRadians(round));
        double cos = Math.cos(Math.toRadians(round));
        if (in.getAxis() == Direction.Axis.X) {
            return cos > 0 ? Direction.SOUTH : Direction.NORTH;
        }
        return sin > 0 ? Direction.WEST : Direction.EAST;
    }

    protected static List<BlockPos> run(int y, double out, double from, double to) {
        int reach = (int) Math.ceil(out) + 1;
        return BlockPos.betweenClosedStream(-reach, y, -reach, reach, y, reach)
            .filter(at -> Math.abs(Math.hypot(at.getX(), at.getZ()) - out) < 0.5)
            .filter(at -> roundOf(at.getX(), at.getZ()) >= from && roundOf(at.getX(), at.getZ()) <= to)
            .map(BlockPos::immutable)
            .sorted(Comparator.comparingDouble(at -> roundOf(at.getX(), at.getZ())))
            .toList();
    }

    protected static double roundOf(int x, int z) {
        double round = Math.toDegrees(Math.atan2(x, -z));
        return round < 0 ? round + 360 : round;
    }

    protected static int across(double out, double round) {
        return nearest(out * Math.sin(Math.toRadians(round)));
    }

    protected static int along(double out, double round) {
        return nearest(-out * Math.cos(Math.toRadians(round)));
    }

    private static int nearest(double blocks) {
        return (int) (Math.signum(blocks) * Math.round(Math.abs(blocks)));
    }

    protected static Direction inward(double round) {
        double sin = Math.sin(Math.toRadians(round));
        double cos = Math.cos(Math.toRadians(round));
        if (Math.abs(sin) > Math.abs(cos)) {
            return sin > 0 ? Direction.WEST : Direction.EAST;
        }
        return cos > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    protected static Direction clockwise(double round) {
        return inward(round).getCounterClockWise();
    }
}
