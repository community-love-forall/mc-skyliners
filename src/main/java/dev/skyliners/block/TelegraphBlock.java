package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class TelegraphBlock extends HorizontalDirectionalBlock {
    private static final float ORDER_PITCH = 0.9F;
    private static final float ORDER_PITCH_STEP = 0.04F;
    private static final MapCodec<TelegraphBlock> CODEC = simpleCodec(TelegraphBlock::new);
    public static final EnumProperty<Order> ORDER = EnumProperty.create("order", Order.class);
    public static final EnumProperty<Engines> ENGINES = EnumProperty.create("engines", Engines.class);
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public enum Order implements StringRepresentable {
        ASTERN(-0.5), STOP(0), SLOW(0.3), HALF(0.6), FULL(1);

        public final double thrust;

        Order(double thrust) {
            this.thrust = thrust;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Order nearest(double thrust) {
            Order nearest = STOP;
            for (Order order : values()) {
                if (Math.abs(order.thrust - thrust) < Math.abs(nearest.thrust - thrust)) {
                    nearest = order;
                }
            }
            return nearest;
        }
    }

    public enum Engines implements StringRepresentable {
        PORT, STARBOARD;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public TelegraphBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ORDER, Order.STOP).setValue(ENGINES, Engines.PORT));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ORDER, ENGINES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Order[] orders = Order.values();
        int at = Math.clamp(state.getValue(ORDER).ordinal() + (player.isShiftKeyDown() ? -1 : 1), 0, orders.length - 1);
        if (orders[at] == state.getValue(ORDER)) {
            EndStop.thud(level, pos);
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            ring(level, pos, state.setValue(ORDER, orders[at]));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void ring(Level level, BlockPos pos, BlockState rung) {
        if (level.getBlockState(pos).equals(rung)) {
            return;
        }
        level.setBlock(pos, rung, Block.UPDATE_ALL);
        float pitch = ORDER_PITCH + ORDER_PITCH_STEP * rung.getValue(ORDER).ordinal();
        level.playSound(null, pos, SkylinersRegistry.TELEGRAPH_RING.get(), SoundSource.BLOCKS, 0.8F, pitch);
    }
}
