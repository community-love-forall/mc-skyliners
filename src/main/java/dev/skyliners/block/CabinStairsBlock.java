package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * A carpeted stair, as an airliner's staircase between its decks has: two half-height steps to a block, as vanilla
 * stairs have, so each step is half a block up and the stair is walked up without a jump. Each tread is carpeted in
 * the cabin's blue between white stringers, with a slim brushed-steel nosing along its front edge; the risers and
 * the sides are white. FACING is the way it climbs, its upper step on that side.
 *
 * <p>It is a vanilla stair in all but its look, so it behaves as one: set down in water it fills with it, and set
 * against another stair round a corner, this kind or vanilla's, it turns the corner, an inner one inside an L and an
 * outer one round its outside (SHAPE). Turned over (HALF top) it is the underside of the step above it, all white, so
 * a flight's soffit slopes down with it; put down, it turns over the way vanilla stairs do. It outlines and bumps into
 * exactly its steps.
 */
public class CabinStairsBlock extends StairBlock {
    private static final MapCodec<CabinStairsBlock> CODEC = simpleCodec(CabinStairsBlock::new);

    /**
     * White concrete stands in as the block a vanilla stair is made of, which vanilla's stair asks only for its
     * explosion resistance, and that is put back to this stair's own below.
     */
    public CabinStairsBlock(Properties properties) {
        super(Blocks.WHITE_CONCRETE.defaultBlockState(), properties);
    }

    @Override
    public MapCodec<? extends StairBlock> codec() {
        return CODEC;
    }

    /** Its own, from its properties, where a vanilla stair takes the resistance of the block it is made of. */
    @Override
    public float getExplosionResistance() {
        return explosionResistance;
    }

    /** Whether a block is a stair right way up whose steps a rail over it follows: these, the pool's or vanilla's. */
    public static boolean isStep(BlockState state) {
        return state.getBlock() instanceof StairBlock && state.getValue(HALF) == Half.BOTTOM;
    }
}
