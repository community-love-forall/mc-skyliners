package dev.skyliners.block;

import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class LaunchPadHubBlock extends Block implements EntityBlock {
    public LaunchPadHubBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LaunchPadBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide || placer == null || !(level.getBlockEntity(pos) instanceof LaunchPadBlockEntity hub)) {
            return;
        }
        Vec3 facing = SableFlight.turnToPlot(level, pos, Vec3.atLowerCornerOf(placer.getDirection().getNormal()));
        hub.laid(0, Direction.getNearest(facing.x, 0, facing.z));
        hub.setChanged();
    }
}
