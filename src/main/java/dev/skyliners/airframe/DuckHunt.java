package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CargoNetBlock;
import dev.skyliners.block.CockpitGlassBlock;
import dev.skyliners.block.CrewLockerBlock;
import dev.skyliners.block.GiantRubberDuckBlock;
import dev.skyliners.block.LavatoryBasinBlock;
import dev.skyliners.block.PoolStepsBlock;
import dev.skyliners.block.RubberDuckBlock;
import dev.skyliners.block.RubberDuckBlockEntity;
import dev.skyliners.block.SuitcaseBlock;
import dev.skyliners.block.VacuumToiletBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

final class DuckHunt {
    private static final int POOL_HEADROOM = 3;
    private static final List<Direction> GIANT_FACINGS = List.of(Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.NORTH);

    private final AirframeLayout layout;
    private final int floor;

    DuckHunt(AirframeLayout layout) {
        this.layout = layout;
        this.floor = layout.floorY();
    }

    private record Spot(BlockPos pos, Direction facing, boolean perched) {
        Spot(BlockPos pos, Direction facing) {
            this(pos, facing, false);
        }
    }

    void apply() {
        List<Spot> hidden = new ArrayList<>();
        hide(1, flightDeck(), hidden);
        hide(2, washroom(), hidden);
        hide(3, ballPit(), hidden);
        hide(4, luggage(), hidden);
        hide(5, pool(), hidden);
        Spot giant = giant();
        UUID hunt = UUID.randomUUID();
        for (Spot duck : hidden) {
            RubberDuckBlockEntity.GiantSpot seen = giant == null ? null : seenFrom(duck, giant);
            layout.fittings().put(duck.pos(), (blockEntity, rotation) -> {
                if (blockEntity instanceof RubberDuckBlockEntity hiddenDuck) {
                    hiddenDuck.hide(hunt, hidden.size(), seen);
                }
            });
        }
    }

