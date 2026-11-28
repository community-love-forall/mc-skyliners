package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class GiantRubberDuckBlockEntity extends BlockEntity {
    public static final int RISE_TICKS = 50;
    private static final int[] CONFETTI_COLOURS = {0xff4060, 0xffd020, 0x40c0ff, 0x60e060, 0xff8020, 0xc060ff};
    private static final int CONFETTI = 30;
    private static final double CONFETTI_SPREAD = 2.0;
    private static final double CONFETTI_HEIGHT = 3.5;
    private static final double CONFETTI_SPEED = 0.2;
    private static final float CONFETTI_SIZE = 1.5F;
    private static final int SPARKS = 60;
    private static final double SPARK_SPREAD = 0.5;
    private static final double SPARK_SPEED = 0.3;
    private static final float SQUEAK_VOLUME = 4.0F;
    private static final double EARSHOT = 16 * SQUEAK_VOLUME;
    private static final float FANFARE_VOLUME = 2.0F;
    private static final float SPLASH_VOLUME = 2.0F;
    private static final float SPLASH_PITCH = 0.6F;
    private static final double CHURN_RADIUS = 1.8;
    private static final int CHURN = 4;
    private static final double WATER_LINE = 0.9;
    private static final long LONG_AGO = -1_000_000;

    private long rose = LONG_AGO;
    private boolean up;
    @Nullable
    private UUID finder;

    public GiantRubberDuckBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.GIANT_RUBBER_DUCK_ENTITY.get(), pos, state);
    }

    void rise(ServerPlayer finder) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        rose = server.getGameTime();
        up = false;
        this.finder = finder.getUUID();
        setChanged();
        server.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        server.playSound(null, getBlockPos(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, SPLASH_VOLUME, SPLASH_PITCH);
    }

    public float risen(double time) {
        float share = (float) Mth.clamp((time - rose) / RISE_TICKS, 0, 1);
        return 1 - (1 - share) * (1 - share);
    }

    void serverTick() {
        if (up || !(level instanceof ServerLevel server) || server.getGameTime() - rose < RISE_TICKS) {
            return;
        }
        up = true;
        setChanged();
        GiantRubberDuckBlock.fill(server, getBlockPos(), getBlockState().getValue(GiantRubberDuckBlock.FACING));
        celebrate(server, Vec3.atBottomCenterOf(getBlockPos()), finder != null && server.getPlayerByUUID(finder) instanceof ServerPlayer player ? player : null);
        finder = null;
    }

    void clientTick() {
        if (level == null || level.getGameTime() - rose >= RISE_TICKS) {
            return;
        }
        RandomSource random = level.random;
        BlockPos pos = getBlockPos();
        for (int i = 0; i < CHURN; i++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double x = pos.getX() + 0.5 + Math.cos(angle) * CHURN_RADIUS;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * CHURN_RADIUS;
            level.addParticle(ParticleTypes.SPLASH, x, pos.getY() + WATER_LINE, z, 0, 0.2, 0);
            level.addParticle(ParticleTypes.BUBBLE, x, pos.getY() + WATER_LINE - random.nextDouble(), z, 0, 0.1, 0);
        }
    }

    static void celebrate(ServerLevel level, Vec3 at, @Nullable ServerPlayer finder) {
        level.playSound(null, at.x, at.y, at.z, SkylinersRegistry.GIANT_RUBBER_DUCK_SQUEAK.get(), SoundSource.BLOCKS, SQUEAK_VOLUME, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, FANFARE_VOLUME, 1.0F);
        double burst = at.y + CONFETTI_HEIGHT;
        for (int colour : CONFETTI_COLOURS) {
            Vector3f rgb = new Vector3f((colour >> 16 & 0xFF) / 255F, (colour >> 8 & 0xFF) / 255F, (colour & 0xFF) / 255F);
            level.sendParticles(new DustParticleOptions(rgb, CONFETTI_SIZE), at.x, burst, at.z, CONFETTI,
                CONFETTI_SPREAD, CONFETTI_SPREAD / 2, CONFETTI_SPREAD, CONFETTI_SPEED);
        }
        level.sendParticles(ParticleTypes.FIREWORK, at.x, burst, at.z, SPARKS, SPARK_SPREAD, SPARK_SPREAD, SPARK_SPREAD, SPARK_SPEED);
        if (finder != null && finder.level() == level && finder.position().distanceTo(SableFlight.toWorld(level, at)) > EARSHOT) {
            finder.playNotifySound(SkylinersRegistry.GIANT_RUBBER_DUCK_SQUEAK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Rose", rose);
        tag.putBoolean("Up", up);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        rose = tag.contains("Rose") ? tag.getLong("Rose") : LONG_AGO;
        up = tag.getBoolean("Up");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
