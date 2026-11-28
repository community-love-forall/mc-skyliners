package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

public class CabinStairsBlock extends StairBlock {
    private static final MapCodec<CabinStairsBlock> CODEC = simpleCodec(CabinStairsBlock::new);

    public CabinStairsBlock(Properties properties) {
        super(Blocks.WHITE_CONCRETE.defaultBlockState(), properties);
    }

    @Override
    public MapCodec<? extends StairBlock> codec() {
        return CODEC;
    }

    @Override
    public float getExplosionResistance() {
        return explosionResistance;
    }

    public static boolean isStep(BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(HALF) == Half.BOTTOM;
    }
}
