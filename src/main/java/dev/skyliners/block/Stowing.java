package dev.skyliners.block;

import dev.skyliners.SkylinersConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

public final class Stowing {
    private static final double REACH_PER_SCALE = 80;
    private static final int MOST_WAIT = 20 * 20;

    private final List<BlockPos> stairs = new ArrayList<>();
    private final List<BlockPos> slides = new ArrayList<>();
    private long until;

    public void start(ServerLevel level, BlockPos autopilot) {
        stairs.clear();
        slides.clear();
        List<BlockEntity> found = new ArrayList<>();
        int reach = (int) Math.ceil(REACH_PER_SCALE * SkylinersConfig.SCALE.get());
        for (int chunkX = (autopilot.getX() - reach) >> 4; chunkX <= (autopilot.getX() + reach) >> 4; chunkX++) {
            for (int chunkZ = (autopilot.getZ() - reach) >> 4; chunkZ <= (autopilot.getZ() + reach) >> 4; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
                if (chunk != null) {
                    found.addAll(chunk.getBlockEntities().values());
                }
            }
        }
        for (BlockEntity blockEntity : found) {
            if (blockEntity instanceof AirstairBlockEntity airstairs && !airstairs.folded()) {
                if (airstairs.unfolding()) {
                    airstairs.toggle();
                }
                stairs.add(airstairs.getBlockPos());
            } else if (blockEntity instanceof SlideControlBlockEntity slide && !slide.packed()) {
                slide.stow();
                slides.add(slide.getBlockPos());
            }
        }
        until = level.getGameTime() + MOST_WAIT;
    }

    public boolean waiting(ServerLevel level) {
        if (stairs.isEmpty() && slides.isEmpty()) {
            return false;
        }
        if (level.getGameTime() >= until) {
            stairs.clear();
            slides.clear();
            return false;
        }
        stairs.removeIf(pos -> !(level.getBlockEntity(pos) instanceof AirstairBlockEntity airstairs) || airstairs.folded());
        slides.removeIf(pos -> !(level.getBlockEntity(pos) instanceof SlideControlBlockEntity slide) || slide.packed());
        return !stairs.isEmpty() || !slides.isEmpty();
    }
}
