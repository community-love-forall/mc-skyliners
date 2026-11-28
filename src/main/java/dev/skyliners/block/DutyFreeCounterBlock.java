package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public class DutyFreeCounterBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<DutyFreeCounterBlock> CODEC = simpleCodec(DutyFreeCounterBlock::new);
    private static final List<Shop.Trade> STOCK = List.of(
        new Shop.Trade(1, SkylinersRegistry.PAPER_PLANE_ITEM, 4),
        new Shop.Trade(1, SkylinersRegistry.AIRLINE_COFFEE, 2),
        new Shop.Trade(1, SkylinersRegistry.PRETZELS, 4),
        new Shop.Trade(1, SkylinersRegistry.ICE_CREAM, 2),
        new Shop.Trade(1, SkylinersRegistry.CHICKEN_MEAL, 1),
        new Shop.Trade(1, SkylinersRegistry.PASTA_MEAL, 1),
        new Shop.Trade(1, SkylinersRegistry.SIGNAL_FLARE_ITEM, 2),
        new Shop.Trade(2, SkylinersRegistry.BASKETBALL_ITEM, 1),
        new Shop.Trade(4, SkylinersRegistry.PARACHUTE, 1),
        new Shop.Trade(5, SkylinersRegistry.PILOT_CAP, 1),
        new Shop.Trade(6, SkylinersRegistry.CARGO_CRATE_ITEM, 1),
        new Shop.Trade(8, SkylinersRegistry.MODEL_AIRLINER_ITEM, 1),
        new Shop.Trade(10, SkylinersRegistry.PILOT_HELMET, 1)
    );
    private static final int TILL_QUIET = 1;
    private static final Shop.Shopfront SHOPFRONT = new Shop.Shopfront(Component.translatable("container.skyliners.duty_free"), STOCK,
        SkylinersRegistry.SHOP_BELL, SkylinersRegistry.CASH_REGISTER, TILL_QUIET, DutyFreeCounterBlock::sold);

    public DutyFreeCounterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer shopper) {
            Shop.open(shopper, server, pos, SHOPFRONT);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean sold(ServerLevel level, BlockPos counter, @Nullable ServerPlayer shopper) {
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, counter.getX() + 0.5, counter.getY() + 1.1, counter.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.0);
        if (shopper != null) {
            FirstFlight.DUTY_FREE.award(shopper);
        }
        return true;
    }
}
