package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BunkBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<BunkBlock> CODEC = simpleCodec(BunkBlock::new);
    public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<DyeColor> COLOR = EnumProperty.create("color", DyeColor.class);
    public static final EnumProperty<Tier> TIER = EnumProperty.create("tier", Tier.class);
    public static final int UPPER_RISE = 3;
    public static final int LADDER_ROWS = UPPER_RISE + 1;

    public enum Tier implements StringRepresentable {
        SINGLE, LOWER, UPPER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
    private static final DyeColor BLANKET = DyeColor.LIGHT_BLUE;
    private static final float SWITCH_VOLUME = 0.4F;
    private static final float SWITCH_PITCH = 1.6F;
    private static final VoxelShape HEAD = Shapes.or(
        Block.box(0, 0, 1, 15, 8, 16),
        Block.box(15, 0, 1, 16, 14, 16),
        Block.box(1, 3, 0.5, 15, 12, 2)
    );
    private static final VoxelShape FOOT = Shapes.or(
        Block.box(1, 0, 1, 16, 8, 16),
        Block.box(0, 0, 1, 1, 10, 16)
    );
    private static final VoxelShape HEAD_POSTS = Shapes.or(Block.box(14.5, 0, 0, 16, 16, 1.5), Block.box(14.5, 0, 14.5, 16, 16, 16));
    private static final VoxelShape FOOT_POSTS = Shapes.or(Block.box(0, 0, 0, 1.5, 16, 1.5), Block.box(0, 0, 14.5, 1.5, 16, 16));
    private static final VoxelShape HEAD_GUARDS = Shapes.or(Block.box(0, 0, 0, 16, 24, 1.75), Block.box(0, 0, 14.25, 16, 24, 16),
        Block.box(15, 0, 0, 16, 24, 16));
    private static final VoxelShape FOOT_GUARDS = Shapes.or(Block.box(0, 0, 0, 16, 24, 0.5), Block.box(0, 0, 15.5, 16, 24, 16));
    private static final Map<Direction, VoxelShape> HEAD_SHAPES = TurnedShapes.of(HEAD);
    private static final Map<Direction, VoxelShape> FOOT_SHAPES = TurnedShapes.of(FOOT);
    private static final Map<Direction, VoxelShape> POSTED_HEAD_SHAPES = TurnedShapes.of(Shapes.or(HEAD, HEAD_POSTS));
    private static final Map<Direction, VoxelShape> POSTED_FOOT_SHAPES = TurnedShapes.of(Shapes.or(FOOT, FOOT_POSTS));
    private static final Map<Direction, VoxelShape> GUARDED_HEAD_SHAPES = TurnedShapes.of(Shapes.or(HEAD, HEAD_POSTS, HEAD_GUARDS));
    private static final Map<Direction, VoxelShape> GUARDED_FOOT_SHAPES = TurnedShapes.of(Shapes.or(FOOT, FOOT_GUARDS));

    public BunkBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.HEAD).setValue(LIT, false)
            .setValue(COLOR, BLANKET).setValue(TIER, Tier.SINGLE));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART, LIT, COLOR, TIER);
    }

    public static Direction footward(Direction facing) {
        return facing.getCounterClockWise();
    }

    private static Direction towardOtherHalf(BlockState state) {
        Direction foot = footward(state.getValue(FACING));
        return state.getValue(PART) == BedPart.HEAD ? foot : foot.getOpposite();
    }

    public static int tint(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        return state.getValue(COLOR).getTextureDiffuseColor();
    }

    public static int itemTint(ItemStack stack, int tintIndex) {
        DyeColor color = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(COLOR);
        return (color != null ? color : BLANKET).getTextureDiffuseColor();
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos foot = context.getClickedPos().relative(footward(facing));
        Level level = context.getLevel();
        if (!level.getBlockState(foot).canBeReplaced(context) || !level.getWorldBorder().isWithinBounds(foot)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.relative(footward(state.getValue(FACING))), state.setValue(PART, BedPart.FOOT), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (direction == towardOtherHalf(state) && !(neighbour.is(this) && neighbour.getValue(PART) != state.getValue(PART))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(PART) == BedPart.FOOT) {
            BlockPos head = pos.relative(towardOtherHalf(state));
            if (level.getBlockState(head).is(this)) {
                level.setBlock(head, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean head = state.getValue(PART) == BedPart.HEAD;
        Map<Direction, VoxelShape> shapes = state.getValue(TIER) == Tier.SINGLE ? (head ? HEAD_SHAPES : FOOT_SHAPES)
            : (head ? POSTED_HEAD_SHAPES : POSTED_FOOT_SHAPES);
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(TIER) != Tier.UPPER) {
            return getShape(state, level, pos, context);
        }
        return (state.getValue(PART) == BedPart.HEAD ? GUARDED_HEAD_SHAPES : GUARDED_FOOT_SHAPES).get(state.getValue(FACING));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this) && state.getValue(TIER) != Tier.SINGLE) {
            takeApart(level, pos, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private void takeApart(Level level, BlockPos pos, BlockState state) {
        boolean lower = state.getValue(TIER) == Tier.LOWER;
        BlockPos floor = lower ? pos : pos.below(UPPER_RISE);
        BlockPos other = lower ? pos.above(UPPER_RISE) : floor;
        BlockState there = level.getBlockState(other);
        if (lower && there.is(this) && there.getValue(TIER) == Tier.UPPER) {
            level.destroyBlock(other, true);
        } else if (!lower && there.is(this) && there.getValue(TIER) == Tier.LOWER) {
            level.setBlock(other, there.setValue(TIER, Tier.SINGLE), Block.UPDATE_ALL);
        }
        if (state.getValue(PART) == BedPart.FOOT) {
            takeDownLadder(level, floor.relative(footward(state.getValue(FACING))));
        }
    }

    private static void takeDownLadder(Level level, BlockPos foot) {
        for (int row = LADDER_ROWS - 1; row >= 0; row--) {
            BlockPos at = foot.above(row);
            if (level.getBlockState(at).is(SkylinersRegistry.BUNK_LADDER.get())) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(stack.getItem() instanceof DyeItem dye) || state.getValue(COLOR) == dye.getDyeColor()) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            setBoth(level, pos, state, state.setValue(COLOR, dye.getDyeColor()));
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            setBoth(level, pos, state, state.cycle(LIT));
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, SWITCH_VOLUME, SWITCH_PITCH);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void setBoth(Level level, BlockPos pos, BlockState state, BlockState changed) {
        level.setBlock(pos, changed, Block.UPDATE_ALL);
        BlockPos other = pos.relative(towardOtherHalf(state));
        BlockState half = level.getBlockState(other);
        if (half.is(this)) {
            level.setBlock(other, changed.setValue(PART, half.getValue(PART)), Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = super.mirror(state, mirror);
        return mirror == Mirror.NONE ? turned : turned.setValue(PART, state.getValue(PART) == BedPart.HEAD ? BedPart.FOOT : BedPart.HEAD);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (state.getValue(COLOR) != BLANKET) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(COLOR, state.getValue(COLOR)));
        }
        return stack;
    }
}
