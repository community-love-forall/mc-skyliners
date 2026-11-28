package dev.skyliners.cabin;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LightningStrikes {
    private static final double MIN_HEIGHT = 15;
    private static final double CHANCE = 1.0 / (60 * 20);
    private static final double HIGH = 150;
    private static final double HIGH_CHANCE = 2;
    private static final int TRIES = 6;

    public void tick(ServerLevel level, BlockEntity anchor, Vec3 middle, double height) {
        if (!SkylinersConfig.LIGHTNING_STRIKES.get() || height < MIN_HEIGHT || Weather.at(level, middle) != Weather.STORM) {
            return;
        }
        double chance = CHANCE * (height >= HIGH ? HIGH_CHANCE : 1);
        if (level.getRandom().nextDouble() < chance) {
            strike(level, anchor);
        }
    }

    private static void strike(ServerLevel level, BlockEntity anchor) {
        BoundingBox blocks = SableFlight.blocks(level, Vec3.atCenterOf(anchor.getBlockPos()));
        BlockPos struck = blocks == null ? null : extremity(level, blocks, level.getRandom());
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (struck == null || bolt == null) {
            return;
        }
        bolt.setVisualOnly(true);
        bolt.moveTo(SableFlight.toWorld(level, Vec3.atCenterOf(struck)));
        level.addFreshEntity(bolt);
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(anchor)) {
            PacketDistributor.sendToPlayer(player, LightningStrikePayload.INSTANCE);
            player.connection.send(new ClientboundSoundEntityPacket(SkylinersRegistry.RADIO_CRACKLE, SoundSource.AMBIENT, player, 1.0F, 0.8F, seed));
        }
    }

    @Nullable
    private static BlockPos extremity(Level level, BoundingBox blocks, RandomSource random) {
        BlockPos furthest = null;
        double out = -1;
        for (int i = 0; i < TRIES; i++) {
            int x = blocks.minX() + random.nextInt(blocks.getXSpan());
            int z = blocks.minZ() + random.nextInt(blocks.getZSpan());
            BlockPos top = top(level, blocks, x, z);
            double away = Math.max(Math.abs(x - blocks.getCenter().getX()) / (double) blocks.getXSpan(),
                Math.abs(z - blocks.getCenter().getZ()) / (double) blocks.getZSpan());
            if (top != null && away > out) {
                furthest = top;
                out = away;
            }
        }
        return furthest;
    }

    @Nullable
    private static BlockPos top(Level level, BoundingBox blocks, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, blocks.maxY(), z);
        for (; at.getY() >= blocks.minY(); at.move(0, -1, 0)) {
            if (!level.getBlockState(at).isAir()) {
                return at.immutable();
            }
        }
        return null;
    }
}
