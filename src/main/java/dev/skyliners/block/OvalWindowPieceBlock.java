package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class OvalWindowPieceBlock extends TransparentBlock {
    public static final int DARKEST = 3;
    public static final IntegerProperty DIM = IntegerProperty.create("dim", 0, DARKEST);
    private static final float CLEAR_PITCH = 1.5F;
    private static final float PITCH_STEP = 0.25F;
    private static final float CHIME_VOLUME = 0.5F;
    private static final int BLOCK = 16;
    public static final float PROFILE = 0.6F;
    private static final int DOME_STEP = 2;
    private static final Map<BlockState, VoxelShape> DOMES = new ConcurrentHashMap<>();

    public record Size(String name, int columns, int rows, float ovalWide, float ovalTall, float collar, float bulge, float rim,
                       float hole, float lip) {
        public static final Size ROCKET = new Size("rocket", 3, 4, 21, 29, 0.8F, 6, 2.6F, 1.2F, 1.7F);
        public static final Size PORTHOLE = new Size("porthole", 1, 1, 5.5F, 5.5F, 0.5F, 2, 1.6F, 1, 1.5F);
        private static final List<Size> NAMED = List.of(ROCKET, PORTHOLE);
        private static final int OVAL_INSET = 3;
        private static final float BULGE_PER_BLOCK = 2;
        private static final Pattern BLOCKS = Pattern.compile("([1-9])x([1-9])");

        public static Size ofBlocks(int columns, int rows) {
            if (columns == ROCKET.columns && rows == ROCKET.rows) {
                return ROCKET;
            }
            return new Size(columns + "x" + rows, columns, rows, columns * BLOCK / 2F - OVAL_INSET, rows * BLOCK / 2F - OVAL_INSET,
                ROCKET.collar, BULGE_PER_BLOCK * Math.min(columns, rows), ROCKET.rim, ROCKET.hole, ROCKET.lip);
        }

        public static Size named(String name) {
            for (Size size : NAMED) {
                if (size.name().equals(name)) {
                    return size;
                }
            }
            Matcher blocks = BLOCKS.matcher(name);
            if (!blocks.matches() || Integer.parseInt(blocks.group(1)) > ROCKET.columns || Integer.parseInt(blocks.group(2)) > ROCKET.rows) {
                throw new IllegalArgumentException("No oval window is sized " + name);
            }
            return ofBlocks(Integer.parseInt(blocks.group(1)), Integer.parseInt(blocks.group(2)));
        }

        public int pieces() {
            return columns * rows;
        }

        int edge() {
            return 2 * (columns + rows);
        }

        int keeperColumn() {
            return columns / 2;
        }

        int keeperRow() {
            return rows - 1;
        }

        double domeHeight(double right, double down) {
            double within = 1 - (right / ovalWide) * (right / ovalWide) - (down / ovalTall) * (down / ovalTall);
            return within <= 0 ? 0 : collar + bulge * Math.pow(within, PROFILE);
        }

        double highestOver(double fromLeft, double fromTop) {
            double right = nearestZero(fromLeft - columns * BLOCK / 2.0, fromLeft + DOME_STEP - columns * BLOCK / 2.0);
            double down = nearestZero(fromTop - rows * BLOCK / 2.0, fromTop + DOME_STEP - rows * BLOCK / 2.0);
            return domeHeight(right, down);
        }
    }

    private final Size size;

    protected OvalWindowPieceBlock(Properties properties, Size size) {
        super(properties);
        this.size = size;
    }

    public Size size(BlockState piece) {
        return size;
    }

    protected List<BlockState> sizes(BlockState piece) {
        return List.of(piece);
    }

    @Nullable
    protected abstract IntegerProperty columnProperty();

    @Nullable
    protected abstract IntegerProperty rowProperty();

    public int column(BlockState piece) {
        IntegerProperty column = columnProperty();
        return column == null ? 0 : piece.getValue(column);
    }

    public int row(BlockState piece) {
        IntegerProperty row = rowProperty();
        return row == null ? 0 : piece.getValue(row);
    }

    public BlockState at(BlockState piece, int column, int row) {
        IntegerProperty columns = columnProperty();
        IntegerProperty rows = rowProperty();
        BlockState placed = columns == null ? piece : piece.setValue(columns, column);
        return rows == null ? placed : placed.setValue(rows, row);
    }

    protected BlockState mirrored(BlockState piece) {
        return at(piece, size(piece).columns() - 1 - column(piece), row(piece));
    }

    public abstract Direction out(BlockState piece);

    public abstract Direction up(BlockState piece);

    public abstract boolean setByHand(BlockState piece);

    public Direction left(BlockState piece) {
        return left(out(piece), up(piece));
    }

    private static Direction left(Direction out, Direction up) {
        return Direction.getNearest(out.getStepY() * up.getStepZ() - out.getStepZ() * up.getStepY(),
            out.getStepZ() * up.getStepX() - out.getStepX() * up.getStepZ(), out.getStepX() * up.getStepY() - out.getStepY() * up.getStepX());
    }

    protected VoxelShape solidWithDome(BlockState piece) {
        return DOMES.computeIfAbsent(piece, state -> solidOver(size(state), out(state), up(state), column(state), row(state)));
    }

    private static VoxelShape solidOver(Size size, Direction out, Direction up, int column, int row) {
        Direction[] ways = {left(out, up).getOpposite(), up.getOpposite(), out};
        int squares = BLOCK / DOME_STEP;
        List<VoxelShape> steps = new ArrayList<>();
        for (int square = 0; square < squares * squares; square++) {
            int across = square % squares * DOME_STEP;
            int down = square / squares * DOME_STEP;
            double height = Math.ceil(size.highestOver(column * BLOCK + across, row * BLOCK + down));
            if (height > 0) {
                steps.add(box(ways, new double[]{across, down, BLOCK}, new double[]{across + DOME_STEP, down + DOME_STEP, BLOCK + height}));
            }
        }
        return Shapes.or(Shapes.block(), steps.toArray(VoxelShape[]::new));
    }

    private static double nearestZero(double from, double to) {
        return Math.max(from, Math.min(to, 0));
    }

    private static VoxelShape box(Direction[] ways, double[] from, double[] to) {
        double[] min = new double[Direction.Axis.values().length];
        double[] max = new double[Direction.Axis.values().length];
        for (int i = 0; i < ways.length; i++) {
            int axis = ways[i].getAxis().ordinal();
            boolean positive = ways[i].getAxisDirection() == Direction.AxisDirection.POSITIVE;
            min[axis] = positive ? from[i] : BLOCK - to[i];
            max[axis] = positive ? to[i] : BLOCK - from[i];
        }
        return Block.box(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    public BlockPos pieceAt(BlockPos pos, BlockState piece, int column, int row) {
        return pos.relative(left(piece), column(piece) - column).relative(up(piece), row(piece) - row);
    }

    @Nullable
    protected static BlockState bestFit(BlockPlaceContext context, List<BlockState> ways) {
        BlockState best = null;
        int bestWalled = 0;
        int bestEdge = 1;
        for (BlockState piece : candidates(ways)) {
            int walled = window(piece).fit(context, piece);
            int edge = window(piece).size(piece).edge();
            if (walled >= 0 && (best == null || walled * bestEdge > bestWalled * edge)) {
                best = piece;
                bestWalled = walled;
                bestEdge = edge;
            }
        }
        return best;
    }

    private static List<BlockState> candidates(List<BlockState> ways) {
        int sizes = ways.stream().mapToInt(way -> window(way).sizes(way).size()).max().orElse(0);
        return IntStream.range(0, sizes).boxed().flatMap(rank -> sized(ways, rank).stream()).flatMap(OvalWindowPieceBlock::spots).toList();
    }

    private static List<BlockState> sized(List<BlockState> ways, int rank) {
        return ways.stream().map(way -> window(way).sizes(way)).filter(sizes -> rank < sizes.size()).map(sizes -> sizes.get(rank)).toList();
    }

    private static OvalWindowPieceBlock window(BlockState piece) {
        return (OvalWindowPieceBlock) piece.getBlock();
    }

    private static Stream<BlockState> spots(BlockState way) {
        OvalWindowPieceBlock window = window(way);
        Size size = window.size(way);
        int columns = size.columns();
        return IntStream.range(0, size.pieces())
            .mapToObj(spot -> window.at(way, (columns / 2 + spot) % columns, size.rows() - 1 - spot / columns));
    }

    private int fit(BlockPlaceContext context, BlockState piece) {
        Level level = context.getLevel();
        Size size = size(piece);
        int walled = 0;
        for (int i = 0; i < size.pieces(); i++) {
            BlockPos at = pieceAt(context.getClickedPos(), piece, i % size.columns(), i / size.columns());
            if (level.isOutsideBuildHeight(at) || !level.getWorldBorder().isWithinBounds(at) || !level.getBlockState(at).canBeReplaced(context)
                || !level.isUnobstructed(null, Shapes.block().move(at.getX(), at.getY(), at.getZ()))) {
                return -1;
            }
            walled += walled(level, at, at(piece, i % size.columns(), i / size.columns()));
        }
        return walled;
    }

    private int walled(Level level, BlockPos pos, BlockState piece) {
        Direction.Axis through = out(piece).getAxis();
        int walled = 0;
        for (Direction way : Direction.values()) {
            if (way.getAxis() != through && beside(piece, way) == null && !level.getBlockState(pos.relative(way)).canBeReplaced()) {
                walled++;
            }
        }
        return walled;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || !setByHand(state)) {
            return;
        }
        Size size = size(state);
        for (int i = 0; i < size.pieces(); i++) {
            BlockPos at = pieceAt(pos, state, i % size.columns(), i / size.columns());
            if (!at.equals(pos)) {
                level.setBlock(at, at(state, i % size.columns(), i / size.columns()), Block.UPDATE_ALL);
            }
        }
    }

    @Nullable
    private BlockState beside(BlockState piece, Direction way) {
        if (way.getAxis() == out(piece).getAxis()) {
            return null;
        }
        Direction left = left(piece);
        Direction up = up(piece);
        int column = column(piece) + (way == left ? -1 : way == left.getOpposite() ? 1 : 0);
        int row = row(piece) + (way == up ? -1 : way == up.getOpposite() ? 1 : 0);
        Size size = size(piece);
        boolean inside = column >= 0 && column < size.columns() && row >= 0 && row < size.rows();
        return inside ? at(piece, column, row) : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        BlockState expected = setByHand(state) ? beside(state, direction) : null;
        if (expected != null && (!neighbour.is(this) || neighbour.setValue(DIM, 0) != expected.setValue(DIM, 0))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos keeper = pieceAt(pos, state, size(state).keeperColumn(), size(state).keeperRow());
        if (!level.isClientSide && player.isCreative() && setByHand(state) && !keeper.equals(pos) && level.getBlockState(keeper).is(this)) {
            level.setBlock(keeper, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!onGlass(state, pos, hit.getLocation())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        List<BlockPos> window = dim(level, pos, state);
        if (player instanceof ServerPlayer user) {
            window.forEach(at -> user.connection.send(new ClientboundBlockUpdatePacket(level, at)));
        }
        return InteractionResult.CONSUME;
    }

    public boolean onGlass(BlockState piece, BlockPos pos, Vec3 point) {
        Size size = size(piece);
        double fromLeft = (column(piece) + across(point, pos, left(piece).getOpposite())) * BLOCK;
        double fromTop = (row(piece) + across(point, pos, up(piece).getOpposite())) * BLOCK;
        return size.domeHeight(fromLeft - size.columns() * BLOCK / 2.0, fromTop - size.rows() * BLOCK / 2.0) > 0;
    }

    private static double across(Vec3 point, BlockPos pos, Direction way) {
        double inBlock = point.get(way.getAxis()) - pos.get(way.getAxis());
        return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? inBlock : 1 - inBlock;
    }

    private List<BlockPos> dim(Level level, BlockPos pos, BlockState state) {
        int dim = (state.getValue(DIM) + 1) % (DARKEST + 1);
        List<BlockPos> window = JoinedBlocks.from(level, pos, size(state).pieces(), this::sameWindow);
        for (BlockPos at : window) {
            level.setBlock(at, level.getBlockState(at).setValue(DIM, dim), Block.UPDATE_ALL);
        }
        chime(level, pos, dim);
        return window;
    }

    public static void dimWithin(Level level, BoundingBox box, int dim) {
        for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            dimPiece(level, at.immutable(), dim);
        }
    }

    private static void dimPiece(Level level, BlockPos at, int dim) {
        if (!level.isLoaded(at)) {
            return;
        }
        BlockState state = level.getBlockState(at);
        if (state.hasProperty(DIM) && state.getValue(DIM) != dim) {
            level.setBlock(at, state.setValue(DIM, dim), Block.UPDATE_ALL);
        }
    }

    public static void chime(Level level, BlockPos pos, int dim) {
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, CHIME_VOLUME, chimePitch(dim));
    }

    public static float chimePitch(int dim) {
        return CLEAR_PITCH - PITCH_STEP * dim;
    }

    private boolean sameWindow(BlockState piece, Direction way, BlockState neighbor) {
        if (!neighbor.is(this) || out(neighbor) != out(piece) || up(neighbor) != up(piece) || !size(neighbor).equals(size(piece))) {
            return false;
        }
        int columns = Math.abs(column(neighbor) - column(piece));
        int rows = Math.abs(row(neighbor) - row(piece));
        return way.getAxis() == up(piece).getAxis() ? columns == 0 && rows == 1 : rows == 0 && columns == 1;
    }
}
