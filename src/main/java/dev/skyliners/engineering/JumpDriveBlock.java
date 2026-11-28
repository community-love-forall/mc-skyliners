package dev.skyliners.engineering;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class JumpDriveBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<JumpDriveBlock> CODEC = simpleCodec(JumpDriveBlock::new);
    public static final EnumProperty<Drive> DRIVE = EnumProperty.create("drive", Drive.class);
    private static final int SPOOL_TICKS = 60;
    private static final int RUN_TICKS = 120;
    private static final float SPUTTER_CHANCE = 0.35F;
    private static final int COUGH_TICKS = 50;
    private static final float COUGH_VOLUME = 0.5F;
    private static final float BUSY_VOLUME = 0.4F;
    private static final float VOLUME = 1.0F;
    private static final int REST_GLOW = 4;
    private static final int SPOOL_GLOW = 9;
    private static final int RUN_GLOW = 13;
    private static final int SPUTTER_GLOW = 6;
    private static final double CORE_UP = 1.9;
    private static final double PARTICLE_SPREAD = 0.4;
    private static final double MOTE_RISE = 0.04;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 6, 15), Block.box(5, 6, 5, 11, 16, 11),
        Block.box(-6.4, 16, -6.4, 22.4, 32, 22.4));

    public enum Drive implements StringRepresentable {
        REST, SPOOLING, RUNNING, SPUTTERING;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public JumpDriveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DRIVE, Drive.REST));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DRIVE);
    }

    public static int glow(BlockState state) {
        return switch (state.getValue(DRIVE)) {
            case REST -> REST_GLOW;
            case SPOOLING -> SPOOL_GLOW;
            case RUNNING -> RUN_GLOW;
            case SPUTTERING -> SPUTTER_GLOW;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || player.isSpectator()) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        switch (state.getValue(DRIVE)) {
            case REST -> step(server, pos, state, Drive.SPOOLING, SkylinersRegistry.JUMP_DRIVE_SPOOL.get(), SPOOL_TICKS);
            case SPUTTERING -> thump(server, pos, state);
            default -> busy(server, pos);
        }
        return InteractionResult.SUCCESS;
    }

    private void busy(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, BUSY_VOLUME, 1.0F);
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    private void thump(ServerLevel level, BlockPos pos, BlockState state) {
        level.getBlockTicks().clearArea(new BoundingBox(pos));
        level.playSound(null, pos, SkylinersRegistry.JUMP_DRIVE_THUMP.get(), SoundSource.BLOCKS, VOLUME, 1.0F);
        step(level, pos, state, Drive.RUNNING, SkylinersRegistry.JUMP_DRIVE_JUMP.get(), RUN_TICKS);
    }

    private void step(ServerLevel level, BlockPos pos, BlockState state, Drive drive, SoundEvent sound, int ticks) {
        level.setBlock(pos, state.setValue(DRIVE, drive), Block.UPDATE_ALL);
        level.playSound(null, pos, sound, SoundSource.BLOCKS, VOLUME, 1.0F);
        if (ticks > 0) {
            level.scheduleTick(pos, this, ticks);
        }
    }

    public static void spoolForJump(ServerLevel level, @Nullable BlockPos pos) {
        BlockState state = pos == null ? null : level.getBlockState(pos);
        if (state != null && state.getBlock() instanceof JumpDriveBlock && state.getValue(DRIVE) == Drive.REST) {
            level.setBlock(pos, state.setValue(DRIVE, Drive.SPOOLING), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.JUMP_DRIVE_SPOOL.get(), SoundSource.BLOCKS, VOLUME, 1.0F);
        }
    }

    public static void fireForJump(ServerLevel level, @Nullable BlockPos pos) {
        BlockState state = pos == null ? null : level.getBlockState(pos);
        if (state != null && state.getBlock() instanceof JumpDriveBlock drive) {
            level.getBlockTicks().clearArea(new BoundingBox(pos));
            drive.step(level, pos, state, Drive.RUNNING, SkylinersRegistry.JUMP_DRIVE_JUMP.get(), RUN_TICKS);
        }
    }

    public static void spinDown(ServerLevel level, @Nullable BlockPos pos) {
        BlockState state = pos == null ? null : level.getBlockState(pos);
        if (state != null && state.getBlock() instanceof JumpDriveBlock && state.getValue(DRIVE) == Drive.SPOOLING) {
            level.setBlock(pos, state.setValue(DRIVE, Drive.REST), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Drive drive = state.getValue(DRIVE);
        if (drive == Drive.SPOOLING) {
            spooled(level, pos, state, random);
        } else if (drive == Drive.RUNNING) {
            level.setBlock(pos, state.setValue(DRIVE, Drive.REST), Block.UPDATE_ALL);
        } else if (drive == Drive.SPUTTERING) {
            cough(level, pos);
        }
    }

    private void cough(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, COUGH_VOLUME, 0.6F);
        level.scheduleTick(pos, this, COUGH_TICKS);
    }

    private void spooled(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (random.nextFloat() < SPUTTER_CHANCE) {
            step(level, pos, state, Drive.SPUTTERING, SkylinersRegistry.JUMP_DRIVE_SPUTTER.get(), COUGH_TICKS);
        } else {
            step(level, pos, state, Drive.RUNNING, SkylinersRegistry.JUMP_DRIVE_JUMP.get(), RUN_TICKS);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Drive drive = state.getValue(DRIVE);
        if (drive == Drive.REST) {
            return;
        }
        Vec3 at = new Vec3(pos.getX() + 0.5 + random.nextGaussian() * PARTICLE_SPREAD, pos.getY() + CORE_UP,
            pos.getZ() + 0.5 + random.nextGaussian() * PARTICLE_SPREAD);
        switch (drive) {
            case RUNNING -> level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + random.nextGaussian() * PARTICLE_SPREAD, at.z, 0, 0, 0);
            case SPOOLING -> level.addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, 0, MOTE_RISE, 0);
            default -> level.addParticle(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 0, MOTE_RISE, 0);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new JumpDriveBlockEntity(pos, state);
    }
}
