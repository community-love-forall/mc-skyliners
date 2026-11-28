package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;

public class TowerRadarBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<TowerRadarBlock> CODEC = simpleCodec(TowerRadarBlock::new);
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.WALL, Mount.FLOOR);
    public static final int WALL_SCREEN_BACK = 12;
    private static final Map<Direction, VoxelShape> ON_STAND = TurnedShapes.of(Shapes.or(Block.box(3, 0, 6, 13, 3, 11), Block.box(0.5, 3, 6, 15.5, 15, 10)));
    private static final Map<Direction, VoxelShape> ON_WALL = TurnedShapes.of(Block.box(0.5, 3, WALL_SCREEN_BACK, 15.5, 15, 16));

    public TowerRadarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MOUNT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return monitor(context, defaultBlockState());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return monitorShape(state);
    }

    static BlockState monitor(BlockPlaceContext context, BlockState base) {
        Direction toward = Mounting.support(context, List.of(Mount.WALL));
        return toward == null ? base.setValue(MOUNT, Mount.FLOOR).setValue(FACING, context.getHorizontalDirection().getOpposite())
            : base.setValue(MOUNT, Mount.WALL).setValue(FACING, toward.getOpposite());
    }

    static VoxelShape monitorShape(BlockState state) {
        return (state.getValue(MOUNT) == Mount.WALL ? ON_WALL : ON_STAND).get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer viewer) {
            PacketDistributor.sendToPlayer(viewer, new OpenTowerRadar(pos));
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, 1.6F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TowerRadarBlockEntity(pos, state);
    }
}
