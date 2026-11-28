package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RobotBartenderBlockEntity extends BlockEntity {
    public static Consumer<RobotBartenderBlockEntity> clientTicker = bartender -> { };
    static final int SERVE = 1;
    public static final int SERVE_TICKS = 64;
    private static final long NEVER = -1_000_000;
    private static final float HEAD_EASE = 0.3F;
    private static final float HEAD_STEP = 12;

    private long servedAt = NEVER;
    private long servedBefore = NEVER;
    private final HeadTurn headYaw = new HeadTurn(HEAD_EASE, HEAD_STEP, false);
    private final HeadTurn headPitch = new HeadTurn(HEAD_EASE, HEAD_STEP, false);
    @Nullable
    private UUID lookingAt;

    public RobotBartenderBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ROBOT_BARTENDER_ENTITY.get(), pos, state);
    }

    boolean serve() {
        if (!(level instanceof ServerLevel server) || server.getGameTime() - servedAt < SERVE_TICKS) {
            return false;
        }
        servedAt = server.getGameTime();
        BlockPos pos = getBlockPos();
        server.blockEvent(pos, getBlockState().getBlock(), SERVE, 0);
        server.playSound(null, pos, SkylinersRegistry.BARTENDER_SHAKE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != SERVE) {
            return super.triggerEvent(id, param);
        }
        if (level != null) {
            servedBefore = servedAt;
            servedAt = level.getGameTime();
        }
        return true;
    }

    public long servedAt() {
        return servedAt;
    }

    public long servedBefore() {
        return servedBefore;
    }

    void clientTick() {
        headYaw.tick();
        headPitch.tick();
        clientTicker.accept(this);
    }

    public void turnHead(float yaw, float pitch) {
        headYaw.toward(yaw);
        headPitch.toward(pitch);
    }

    public float headYaw(float partialTick) {
        return headYaw.at(partialTick);
    }

    public float headPitch(float partialTick) {
        return headPitch.at(partialTick);
    }

    @Nullable
    public UUID lookingAt() {
        return lookingAt;
    }

    public void lookAt(@Nullable UUID player) {
        lookingAt = player;
    }
}
