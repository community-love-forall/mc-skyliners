package dev.skyliners.item;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Mount;
import dev.skyliners.block.Mounting;
import dev.skyliners.block.WallLightBlock;
import java.util.EnumSet;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class LightFittingItem extends BlockItem {
    public LightFittingItem(Properties properties) {
        super(SkylinersRegistry.HALO_LIGHT.get(), properties);
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        if (Mounting.underCable(context)) {
            BlockState halo = SkylinersRegistry.HALO_LIGHT.get().defaultBlockState();
            return canPlace(context, halo) ? halo : null;
        }
        for (Direction toward : Mounting.supports(context, EnumSet.allOf(Mount.class))) {
            BlockState state = shapeAgainst(toward);
            if (canPlace(context, state)) {
                return state;
            }
        }
        return null;
    }

    private static BlockState shapeAgainst(Direction toward) {
        return switch (toward) {
            case UP -> SkylinersRegistry.HALO_LIGHT.get().defaultBlockState();
            case DOWN -> SkylinersRegistry.FLOOR_LIGHT.get().defaultBlockState();
            default -> SkylinersRegistry.WALL_LIGHT.get().defaultBlockState().setValue(WallLightBlock.FACING, toward.getOpposite());
        };
    }

    @Override
    public void registerBlocks(Map<Block, Item> blocks, Item item) {
        super.registerBlocks(blocks, item);
        blocks.put(SkylinersRegistry.WALL_LIGHT.get(), item);
        blocks.put(SkylinersRegistry.FLOOR_LIGHT.get(), item);
    }
}
