package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class DrinkTapBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<DrinkTapBlock> CODEC = simpleCodec(DrinkTapBlock::new);
    public static final EnumProperty<Pour> POUR = EnumProperty.create("pour", Pour.class);
    private static final int POUR_TICKS = SharedConstants.TICKS_PER_SECOND;
    private static final float POUR_VOLUME = 0.8F;
    private static final float BUSY_VOLUME = 0.3F;
    private static final float BUSY_PITCH = 1.6F;
    private static final double GRATE_Y = 0.75;
    private static final double SPOUT_Z = 4;
    private static final int SPLASHES = 6;
    private static final int BUBBLES = 4;
    private static final double SPREAD = 0.06;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Shapes.or(
        Block.box(3, 0, 1.5, 13, 0.75, 6),
        Block.box(6, 0, 7, 10, 6, 11),
        Block.box(2.5, 5.25, 3.5, 13.5, 8, 9.5),
        Block.box(3.25, 7.5, 5.25, 12.75, 13, 6.75)
    ));

    public enum Pour implements StringRepresentable {
        NONE(0),
        PINK(4),
        CYAN(8),
        LIME(12);

        private final double across;

        Pour(double across) {
            this.across = across;
        }

        static Pour nearest(double across) {
            return Arrays.stream(values()).filter(pour -> pour != NONE)
                .min(Comparator.comparingDouble(pour -> Math.abs(pour.across - across))).orElse(CYAN);
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public DrinkTapBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POUR, Pour.NONE));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POUR);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.GLASS_BOTTLE)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server && pull(server, state, pos, hit)) {
            ItemStack fizz = new ItemStack(SkylinersRegistry.STAR_FIZZ.get());
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, fizz, false));
            player.awardStat(Stats.ITEM_USED.get(Items.GLASS_BOTTLE));
            server.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            pull(server, state, pos, hit);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private boolean pull(ServerLevel level, BlockState state, BlockPos pos, BlockHitResult hit) {
        if (state.getValue(POUR) != Pour.NONE) {
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, BUSY_VOLUME, BUSY_PITCH);
            LostTicks.rearm(level, pos, this, 1);
            return false;
        }
        Direction facing = state.getValue(FACING);
        Pour pour = Pour.nearest(16 * across(facing, hit.getLocation().subtract(Vec3.atLowerCornerOf(pos))));
        level.setBlock(pos, state.setValue(POUR, pour), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, POUR_TICKS);
        Vec3 grate = Vec3.atLowerCornerOf(pos).add(TurnedShapes.point(facing, pour.across, SPOUT_Z)).add(0, GRATE_Y / 16, 0);
        level.playSound(null, grate.x, grate.y, grate.z, SkylinersRegistry.TAP_POUR.get(), SoundSource.BLOCKS, POUR_VOLUME, 1.0F);
        level.sendParticles(ParticleTypes.SPLASH, grate.x, grate.y, grate.z, SPLASHES, SPREAD, 0, SPREAD, 0);
        level.sendParticles(ParticleTypes.BUBBLE_POP, grate.x, grate.y, grate.z, BUBBLES, SPREAD, 0, SPREAD, 0);
        return true;
    }

    private static double across(Direction facing, Vec3 inBlock) {
        return switch (facing) {
            case SOUTH -> 1 - inBlock.x;
            case EAST -> inBlock.z;
            case WEST -> 1 - inBlock.z;
            default -> inBlock.x;
        };
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POUR) != Pour.NONE) {
            level.setBlock(pos, state.setValue(POUR, Pour.NONE), Block.UPDATE_ALL);
        }
    }
}
