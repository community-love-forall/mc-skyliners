package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BallPitBlock extends Block {
    private static final MapCodec<BallPitBlock> CODEC = simpleCodec(BallPitBlock::new);
    private static final VoxelShape CATCH = Block.box(0, 0, 0, 16, 14.4, 16);
    private static final float CATCH_FALL = 2.5F;
    private static final double WADE = 0.8;
    private static final double SINK = 0.5;
    private static final double CLIMB = 0.3;
    private static final int PLOP_BALLS = 12;
    private static final float RUSTLE_CHANCE = 0.25F;
    private static final double RUSTLE_HEIGHT = 1;
    private static final long PLOP_GAP = 40;
    private static final Map<Entity, Long> WADING_SERVER = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Entity, Long> WADING_CLIENT = Collections.synchronizedMap(new WeakHashMap<>());

    public BallPitBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() != null
            && entityContext.getEntity().fallDistance > CATCH_FALL) {
            return CATCH;
        }
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float fallDistance) {
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        long now = level.getGameTime();
        Long last = (level.isClientSide ? WADING_CLIENT : WADING_SERVER).put(entity, now);
        if (last != null && last == now) {
            return;
        }
        Vec3 motion = entity.getDeltaMovement();
        double up = motion.y < 0 ? motion.y * SINK : motion.y > 0 ? Math.max(motion.y, CLIMB) : 0;
        entity.setDeltaMovement(motion.x * WADE, up, motion.z * WADE);
        entity.resetFallDistance();
        RandomSource random = level.getRandom();
        boolean entering = last == null || now - last > PLOP_GAP;
        if (level instanceof ServerLevel server && entering) {
            server.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SkylinersRegistry.BALL_PIT_PLOP.get(), SoundSource.BLOCKS,
                1.0F, 0.8F + random.nextFloat() * 0.4F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), entity.getX(), entity.getY(), entity.getZ(),
                PLOP_BALLS, 0.3, 0.1, 0.3, 0.15);
        } else if (level.isClientSide && (entity.xOld != entity.getX() || entity.zOld != entity.getZ()) && random.nextFloat() < RUSTLE_CHANCE) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), entity.getX(), entity.getY() + RUSTLE_HEIGHT, entity.getZ(),
                random.nextDouble() - 0.5, 0.2, random.nextDouble() - 0.5);
        }
    }
}
