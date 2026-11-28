package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.entity.BlueIceChunk;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class VacuumToiletBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<VacuumToiletBlock> CODEC = simpleCodec(VacuumToiletBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty FLUSHING = BooleanProperty.create("flushing");
    private static final int RECHARGE = 3 * SharedConstants.TICKS_PER_SECOND;
    private static final float FLUSH_VOLUME = 1.5F;
    private static final double BOWL_X = 8;
    private static final double BOWL_Y = 7;
    private static final double BOWL_Z = 9;
    private static final int SWIRL = 16;
    private static final double SWIRL_RADIUS = 0.17;
    private static final double SWIRL_SPEED = 0.12;
    private static final double SWIRL_INWARD = 0.3;
    private static final double BELLY_REACH_PER_SCALE = 9;
    private static final int BELLY_AROUND = 1;
    private static final double HUNG_BELOW_PER_SCALE = 2;
    private static final double AIRBORNE_METRES = 15;
    private static final float LID_VOLUME = 0.6F;
    private static final float LID_PITCH = 1.2F;
    private static final float BUTTON_VOLUME = 0.4F;
    private static final float BUTTON_PITCH = 1.6F;

    private static final VoxelShape[] CLOSED = new VoxelShape[4];
    private static final VoxelShape[] OPENED = new VoxelShape[4];

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape panel = box(facing, 0, 0, 14, 16, 16, 16);
            CLOSED[facing.get2DDataValue()] = Shapes.or(panel, box(facing, 3, 0, 4, 13, 8.5, 14));
            OPENED[facing.get2DDataValue()] = Shapes.or(panel, box(facing, 3, 0, 4, 13, 7.75, 14), box(facing, 4, 7, 13, 12, 15, 14));
        }
    }

    public VacuumToiletBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(FLUSHING, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, FLUSHING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(OPEN) ? OPENED : CLOSED)[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            if (player.isShiftKeyDown()) {
                boolean open = !state.getValue(OPEN);
                server.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_ALL);
                server.playSound(null, pos, open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, LID_VOLUME, LID_PITCH);
            } else if (state.getValue(FLUSHING)) {
                server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, BUTTON_VOLUME, BUTTON_PITCH);
            } else {
                flush(server, pos, state, player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(FLUSHING)) {
            level.setBlock(pos, state.setValue(FLUSHING, false), Block.UPDATE_ALL);
        }
    }

    private void flush(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        level.setBlock(pos, state.setValue(FLUSHING, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, RECHARGE);
        Direction facing = state.getValue(FACING);
        Vec3 bowl = Vec3.atLowerCornerOf(pos).add(TurnedShapes.point(facing, BOWL_X, BOWL_Z).add(0, BOWL_Y / 16, 0));
        level.playSound(null, bowl.x, bowl.y, bowl.z, SkylinersRegistry.TOILET_FLUSH.get(), SoundSource.BLOCKS, FLUSH_VOLUME, 1.0F);
        for (int i = 0; i < SWIRL; i++) {
            double angle = 2 * Math.PI * i / SWIRL;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            level.sendParticles(ParticleTypes.SPLASH, bowl.x + cos * SWIRL_RADIUS, bowl.y, bowl.z + sin * SWIRL_RADIUS, 0,
                -sin - cos * SWIRL_INWARD, 0, cos - sin * SWIRL_INWARD, SWIRL_SPEED);
        }
        level.sendParticles(ParticleTypes.BUBBLE_POP, bowl.x, bowl.y - 0.05, bowl.z, SWIRL / 2, SWIRL_RADIUS / 2, 0.02, SWIRL_RADIUS / 2, 0.02);
        BlockPos below = belly(level, pos);
        if (below == null) {
            return;
        }
        Vec3 at = SableFlight.toWorld(level, Vec3.atCenterOf(below));
        Vec3 velocity = SableFlight.velocity(level, Vec3.atCenterOf(pos)).scale(1.0 / SharedConstants.TICKS_PER_SECOND);
        level.addFreshEntity(BlueIceChunk.of(level, at, velocity));
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        if (player instanceof ServerPlayer flusher && at.y - ground > AIRBORNE_METRES * SkylinersConfig.SCALE.get()) {
            FirstFlight.BLUE_ICE.award(flusher);
        }
    }

    @Nullable
    private static BlockPos belly(Level level, BlockPos toilet) {
        double scale = SkylinersConfig.SCALE.get();
        int reach = (int) (BELLY_REACH_PER_SCALE * scale);
        boolean underAirframe = false;
        int lowest = toilet.getY();
        BlockPos from = toilet.offset(-BELLY_AROUND, -reach, -BELLY_AROUND);
        for (BlockPos at : BlockPos.betweenClosed(from, toilet.offset(BELLY_AROUND, -1, BELLY_AROUND))) {
            if (level.getBlockState(at).is(Aboard.AIRFRAME)) {
                lowest = Math.min(lowest, at.getY());
                underAirframe |= at.getX() == toilet.getX() && at.getZ() == toilet.getZ();
            }
        }
        if (!underAirframe) {
            return null;
        }
        for (int down = 1; down <= 1 + HUNG_BELOW_PER_SCALE * scale; down++) {
            BlockPos below = new BlockPos(toilet.getX(), lowest - down, toilet.getZ());
            if (level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getFluidState(below).isEmpty()) {
                return below;
            }
        }
        return null;
    }

    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }
}
