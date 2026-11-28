package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CabinArchBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<CabinArchBlock> CODEC = simpleCodec(CabinArchBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final BooleanProperty WHOLE = BooleanProperty.create("whole");
    public static final int BAND = 6;
    public static final int JAMB_ROWS = 3;
    private static final int NARROW = 1;
    private static final int WIDE = 2;
    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Part.class);

    static {
        for (Part part : Part.values()) {
            SHAPES.put(part, TurnedShapes.of(part.shapeFacingNorth()));
        }
    }

    public enum Part implements StringRepresentable {
        JAMB(0, 0, 0),
        NARROW_1_1(1, 1, 1), NARROW_2_1(1, 2, 1), NARROW_0_2(1, 0, 2), NARROW_1_2(1, 1, 2), NARROW_2_2(1, 2, 2),
        WIDE_2_1(2, 2, 1), WIDE_3_1(2, 3, 1), WIDE_2_2(2, 2, 2), WIDE_3_2(2, 3, 2), WIDE_0_3(2, 0, 3), WIDE_1_3(2, 1, 3),
        WIDE_2_3(2, 2, 3);

        private final int span;
        private final int out;
        private final int over;

        Part(int span, int out, int over) {
            this.span = span;
            this.out = out;
            this.over = over;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public int span() {
            return span;
        }

        public int out() {
            return out;
        }

        public int over() {
            return over;
        }

        boolean crown() {
            return this != JAMB && out == 0;
        }

        boolean springer() {
            return this != JAMB && out == span + 1 && over == 1;
        }

        private VoxelShape shapeFacingNorth() {
            if (this == JAMB) {
                return Shapes.block();
            }
            VoxelShape shape = Shapes.empty();
            for (int across = 0; across < 16; across++) {
                for (int up = 0; up < 16; up++) {
                    if (fromMiddle(16 * out - 8 + across + 0.5, 16 * (over - 1) + up + 0.5) >= radius(span)) {
                        shape = Shapes.joinUnoptimized(shape, Block.box(0, up, 15 - across, 16, up + 1, 16 - across), BooleanOp.OR);
                    }
                }
            }
            return shape.optimize();
        }
    }

    private record Archway(BlockPos sill, Direction right, int span) {
        BlockPos at(int x, int over) {
            return sill.relative(right, x).above(JAMB_ROWS - 1 + over);
        }

        Map<BlockPos, BlockState> blocks(BlockState piece) {
            Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
            for (int x = -span - 1; x <= span + 1; x++) {
                column(blocks, piece, x);
            }
            return blocks;
        }

        private void column(Map<BlockPos, BlockState> blocks, BlockState piece, int x) {
            for (int over = 1 - JAMB_ROWS; over <= rows(span); over++) {
                BlockState block = blockAt(piece, x, over);
                if (block != null) {
                    blocks.put(at(x, over), block);
                }
            }
        }

        @Nullable
        private BlockState blockAt(BlockState piece, int x, int over) {
            Part part = pieceAt(span, Math.abs(x), over);
            if (part != null) {
                return piece.setValue(PART, part).setValue(FACING, x < 0 ? right.getOpposite() : right).setValue(WHOLE, true);
            }
            boolean open = over <= 0 || openAt(span, Math.abs(x), over);
            return open ? null : SkylinersRegistry.CABIN_PARTITION.get().defaultBlockState();
        }
    }

    public CabinArchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(PART, Part.NARROW_0_2).setValue(WHOLE, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, WHOLE);
    }

    public static int radius(int span) {
        return 16 * span + 8;
    }

    public static int rows(int span) {
        return (radius(span) + BAND + 15) / 16;
    }

    private static double fromMiddle(double u, double v) {
        return v >= 0 ? Math.hypot(u, v) : Math.abs(u);
    }

    @Nullable
    public static Part pieceAt(int span, int out, int over) {
        if (over <= 0) {
            return out == span + 1 ? Part.JAMB : null;
        }
        for (Part part : Part.values()) {
            if (part.span == span && part.out == out && part.over == over) {
                return part;
            }
        }
        return null;
    }

    public static boolean openAt(int span, int out, int over) {
        return over >= 1 && fromMiddle(16 * out + 7.5, 16 * over - 0.5) < radius(span);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        if (isPiece(context.getItemInHand())) {
            return defaultBlockState().setValue(FACING, context.isSecondaryUseActive() ? look.getCounterClockWise() : look.getClockWise());
        }
        Archway archway = putUp(context.getClickedPos(), look.getClockWise(), context.isSecondaryUseActive());
        Map<BlockPos, BlockState> blocks = archway.blocks(defaultBlockState());
        return roomFor(blocks, context) ? blocks.get(context.getClickedPos()) : null;
    }

    private static boolean isPiece(ItemStack stack) {
        return !stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).isEmpty();
    }

    private static Archway putUp(BlockPos foot, Direction right, boolean wide) {
        int span = wide ? WIDE : NARROW;
        return new Archway(foot.relative(right, span + 1), right, span);
    }

    private static boolean roomFor(Map<BlockPos, BlockState> blocks, BlockPlaceContext context) {
        Level level = context.getLevel();
        CollisionContext nobody = context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer());
        for (Map.Entry<BlockPos, BlockState> block : blocks.entrySet()) {
            BlockPos at = block.getKey();
            boolean inWorld = !level.isOutsideBuildHeight(at) && level.getWorldBorder().isWithinBounds(at);
            if (!inWorld || !level.getBlockState(at).canBeReplaced(context) || !level.isUnobstructed(block.getValue(), at, nobody)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide || !state.getValue(WHOLE) || state.getValue(PART) != Part.JAMB) {
            return;
        }
        boolean wide = placer instanceof Player player && player.isSecondaryUseActive();
        Archway archway = putUp(pos, state.getValue(FACING).getOpposite(), wide);
        for (Map.Entry<BlockPos, BlockState> block : archway.blocks(defaultBlockState()).entrySet()) {
            if (!block.getKey().equals(pos)) {
                level.setBlock(block.getKey(), block.getValue(), Block.UPDATE_ALL);
            }
        }
    }

    @Nullable
    private Archway archwayOf(BlockGetter level, BlockPos pos, BlockState state) {
        Part part = state.getValue(PART);
        Direction side = state.getValue(FACING);
        if (part != Part.JAMB) {
            return new Archway(pos.relative(side, -part.out).below(part.over + JAMB_ROWS - 1), side, part.span);
        }
        for (int up = 1; up <= JAMB_ROWS; up++) {
            BlockState above = level.getBlockState(pos.above(up));
            if (!carriesOn(above, side)) {
                return null;
            }
            Part springer = above.getValue(PART);
            if (springer.springer()) {
                return new Archway(pos.relative(side, -(springer.span + 1)).above(up - JAMB_ROWS), side, springer.span);
            }
        }
        return null;
    }

    private boolean carriesOn(BlockState above, Direction side) {
        if (!above.is(this) || !above.getValue(WHOLE) || above.getValue(FACING) != side) {
            return false;
        }
        return above.getValue(PART) == Part.JAMB || above.getValue(PART).springer();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WHOLE) && !standsWith(state, direction, neighbour, level, pos, neighbourPos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    private boolean standsWith(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(PART) == Part.JAMB && direction == Direction.UP) {
            return carriesOn(neighbour, state.getValue(FACING));
        }
        Archway archway = archwayOf(level, pos, state);
        BlockState expected = archway == null ? null : archway.blocks(defaultBlockState()).get(neighbourPos);
        return expected == null || !expected.is(this) || samePiece(neighbour, expected);
    }

    private boolean samePiece(BlockState block, BlockState expected) {
        if (!block.is(this) || !block.getValue(WHOLE) || block.getValue(PART) != expected.getValue(PART)) {
            return false;
        }
        Direction facing = block.getValue(FACING);
        return expected.getValue(PART).crown() ? facing.getAxis() == expected.getValue(FACING).getAxis() : facing == expected.getValue(FACING);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        Archway archway = state.getValue(WHOLE) ? archwayOf(level, pos, state) : null;
        if (!level.isClientSide && player.isCreative() && archway != null) {
            BlockPos crown = archway.at(0, rows(archway.span()));
            if (!crown.equals(pos) && samePiece(level.getBlockState(crown), archway.blocks(defaultBlockState()).get(crown))) {
                level.setBlock(crown, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (state.getValue(WHOLE) && state.getValue(PART).crown() && !newState.is(this)) {
            takeDownPanels(level, archwayOf(level, pos, state));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private void takeDownPanels(Level level, Archway archway) {
        for (Map.Entry<BlockPos, BlockState> block : archway.blocks(defaultBlockState()).entrySet()) {
            if (!block.getValue().is(this) && level.getBlockState(block.getKey()).is(block.getValue().getBlock())) {
                level.removeBlock(block.getKey(), false);
            }
        }
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (!state.getValue(WHOLE)) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(PART, state.getValue(PART)));
        }
        return stack;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        return carriesWallOn(state, adjacent, direction) || super.skipRendering(state, adjacent, direction);
    }

    private boolean carriesWallOn(BlockState state, BlockState adjacent, Direction direction) {
        if (!adjacent.is(this)) {
            return false;
        }
        Part part = state.getValue(PART);
        Part other = adjacent.getValue(PART);
        Direction side = state.getValue(FACING);
        Direction otherSide = adjacent.getValue(FACING);
        if (part == Part.JAMB || other == Part.JAMB) {
            boolean up = direction == Direction.UP;
            return side == otherSide && direction.getAxis().isVertical() && columnRunsOn(up ? part : other, up ? other : part);
        }
        int middleX = direction.getStepX() + side.getStepX() * part.out - otherSide.getStepX() * other.out;
        int middleZ = direction.getStepZ() + side.getStepZ() * part.out - otherSide.getStepZ() * other.out;
        int springing = direction.getStepY() + part.over - other.over;
        return side.getAxis() == otherSide.getAxis() && part.span == other.span && middleX == 0 && middleZ == 0 && springing == 0;
    }

    private static boolean columnRunsOn(Part under, Part over) {
        return under == Part.JAMB && (over == Part.JAMB || over.springer());
    }
}
