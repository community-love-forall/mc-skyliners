package dev.skyliners.exterior;

import dev.skyliners.block.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ExhaustVentBlock extends HullFittingBlock {
    public static final double STACK_MOUTH = 0.5;
    public static final double GRILLE_MOUTH = -0.375;
    private static final float WISP_CHANCE = 0.35F;
    private static final double WISP_SPEED = 0.03;
    private static final double WISP_SPREAD = 0.12;

    private final double mouth;

    public ExhaustVentBlock(Properties properties, Outline outline, double mouth) {
        super(properties, outline);
        this.mouth = mouth;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextFloat() > WISP_CHANCE) {
            return;
        }
        Mount mount = state.getValue(MOUNT);
        Direction out = mount == Mount.WALL ? state.getValue(FACING) : mount == Mount.FLOOR ? Direction.UP : Direction.DOWN;
        Vec3 way = Vec3.atLowerCornerOf(out.getNormal());
        Vec3 from = Vec3.atCenterOf(pos).add(way.scale(mouth))
            .add(random.nextGaussian() * WISP_SPREAD, random.nextGaussian() * WISP_SPREAD, random.nextGaussian() * WISP_SPREAD);
        Vec3 drift = way.scale(WISP_SPEED);
        level.addParticle(ParticleTypes.WHITE_SMOKE, from.x, from.y, from.z, drift.x, drift.y, drift.z);
    }
}
