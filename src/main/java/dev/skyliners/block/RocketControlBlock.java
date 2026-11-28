package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.RocketControls;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class RocketControlBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private final Map<Mount, Map<Direction, VoxelShape>> shapes;

    protected RocketControlBlock(Properties properties, VoxelShape north) {
        super(properties);
        this.shapes = MountedModule.shapes(north);
    }

    abstract RocketControls.Control control();

    abstract BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking);

    boolean blinksAfter(boolean taken) {
        return !taken;
    }

    void use(ServerLevel level, BlockPos pos, BlockState state, RocketControlBlockEntity control, ServerPlayer player) {
        control.ask(level, player);
    }

    void changed(ServerLevel level, BlockPos pos, BlockState was, BlockState now) {
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        return state.hasProperty(MountedModule.MOUNT) ? MountedModule.place(context, state)
            : state.setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return MountedModule.shape(shapes, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(pos) instanceof RocketControlBlockEntity control) {
            control.press(serverLevel, serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RocketControlBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != SkylinersRegistry.ROCKET_CONTROL_ENTITY.get() ? null : RocketControlBlock::tick;
    }

    private static <T extends BlockEntity> void tick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (level instanceof ServerLevel serverLevel && blockEntity instanceof RocketControlBlockEntity control) {
            control.tick(serverLevel);
        }
    }
}
