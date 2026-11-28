package dev.skyliners.block;

import com.google.common.collect.ImmutableMap;
import com.mojang.serialization.MapCodec;
import dev.skyliners.cabin.CurtainParting;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CurtainBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<CurtainBlock> CODEC = simpleCodec(CurtainBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    private static final int MOST_PIECES = 1024;
    private static final int TICKS_PER_COLUMN = 2;
    private static final double CLOTH_FRONT = 6.5;
    private static final double CLOTH_BACK = 9.5;
    private static final double HEM = 1;
    private static final double RAIL_BOTTOM = 14;
    private static final double RAIL_FRONT = 7;
    private static final double RAIL_BACK = 9;
    private static final double BUNCH_WIDTH = 4.5;
    private static final double BUNCH_FRONT = 5.5;
    private static final double BUNCH_BACK = 10.5;

    private final ImmutableMap<BlockState, VoxelShape> shapes;

    public CurtainBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(LEFT, false)
            .setValue(RIGHT, false).setValue(UP, false).setValue(DOWN, false).setValue(COLOR, DyeColor.WHITE));
        shapes = getShapeForEachState(CurtainBlock::outline);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, LEFT, RIGHT, UP, DOWN, COLOR);
    }

    public static boolean isCurtain(BlockState state) {
        return state.getBlock() instanceof CurtainBlock;
    }

    public static int tint(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        return state.getValue(COLOR).getTextureDiffuseColor();
    }

    public static int itemTint(ItemStack stack, int tintIndex) {
        DyeColor color = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(COLOR);
        return (color != null ? color : DyeColor.WHITE).getTextureDiffuseColor();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (state.getValue(COLOR) != DyeColor.WHITE) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, state.getValue(COLOR)));
        }
        return stack;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level instanceof ServerLevel server && entity instanceof LivingEntity && !entity.isSpectator()) {
            CurtainParting.walkedInto(server, pos.immutable(), state);
        }
    }

    public static Direction leftOf(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static BlockState joinedTo(BlockState piece, BlockState left, BlockState right, BlockState above, BlockState below) {
        return piece.setValue(LEFT, sameCurtain(piece, left)).setValue(RIGHT, sameCurtain(piece, right))
            .setValue(UP, sameCurtain(piece, above)).setValue(DOWN, sameCurtain(piece, below));
    }

    private static boolean sameCurtain(BlockState piece, BlockState neighbor) {
        return isCurtain(neighbor) && neighbor.getValue(FACING) == piece.getValue(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockState piece = defaultBlockState().setValue(FACING, facing);
        Direction clicked = context.getClickedFace().getOpposite();
        for (Direction way : new Direction[]{clicked, Direction.UP, Direction.DOWN, leftOf(facing), leftOf(facing).getOpposite()}) {
            BlockState next = level.getBlockState(pos.relative(way));
            if (isCurtain(next) && inPlane(next.getValue(FACING), way)) {
                piece = piece.setValue(FACING, next.getValue(FACING)).setValue(OPEN, next.getValue(OPEN)).setValue(COLOR, next.getValue(COLOR));
                break;
            }
        }
        return joinedTo(piece, level.getBlockState(pos.relative(leftOf(piece.getValue(FACING)))),
            level.getBlockState(pos.relative(leftOf(piece.getValue(FACING)).getOpposite())), level.getBlockState(pos.above()),
            level.getBlockState(pos.below()));
    }

    private static boolean inPlane(Direction facing, Direction way) {
        return way.getAxis() != facing.getAxis();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BooleanProperty join = joinToward(state, direction);
        return join != null ? state.setValue(join, sameCurtain(state, neighbor)) : state;
    }

    private static BooleanProperty joinToward(BlockState piece, Direction way) {
        Direction left = leftOf(piece.getValue(FACING));
        if (way == left) {
            return LEFT;
        }
        if (way == left.getOpposite()) {
            return RIGHT;
        }
        return way == Direction.UP ? UP : way == Direction.DOWN ? DOWN : null;
    }

    private static boolean carriesOn(BlockState piece, Direction way, BlockState neighbor) {
        BooleanProperty join = joinToward(piece, way);
        return join != null && piece.getValue(join) && sameCurtain(piece, neighbor);
    }

    private static List<BlockPos> pieces(BlockGetter level, BlockPos pos) {
        return JoinedBlocks.from(level, pos, MOST_PIECES, CurtainBlock::carriesOn);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(asItem())) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(stack.getItem() instanceof DyeItem dye)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        DyeColor color = dye.getDyeColor();
        List<BlockPos> undyed = pieces(level, pos).stream().filter(at -> level.getBlockState(at).getValue(COLOR) != color).toList();
        if (undyed.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            for (BlockPos at : undyed) {
                level.setBlock(at, level.getBlockState(at).setValue(COLOR, color), Block.UPDATE_CLIENTS);
            }
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            List<BlockPos> curtain = pieces(level, pos);
            forgetParted(level, curtain);
            if (curtain.stream().noneMatch(at -> level.getBlockTicks().hasScheduledTick(at, this))) {
                drawColumns(state, level, pos, curtain);
                swish(level, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void drawColumns(BlockState state, Level level, BlockPos pos, List<BlockPos> curtain) {
        boolean open = !state.getValue(OPEN);
        Direction.Axis along = leftOf(state.getValue(FACING)).getAxis();
        Set<BlockPos> drawn = new HashSet<>();
        for (BlockPos at : curtain) {
            if (drawn.contains(at)) {
                continue;
            }
            List<BlockPos> column = column(level, at);
            drawn.addAll(column);
            int columns = Math.abs(at.get(along) - pos.get(along));
            if (columns == 0) {
                draw(level, column, open);
            } else {
                Direction back = Direction.fromAxisAndDirection(along,
                    pos.get(along) > at.get(along) ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
                level.scheduleTick(followingFrom(level, column, back), this, columns * TICKS_PER_COLUMN);
            }
        }
    }

    private static void forgetParted(Level level, List<BlockPos> curtain) {
        if (level instanceof ServerLevel server) {
            CurtainParting.forget(server, curtain);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction left = leftOf(state.getValue(FACING));
        for (Direction way : new Direction[]{left, left.getOpposite()}) {
            BlockState next = level.getBlockState(pos.relative(way));
            if (carriesOn(state, way, next) && next.getValue(OPEN) != state.getValue(OPEN)) {
                draw(level, column(level, pos), next.getValue(OPEN));
                return;
            }
        }
    }

    private static List<BlockPos> column(Level level, BlockPos pos) {
        JoinedBlocks.Join upAndDown = (piece, way, next) -> way.getAxis().isVertical() && carriesOn(piece, way, next);
        return JoinedBlocks.from(level, pos, MOST_PIECES, upAndDown);
    }

    private static BlockPos followingFrom(Level level, List<BlockPos> column, Direction back) {
        for (BlockPos at : column) {
            if (carriesOn(level.getBlockState(at), back, level.getBlockState(at.relative(back)))) {
                return at;
            }
        }
        return column.get(0);
    }

    public static List<BlockPos> columnsAround(Level level, BlockPos pos, int reach) {
        List<BlockPos> pieces = new ArrayList<>(column(level, pos));
        Direction left = leftOf(level.getBlockState(pos).getValue(FACING));
        pieces.addAll(columnsAlong(level, pos, left, reach));
        pieces.addAll(columnsAlong(level, pos, left.getOpposite(), reach));
        return pieces;
    }

    private static List<BlockPos> columnsAlong(Level level, BlockPos pos, Direction way, int reach) {
        List<BlockPos> pieces = new ArrayList<>();
        BlockPos at = pos;
        for (int step = 0; step < reach && carriesOn(level.getBlockState(at), way, level.getBlockState(at.relative(way))); step++) {
            at = at.relative(way);
            pieces.addAll(column(level, at));
        }
        return pieces;
    }

    public static void draw(Level level, List<BlockPos> pieces, boolean open) {
        for (BlockPos at : pieces) {
            BlockState piece = level.getBlockState(at);
            if (piece.getValue(OPEN) != open) {
                level.setBlock(at, piece.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            }
        }
    }

    public static void swish(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
        level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.3F, 1.6F);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return true;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return super.mirror(state, mirror).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    private static VoxelShape outline(BlockState state) {
        double bottom = state.getValue(DOWN) ? 0 : HEM;
        Direction facing = state.getValue(FACING);
        if (!state.getValue(OPEN)) {
            return box(facing, 0, bottom, CLOTH_FRONT, 16, 16, CLOTH_BACK);
        }
        boolean top = !state.getValue(UP);
        double bunchTop = top ? RAIL_BOTTOM : 16;
        VoxelShape shape = top ? box(facing, 0, RAIL_BOTTOM, RAIL_FRONT, 16, 16, RAIL_BACK) : Shapes.empty();
        if (!state.getValue(LEFT)) {
            shape = Shapes.or(shape, box(facing, 0, bottom, BUNCH_FRONT, BUNCH_WIDTH, bunchTop, BUNCH_BACK));
        }
        if (!state.getValue(RIGHT)) {
            shape = Shapes.or(shape, box(facing, 16 - BUNCH_WIDTH, bottom, BUNCH_FRONT, 16, bunchTop, BUNCH_BACK));
        }
        return shape;
    }

    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }
}
