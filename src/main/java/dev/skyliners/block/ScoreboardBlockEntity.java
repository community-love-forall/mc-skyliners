package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class ScoreboardBlockEntity extends BlockEntity {
    private static final Loaded<ScoreboardBlockEntity> LOADED = new Loaded<>(ScoreboardBlockEntity.class);
    private static final int COUNT_FROM = 10;
    private static final int LAST_SECONDS = 3;
    private static final int HOLD = 2;
    public static final int COUNTDOWN_TICKS = (COUNT_FROM + HOLD) * SharedConstants.TICKS_PER_SECOND;
    private static final float BEEP_PITCH = 1.0F;
    private static final float LAST_BEEP_PITCH = 1.5F;
    private static final float BEEP_VOLUME = 2.0F;
    private static final int SPARKS = 20;
    private static final double SPARK_SPREAD = 0.4;
    private static final double SPARK_SPEED = 0.08;

    private int home;
    private int guest;
    @Nullable
    private Integer countdown;

    public ScoreboardBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SCOREBOARD_ENTITY.get(), pos, state);
    }

    public static List<ScoreboardBlockEntity> all(Level level) {
        return LOADED.in(level);
    }

    public int home() {
        return home;
    }

    public int guest() {
        return guest;
    }

    public OptionalInt countdown() {
        if (countdown == null) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(Math.max(0, Math.ceilDiv(countdown, SharedConstants.TICKS_PER_SECOND)));
    }

    public Vec3 whereInWorld() {
        Vec3 centre = Vec3.atCenterOf(worldPosition);
        return level == null ? centre : SableFlight.toWorld(level, centre);
    }

    public void add(HoopBlock.Team team, int points) {
        if (team == HoopBlock.Team.HOME) {
            home += points;
        } else {
            guest += points;
        }
        changed();
    }

    public void reset() {
        home = 0;
        guest = 0;
        changed();
    }

    public void startCountdown() {
        countdown = COUNT_FROM * SharedConstants.TICKS_PER_SECOND;
        beep();
        changed();
    }

    public Component describe() {
        return Component.translatable("message.skyliners.scoreboard.score",
            HoopBlock.Team.HOME.label(), home, guest, HoopBlock.Team.GUEST.label());
    }

    void tick() {
        if (countdown == null) {
            return;
        }
        countdown--;
        if (countdown <= -HOLD * SharedConstants.TICKS_PER_SECOND) {
            countdown = null;
            changed();
        } else if (countdown % SharedConstants.TICKS_PER_SECOND == 0) {
            if (countdown > 0) {
                beep();
            } else if (countdown == 0) {
                buzz();
            }
            changed();
        }
    }

    private void beep() {
        if (level instanceof ServerLevel server) {
            Vec3 at = whereInWorld();
            float pitch = countdown <= LAST_SECONDS * SharedConstants.TICKS_PER_SECOND ? LAST_BEEP_PITCH : BEEP_PITCH;
            server.playSound(null, at.x, at.y, at.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, BEEP_VOLUME, pitch);
            server.sendParticles(ParticleTypes.NOTE, at.x, at.y + 0.7, at.z, 1, 0, 0, 0, 0);
        }
    }

    private void buzz() {
        if (level instanceof ServerLevel server) {
            Vec3 at = whereInWorld();
            server.playSound(null, at.x, at.y, at.z, SkylinersRegistry.SCOREBOARD_BUZZER.get(), SoundSource.BLOCKS, BEEP_VOLUME, 1.0F);
            server.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, SPARKS, SPARK_SPREAD, SPARK_SPREAD, SPARK_SPREAD, SPARK_SPEED);
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Home", home);
        tag.putInt("Guest", guest);
        if (countdown != null) {
            tag.putInt("Countdown", countdown);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        home = tag.getInt("Home");
        guest = tag.getInt("Guest");
        countdown = tag.contains("Countdown") ? tag.getInt("Countdown") : null;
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
