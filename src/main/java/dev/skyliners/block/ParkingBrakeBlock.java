package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ParkingBrakeBlock extends HorizontalDirectionalBlock implements EntityBlock, LinkedControlBlockEntity.Driver {
    private static final MapCodec<ParkingBrakeBlock> CODEC = simpleCodec(ParkingBrakeBlock::new);
    public static final BooleanProperty SET = BlockStateProperties.POWERED;
    public static final String BRAKES = "brakes";
    private static final double GRIP_REACH = 5.75;
    private static final double FOLDED = 45;
    private static final Map<Direction, VoxelShape> SET_SHAPES = TurnedShapes.of(gripShape(0));
    private static final Map<Direction, VoxelShape> RELEASED_SHAPES = TurnedShapes.of(gripShape(-FOLDED));

    public ParkingBrakeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SET, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SET);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    private static VoxelShape gripShape(double degrees) {
        double angle = Math.toRadians(degrees);
        double y = ConsoleModule.HEIGHT + GRIP_REACH * Math.cos(angle);
        double z = 8 + GRIP_REACH * Math.sin(angle);
        return Shapes.or(ConsoleModule.SLAB, Block.box(5.5, y - 1, z - 1, 10.5, y + 1, z + 1));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(SET) ? SET_SHAPES : RELEASED_SHAPES).get(state.getValue(FACING));
    }

    @Override
    public int signal(BlockState state, String group) {
        return state.getValue(SET) ? 15 : 0;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            boolean set = !state.getValue(SET);
            level.setBlock(pos, state.setValue(SET, set), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.CRANE_RATCHET.get(), SoundSource.BLOCKS, 0.5F, set ? 1.3F : 1.6F);
            if (level.getBlockEntity(pos) instanceof Control control) {
                control.resync();
            }
            player.displayClientMessage(Component.translatable(set ? "message.skyliners.brake.set" : "message.skyliners.brake.released"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LinkedControlBlockEntity(pos, state);
    }
}
