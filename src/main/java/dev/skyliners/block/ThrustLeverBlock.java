package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ThrustLeverBlock extends BaseEntityBlock {
    private static final MapCodec<ThrustLeverBlock> CODEC = simpleCodec(ThrustLeverBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty THRUST = IntegerProperty.create("thrust", 0, 4);
    public static final BooleanProperty ALL_ENGINES = BooleanProperty.create("all_engines");
    private static final int[] POWER = {0, 4, 8, 12, 15};
    private static final double GRIP_REACH = 7.25;
    private static final double IDLE_ANGLE = 45;
    private static final double NOTCH_ANGLE = 22.5;
    private static final List<Map<Direction, VoxelShape>> SHAPES = THRUST.getPossibleValues().stream().map(thrust -> TurnedShapes.of(gripShape(thrust, 2))).toList();
    private static final List<Map<Direction, VoxelShape>> ALL_ENGINES_SHAPES = THRUST.getPossibleValues().stream()
        .map(thrust -> TurnedShapes.of(gripShape(thrust, 6))).toList();
    private static final int QUADRANT = 4;

    public ThrustLeverBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(THRUST, 0).setValue(ALL_ENGINES, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, THRUST, ALL_ENGINES);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    private static VoxelShape gripShape(int thrust, double halfWidth) {
        double angle = Math.toRadians(IDLE_ANGLE - NOTCH_ANGLE * thrust);
        double y = ConsoleModule.HEIGHT + GRIP_REACH * Math.cos(angle);
        double z = 8 + GRIP_REACH * Math.sin(angle);
        return Shapes.or(ConsoleModule.SLAB, Block.box(8 - halfWidth, y - 1.5, z - 1.5, 8 + halfWidth, y + 1.5, z + 1.5));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(ALL_ENGINES) ? ALL_ENGINES_SHAPES : SHAPES).get(state.getValue(THRUST)).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int thrust = Math.clamp(state.getValue(THRUST) + (player.isShiftKeyDown() ? -1 : 1), 0, 4);
        if (thrust == state.getValue(THRUST)) {
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            moveQuadrant(level, pos, state, thrust);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, 0.6F + thrust * 0.1F);
            player.displayClientMessage(Component.translatable("message.skyliners.thrust", thrust * 25), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void moveQuadrant(Level level, BlockPos pos, BlockState state, int thrust) {
        Direction along = state.getValue(FACING).getClockWise();
        for (int k = -QUADRANT; k <= QUADRANT; k++) {
            BlockPos at = pos.relative(along, k);
            BlockState other = level.getBlockState(at);
            if (other.is(this) && other.getValue(FACING) == state.getValue(FACING)) {
                level.setBlock(at, other.setValue(THRUST, thrust), Block.UPDATE_ALL);
                if (level.getBlockEntity(at) instanceof ThrustLeverBlockEntity lever) {
                    lever.drive(POWER[thrust]);
                }
            }
        }
    }

    public static int power(BlockState state) {
        return POWER[state.getValue(THRUST)];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThrustLeverBlockEntity(pos, state);
    }
}
