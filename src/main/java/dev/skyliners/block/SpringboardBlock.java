package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.cabin.HighDive;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SpringboardBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<SpringboardBlock> CODEC = simpleCodec(SpringboardBlock::new);
    private static final double[][] BOXES = {{2, 12, 0, 14, 16, 16}, {5, 6, 12, 11, 12, 16}};
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    private static final double BOUNCE = 0.6;
    private static final float BOING_VOLUME = 0.8F;
    private static final int PUFFS = 8;
    private static final double PUFF_SPREAD = 0.3;
    private static final double PUFF_SPEED = 0.02;

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : BOXES) {
                shape = Shapes.or(shape, turned(box, facing));
            }
            SHAPES.put(facing, shape);
        }
    }

    public SpringboardBlock(Properties properties) {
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
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    private static VoxelShape turned(double[] box, Direction facing) {
        double x0 = box[0];
        double z0 = box[2];
        double x1 = box[3];
        double z1 = box[5];
        int quarterTurns = Math.floorMod(facing.get2DDataValue() - Direction.NORTH.get2DDataValue(), 4);
        for (int turn = 0; turn < quarterTurns; turn++) {
            double turnedX0 = 16 - z1;
            double turnedX1 = 16 - z0;
            z0 = x0;
            z1 = x1;
            x0 = turnedX0;
            x1 = turnedX1;
        }
        return Block.box(x0, box[1], z0, x1, box[4], z1);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
        entity.causeFallDamage(fallDistance, 0.0F, level.damageSources().fall());
        if (entity instanceof ServerPlayer player && !player.isSuppressingBounce()) {
            boing(player.serverLevel(), player);
            HighDive.bounced(player);
        }
    }

    @Override
    public void updateEntityAfterFallOn(BlockGetter getter, Entity entity) {
        Vec3 motion = entity.getDeltaMovement();
        if (entity.isSuppressingBounce() || motion.y >= 0) {
            super.updateEntityAfterFallOn(getter, entity);
            return;
        }
        entity.setDeltaMovement(motion.x, BOUNCE, motion.z);
        Level level = entity.level();
        if (level.isClientSide && entity instanceof Player player) {
            level.playSound(player, entity.getX(), entity.getY(), entity.getZ(), SkylinersRegistry.SPRINGBOARD_BOING.get(), SoundSource.BLOCKS, BOING_VOLUME, 1.0F);
            for (int i = 0; i < PUFFS; i++) {
                level.addParticle(ParticleTypes.CLOUD, entity.getX() + spread(level), entity.getY(), entity.getZ() + spread(level),
                    spread(level) * PUFF_SPEED, PUFF_SPEED, spread(level) * PUFF_SPEED);
            }
        } else if (level instanceof ServerLevel server && !(entity instanceof Player)) {
            boing(server, entity);
        }
    }

    private static void boing(ServerLevel level, Entity entity) {
        Player except = entity instanceof Player player ? player : null;
        level.playSound(except, entity.getX(), entity.getY(), entity.getZ(), SkylinersRegistry.SPRINGBOARD_BOING.get(), SoundSource.BLOCKS,
            BOING_VOLUME, 1.0F);
        for (ServerPlayer watcher : level.players()) {
            if (watcher != except) {
                level.sendParticles(watcher, ParticleTypes.CLOUD, false, entity.getX(), entity.getY(), entity.getZ(),
                    PUFFS, PUFF_SPREAD, 0.05, PUFF_SPREAD, PUFF_SPEED);
            }
        }
    }

    private static double spread(Level level) {
        return (level.random.nextDouble() * 2 - 1) * PUFF_SPREAD;
    }
}
