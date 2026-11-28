package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SnackMachineBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<SnackMachineBlock> CODEC = simpleCodec(SnackMachineBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<Vend> VEND = EnumProperty.create("vend", Vend.class);
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Block.box(1, 0, 1.5, 15, 16, 15));
    private static final int TURN_TICKS = 28;
    private static final int SHOWCASE_GLOW = 7;
    private static final int FLAP_GLOW = 9;
    private static final float BUSY_VOLUME = 0.5F;
    private static final float BUSY_PITCH = 0.9F;
    private static final float TAKE_VOLUME = 0.7F;
    private static final float TAKE_PITCH = 1.3F;
    private static final List<Item> SNACKS = List.of(Items.COOKIE, Items.APPLE, Items.MELON_SLICE, Items.PUMPKIN_PIE, Items.GLOW_BERRIES,
        Items.HONEY_BOTTLE, Items.DRIED_KELP);

    public enum Vend implements StringRepresentable {
        READY,
        TURNING,
        DROPPED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SnackMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(VEND, Vend.READY));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF, VEND);
    }

    public static BlockState lower(Block machine, Direction facing) {
        return machine.defaultBlockState().setValue(FACING, facing);
    }

    public static BlockState upper(BlockState lower) {
        return lower.setValue(HALF, DoubleBlockHalf.UPPER);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return lower(this, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), upper(state), Block.UPDATE_ALL);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(this)) {
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    public static int light(BlockState state) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return SHOWCASE_GLOW;
        }
        return state.getValue(VEND) == Vend.READY ? 0 : FLAP_GLOW;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction != (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN)) {
            return super.updateShape(state, direction, neighbour, level, pos, neighbourPos);
        }
        return neighbour.is(this) && neighbour.getValue(HALF) != half ? neighbour.setValue(HALF, half) : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos base = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        BlockState machine = server.getBlockState(base);
        if (!machine.is(this)) {
            return InteractionResult.CONSUME;
        }
        switch (machine.getValue(VEND)) {
            case READY -> {
                server.setBlock(base, machine.setValue(VEND, Vend.TURNING), Block.UPDATE_ALL);
                server.playSound(null, base, SkylinersRegistry.SNACK_MACHINE_WHIRR.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                server.scheduleTick(base, this, TURN_TICKS);
            }
            case DROPPED -> handOut(server, base, machine, player);
            case TURNING -> busy(server, base);
        }
        return InteractionResult.CONSUME;
    }

    private void busy(ServerLevel level, BlockPos base) {
        if (!level.getBlockTicks().hasScheduledTick(base, this)) {
            level.scheduleTick(base, this, TURN_TICKS);
        }
        level.playSound(null, base, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, BUSY_VOLUME, BUSY_PITCH);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER && state.getValue(VEND) == Vend.TURNING) {
            level.setBlock(pos, state.setValue(VEND, Vend.DROPPED), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.SNACK_MACHINE_CLUNK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private static void handOut(ServerLevel level, BlockPos base, BlockState machine, Player player) {
        level.setBlock(base, machine.setValue(VEND, Vend.READY), Block.UPDATE_ALL);
        ItemStack snack = new ItemStack(SNACKS.get(level.random.nextInt(SNACKS.size())));
        if (!player.addItem(snack)) {
            player.drop(snack, false);
        }
        level.playSound(null, base, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, TAKE_VOLUME, TAKE_PITCH);
    }
}
