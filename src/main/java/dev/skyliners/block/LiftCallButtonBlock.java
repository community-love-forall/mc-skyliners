package dev.skyliners.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.phys.BlockHitResult;

public class LiftCallButtonBlock extends LitButtonBlock implements EntityBlock {
    private static final int CALLED_CHECK_TICKS = 10;
    private static final float BUSY_VOLUME = 0.5F;
    private static final float BUSY_PITCH = 0.6F;

    public LiftCallButtonBlock(BlockSetType type, Properties properties) {
        super(type, properties);
    }

    @Override
    public void press(BlockState state, Level level, BlockPos pos, @Nullable Player player) {
        super.press(state, level, pos, player);
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof LiftCallButtonBlockEntity button) {
            LiftMachineBlockEntity lift = button.lift();
            if (lift != null && !lift.call(server, button.landing())) {
                server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, BUSY_VOLUME, BUSY_PITCH);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(POWERED) && level instanceof ServerLevel server) {
            LostTicks.rearm(server, pos, this, 1);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(POWERED) && called(level, pos)) {
            level.scheduleTick(pos, this, CALLED_CHECK_TICKS);
            return;
        }
        super.tick(state, level, pos, random);
    }

    private static boolean called(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof LiftCallButtonBlockEntity button)) {
            return false;
        }
        LiftMachineBlockEntity lift = button.lift();
        return lift != null && lift.coming(button.landing());
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LiftCallButtonBlockEntity(pos, state);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return false;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 0;
    }
}
