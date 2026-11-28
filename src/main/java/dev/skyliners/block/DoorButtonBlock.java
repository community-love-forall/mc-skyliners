package dev.skyliners.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;

public class DoorButtonBlock extends LitButtonBlock {
    private static final int REACH = 3;

    public DoorButtonBlock(BlockSetType type, Properties properties) {
        super(type, properties);
    }

    @Override
    public void press(BlockState state, Level level, BlockPos pos, @Nullable Player player) {
        super.press(state, level, pos, player);
        if (level.isClientSide) {
            return;
        }
        PlugDoorBlockEntity door = nearestDoor(level, pos);
        if (door != null) {
            door.use();
        }
    }

    @Nullable
    private static PlugDoorBlockEntity nearestDoor(Level level, BlockPos pos) {
        BlockPos nearest = null;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-REACH, -REACH, -REACH), pos.offset(REACH, REACH, REACH))) {
            if (PlugDoorBlock.isDoor(level.getBlockState(at)) && (nearest == null || at.distSqr(pos) < nearest.distSqr(pos))) {
                nearest = at.immutable();
            }
        }
        return nearest == null ? null : PlugDoorBlockEntity.of(level, nearest);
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
