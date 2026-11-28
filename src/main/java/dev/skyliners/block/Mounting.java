package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;

public final class Mounting {
    private Mounting() {
    }

    @Nullable
    public static Direction support(BlockPlaceContext context, Collection<Mount> mounts) {
        List<Direction> supports = supports(context, mounts);
        return supports.isEmpty() ? null : supports.getFirst();
    }

    @Nullable
    public static Direction lightSupport(BlockPlaceContext context, Collection<Mount> mounts) {
        return mounts.contains(Mount.CEILING) && underCable(context) ? Direction.UP : support(context, mounts);
    }

    public static List<Direction> supports(BlockPlaceContext context, Collection<Mount> mounts) {
        List<Direction> supports = new ArrayList<>();
        for (Direction toward : context.getNearestLookingDirections()) {
            if (mounts.contains(Mount.against(toward)) && holds(context, toward)) {
                supports.add(toward);
            }
        }
        return supports;
    }

    public static boolean underCable(BlockPlaceContext context) {
        return context.getLevel().getBlockState(context.getClickedPos().above()).is(SkylinersRegistry.LIGHT_CABLE.get());
    }

    private static boolean holds(BlockPlaceContext context, Direction toward) {
        if (toward == Direction.UP && underCable(context)) {
            return true;
        }
        BlockPos behind = context.getClickedPos().relative(toward);
        BlockState support = context.getLevel().getBlockState(behind);
        return support.getBlock() instanceof ShellBlock
            || support.isFaceSturdy(context.getLevel(), behind, toward.getOpposite(), SupportType.CENTER);
    }
}