    private void hide(int duck, @Nullable Spot spot, List<Spot> hidden) {
        if (spot == null) {
            return;
        }
        BlockPos at = spot.pos();
        layout.fittings().remove(at);
        boolean afloat = layout.stateAt(at.getX(), at.getY(), at.getZ()).is(Blocks.WATER);
        layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.RUBBER_DUCK.get().defaultBlockState()
            .setValue(RubberDuckBlock.FACING, spot.facing())
            .setValue(RubberDuckBlock.DUCK, duck)
            .setValue(RubberDuckBlock.WATERLOGGED, afloat)
            .setValue(RubberDuckBlock.PERCHED, spot.perched()));
        hidden.add(spot);
    }

    private static RubberDuckBlockEntity.GiantSpot seenFrom(Spot duck, Spot giant) {
        BlockPos away = giant.pos().subtract(duck.pos());
        Direction ahead = duck.facing();
        Direction right = ahead.getClockWise();
        int turns = 0;
        for (Direction facing = ahead; facing != giant.facing(); facing = facing.getClockWise()) {
            turns++;
        }
        return new RubberDuckBlockEntity.GiantSpot(away.getX() * right.getStepX() + away.getZ() * right.getStepZ(), away.getY(),
            away.getX() * ahead.getStepX() + away.getZ() * ahead.getStepZ(), turns);
    }

    @Nullable
    private Spot giant() {
        int from = (int) Math.ceil(CabinFitOut.POOL[0] * layout.scale());
        int to = (int) Math.floor(CabinFitOut.POOL[1] * layout.scale());
        List<BlockPos> water = where(state -> state.is(Blocks.WATER)).stream()
            .filter(pos -> pos.getY() == floor && pos.getZ() >= from && pos.getZ() <= to)
            .toList();
        if (water.isEmpty()) {
            return null;
        }
        double middleX = water.stream().mapToInt(BlockPos::getX).average().orElseThrow();
        double middleZ = water.stream().mapToInt(BlockPos::getZ).average().orElseThrow();
        List<BlockPos> springboards = where(state -> state.is(SkylinersRegistry.SPRINGBOARD.get()));
        List<Spot> fits = new ArrayList<>();
        for (BlockPos origin : water) {
            for (Direction facing : GIANT_FACINGS) {
                if (giantFits(origin, facing, springboards)) {
                    fits.add(new Spot(origin, facing));
                }
            }
        }
        return fits.stream()
            .min(Comparator.comparingDouble((Spot spot) -> Math.pow(spot.pos().getX() - middleX, 2) + Math.pow(spot.pos().getZ() - middleZ, 2))
                .thenComparingInt(spot -> GIANT_FACINGS.indexOf(spot.facing())))
            .orElse(null);
    }

    private boolean giantFits(BlockPos origin, Direction facing, List<BlockPos> springboards) {
        for (int part : GiantRubberDuckBlock.solidParts()) {
            BlockPos pos = origin.offset(GiantRubberDuckBlock.offset(part, facing));
            boolean afloat = pos.getY() == origin.getY() ? layout.stateAt(pos.getX(), pos.getY(), pos.getZ()).is(Blocks.WATER) : open(pos);
            if (!afloat || besideSteps(pos) || besideDuck(pos) || nearAny(pos, springboards)) {
                return false;
            }
        }
        return true;
    }

    private boolean besideDuck(BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (layout.stateAt(pos.getX() + x, pos.getY(), pos.getZ() + z).is(SkylinersRegistry.RUBBER_DUCK.get())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean nearAny(BlockPos pos, List<BlockPos> others) {
        return others.stream().anyMatch(other -> Math.abs(other.getX() - pos.getX()) <= 1 && Math.abs(other.getZ() - pos.getZ()) <= 1);
    }

    @Nullable
    private Spot flightDeck() {
        Spot onLocker = onLocker();
        return onLocker != null ? onLocker : glareshield();
    }

    @Nullable
    private Spot onLocker() {
        return where(state -> state.is(SkylinersRegistry.CREW_LOCKER.get())).stream()
            .filter(pos -> open(pos.above()))
            .min(Comparator.comparingInt(BlockPos::getX))
            .map(pos -> new Spot(pos.above(), layout.stateAt(pos.getX(), pos.getY(), pos.getZ()).getValue(CrewLockerBlock.FACING), true))
            .orElse(null);
    }

    @Nullable
    private Spot glareshield() {
        List<BlockPos> levers = where(state -> state.is(SkylinersRegistry.THRUST_LEVER.get()));
        if (levers.isEmpty()) {
            return null;
        }
        int deckRow = levers.getFirst().getY();
        int pedestal = levers.stream().mapToInt(BlockPos::getZ).min().orElseThrow();
        return layout.cells().keySet().stream()
            .filter(pos -> pos.getY() > deckRow && pos.getZ() < pedestal - 1 && open(pos) && open(pos.south()) && panelTop(pos.below()))
            .min(Comparator.comparingInt((BlockPos pos) -> -pos.getZ())
                .thenComparingInt(pos -> -pos.getY())
                .thenComparingInt(pos -> fromMiddle(pos.getX())))
            .map(pos -> new Spot(pos, Direction.SOUTH))
            .orElse(null);
    }

    private boolean panelTop(BlockPos pos) {
        BlockState state = layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
        AirframePalette palette = layout.palette();
        return !state.isAir() && !(state.getBlock() instanceof EntityBlock) && !(state.getBlock() instanceof CockpitGlassBlock)
            && !state.is(palette.hull().getBlock()) && !state.is(palette.light().getBlock()) && !state.is(palette.floor().getBlock())
            && flatTop(state);
    }

    @Nullable
    private Spot washroom() {
        int doors = (int) Math.round(AirframeShape.PASSENGER_DOORS[0] * layout.scale());
        BlockPos basin = where(LavatoryBasinBlock::isBasin).stream()
            .filter(pos -> pos.getY() > floor + 1 && pos.getZ() < doors)
            .min(Comparator.comparingInt(BlockPos::getZ))
            .orElse(null);
        if (basin == null) {
            return null;
        }
        int outboard = basin.getX() > 0 ? 1 : -1;
        for (BlockPos spot : new BlockPos[]{basin.east(outboard), basin.south(), basin.east(outboard).south()}) {
            if (open(spot) && flatTop(layout.stateAt(spot.getX(), spot.getY() - 1, spot.getZ())) && !beforeToilet(spot)) {
                return new Spot(spot, Direction.SOUTH);
            }
        }
        return null;
    }

    private boolean beforeToilet(BlockPos spot) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = spot.relative(side);
            BlockState there = layout.stateAt(next.getX(), next.getY(), next.getZ());
            if (there.is(SkylinersRegistry.VACUUM_TOILET.get()) && there.getValue(VacuumToiletBlock.FACING) == side.getOpposite()) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private Spot ballPit() {
        Map<BlockPos, Integer> tops = new HashMap<>();
        for (BlockPos ball : where(state -> state.is(SkylinersRegistry.BALL_PIT.get()))) {
            tops.merge(new BlockPos(ball.getX(), 0, ball.getZ()), ball.getY(), Math::max);
        }
        if (tops.isEmpty()) {
            return null;
        }
        IntSummaryStatistics stations = tops.keySet().stream().mapToInt(BlockPos::getZ).summaryStatistics();
        int middle = (stations.getMin() + stations.getMax()) / 2;
        return tops.entrySet().stream()
            .map(this::topOfBalls)
            .min(Comparator.comparingInt((BlockPos pos) -> open(pos) ? 0 : 1)
                .thenComparingInt(pos -> fromMiddle(pos.getX()))
                .thenComparingInt(pos -> Math.abs(pos.getZ() - middle)))
            .map(pos -> new Spot(pos, Direction.NORTH))
            .orElse(null);
    }

    private BlockPos topOfBalls(Map.Entry<BlockPos, Integer> column) {
        BlockPos top = column.getKey().atY(column.getValue());
        return open(top.above()) ? top.above() : top;
    }

    @Nullable
    private Spot luggage() {
        List<BlockPos> luggage = where(state -> state.getBlock() instanceof SuitcaseBlock suitcase && !suitcase.golden()
            || state.is(SkylinersRegistry.CARGO_CRATE.get()));
        List<BlockPos> spots = luggage.stream().map(BlockPos::above).filter(pos -> pos.getY() < floor && open(pos) && seenFromWalkway(pos)).toList();
        if (spots.isEmpty()) {
            spots = luggage.stream().filter(pos -> pos.getY() == floor - 1 && seenFromWalkway(pos)).toList();
        }
        if (spots.isEmpty()) {
            return null;
        }
        IntSummaryStatistics stations = spots.stream().mapToInt(BlockPos::getZ).summaryStatistics();
        int middle = (stations.getMin() + stations.getMax()) / 2;
        return spots.stream()
            .min(Comparator.comparingInt((BlockPos pos) -> pos.getX() > 0 ? 0 : 1)
                .thenComparingInt(pos -> Math.abs(pos.getZ() - middle))
                .thenComparingInt(BlockPos::getY)
                .thenComparingInt(pos -> Math.abs(pos.getX())))
            .map(pos -> new Spot(pos, pos.getX() > 0 ? Direction.WEST : Direction.EAST))
            .orElse(null);
    }

    @Nullable
    private Spot pool() {
        List<BlockPos> springboards = where(state -> state.is(SkylinersRegistry.SPRINGBOARD.get()));
        int from = (int) Math.ceil(CabinFitOut.POOL[0] * layout.scale());
        int to = (int) Math.floor(CabinFitOut.POOL[1] * layout.scale());
        return where(state -> state.is(Blocks.WATER)).stream()
            .filter(pos -> pos.getY() == floor && pos.getZ() >= from && pos.getZ() <= to && headroom(pos, POOL_HEADROOM) && !besideSteps(pos)
                && !nearAny(pos, springboards))
            .min(Comparator.comparingInt((BlockPos pos) -> -pos.getZ()).thenComparingInt(pos -> fromMiddle(pos.getX())))
            .map(pos -> new Spot(pos, Direction.SOUTH))
            .orElse(null);
    }

    private boolean seenFromWalkway(BlockPos pos) {
        BlockPos toward = pos.east(pos.getX() > 0 ? -1 : 1);
        return pos.getX() != 0 && (open(toward) || CargoNetBlock.isNet(layout.stateAt(toward.getX(), toward.getY(), toward.getZ())));
    }

    private boolean headroom(BlockPos pos, int rows) {
        for (int up = 1; up <= rows; up++) {
            if (!open(pos.above(up))) {
                return false;
            }
        }
        return true;
    }

    private boolean besideSteps(BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(side);
            if (layout.stateAt(next.getX(), next.getY(), next.getZ()).getBlock() instanceof PoolStepsBlock) {
                return true;
            }
        }
        return false;
    }

    private List<BlockPos> where(Predicate<BlockState> test) {
        return layout.cells().entrySet().stream().filter(cell -> test.test(cell.getValue())).map(Map.Entry::getKey).toList();
    }

    private boolean open(BlockPos pos) {
        return layout.isOpen(pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean flatTop(BlockState state) {
        return Block.isFaceFull(state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), Direction.UP);
    }

    private static int fromMiddle(int x) {
        return 2 * Math.abs(x) + (x > 0 ? 1 : 0);
    }
}
