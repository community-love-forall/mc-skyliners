package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrapDoorBlock;

public class FloorHatchBlock extends TrapDoorBlock {
    private static final MapCodec<FloorHatchBlock> CODEC = simpleCodec(FloorHatchBlock::new);
    private static final int PUFFS = 6;
    private static final double SPREAD = 0.3;

    public FloorHatchBlock(Properties properties) {
        super(SkylinersRegistry.AIRLINER, properties);
    }

    @Override
    public MapCodec<? extends TrapDoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void playSound(@Nullable Player player, Level level, BlockPos pos, boolean isOpened) {
        super.playSound(player, level, pos, isOpened);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, PUFFS, SPREAD, 0.1, SPREAD, 0.02);
        }
    }
}
