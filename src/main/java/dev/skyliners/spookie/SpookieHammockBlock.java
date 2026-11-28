package dev.skyliners.spookie;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.TurnedShapes;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SpookieHammockBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<SpookieHammockBlock> CODEC = simpleCodec(SpookieHammockBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final Map<Direction, VoxelShape> SLING = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> POST =
        TurnedShapes.of(Shapes.or(Block.box(12, 0, 6, 15, 30, 10), Block.box(0, 12, 1, 6, 19, 15)));

    public enum Part implements StringRepresentable {
        SLING,
        POST;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static {
        VoxelShape across = Block.box(0, 6, 2, 16, 10, 14);
        VoxelShape along = Block.box(2, 6, 0, 14, 10, 16);
        SLING.put(Direction.NORTH, across);
        SLING.put(Direction.SOUTH, across);
        SLING.put(Direction.EAST, along);
        SLING.put(Direction.WEST, along);
    }

    public SpookieHammockBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SLING));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    public static BlockState post(Block hammock, Direction facing, boolean clockwise) {
        return hammock.defaultBlockState().setValue(PART, Part.POST).setValue(FACING, clockwise ? facing : facing.getOpposite());
    }

    public static BlockPos postAt(BlockPos sling, Direction facing, boolean clockwise) {
        return sling.relative(clockwise ? facing.getClockWise() : facing.getCounterClockWise());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        boolean room = level.getBlockState(postAt(pos, facing, true)).canBeReplaced(context)
            && level.getBlockState(postAt(pos, facing, false)).canBeReplaced(context);
        return room ? defaultBlockState().setValue(FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SpookieHammockBlockEntity keeper) {
            hangPosts(level, pos, state);
            keeper.keepBeside(state.getValue(FACING));
        }
    }

    static void hangPosts(Level level, BlockPos sling, BlockState state) {
        Direction facing = state.getValue(FACING);
        for (boolean clockwise : new boolean[]{true, false}) {
            BlockPos at = postAt(sling, facing, clockwise);
            BlockState there = level.getBlockState(at);
            if (!there.is(state.getBlock()) && there.canBeReplaced()) {
                level.setBlock(at, post(state.getBlock(), facing, clockwise), Block.UPDATE_ALL);
            }
        }
    }

    private static BlockPos slingOf(BlockPos post, BlockState state) {
        return post.relative(state.getValue(FACING).getCounterClockWise());
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos sling = slingOf(pos, state);
        BlockState held = level.getBlockState(sling);
        boolean holding = state.getValue(PART) == Part.POST && held.is(this) && held.getValue(PART) == Part.SLING;
        if (!level.isClientSide && holding) {
            level.destroyBlock(sling, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos,
        BlockPos neighbourPos) {
        boolean slingGone = !neighbour.is(this) || neighbour.getValue(PART) != Part.SLING;
        if (state.getValue(PART) == Part.POST && neighbourPos.equals(slingOf(pos, state)) && slingGone) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(PART) == Part.SLING ? SLING : POST).get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.SLING ? new SpookieHammockBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != SkylinersRegistry.SPOOKIE_HAMMOCK_ENTITY.get()) {
            return null;
        }
        return (world, pos, blockState, keeper) -> SpookieHammockBlockEntity.tick((ServerLevel) world, (SpookieHammockBlockEntity) keeper);
    }
}
