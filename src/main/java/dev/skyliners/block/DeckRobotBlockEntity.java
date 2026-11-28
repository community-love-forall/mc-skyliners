package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class DeckRobotBlockEntity extends BlockEntity {
    private static final double GREET_RANGE = 5;
    private static final double IDLE_RANGE = 12;
    private static final int LOOK_EVERY = 20;
    private static final int GREET_AGAIN = 200;
    private static final int IDLE_LEAST = 600;
    private static final int IDLE_SPREAD = 900;
    private static final float VOLUME = 0.8F;
    private static final float IDLE_VOLUME = 0.5F;
    private static final float HEAD_EASE = 0.25F;
    private static final float HEAD_STEP = 12;

    public static Consumer<DeckRobotBlockEntity> clientTicker = robot -> { };

    private boolean someoneNear;
    private long quietUntil;
    private long nextIdle = -1;
    private final HeadTurn headYaw = new HeadTurn(HEAD_EASE, HEAD_STEP, true);

    public DeckRobotBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.DECK_ROBOT_ENTITY.get(), pos, state);
    }

    void serverTick(ServerLevel level) {
        long now = level.getGameTime();
        if (Math.floorMod(now + worldPosition.asLong(), LOOK_EVERY) != 0) {
            return;
        }
        if (nextIdle < 0) {
            nextIdle = now + IDLE_LEAST + level.getRandom().nextInt(IDLE_SPREAD);
        }
        Vec3 at = SableFlight.toWorld(level, Vec3.atCenterOf(worldPosition));
        boolean near = anyoneWithin(level, at, GREET_RANGE);
        if (near && !someoneNear && now >= quietUntil) {
            quietUntil = now + GREET_AGAIN;
            beep(level, SkylinersRegistry.ROBOT_CHIRP.get(), VOLUME);
        } else if (now >= nextIdle && anyoneWithin(level, at, IDLE_RANGE)) {
            nextIdle = now + IDLE_LEAST + level.getRandom().nextInt(IDLE_SPREAD);
            beep(level, level.getRandom().nextBoolean() ? SkylinersRegistry.ROBOT_HAPPY.get() : SkylinersRegistry.ROBOT_TRILL.get(), IDLE_VOLUME);
        }
        someoneNear = near;
    }

    void answer(ServerLevel level) {
        beep(level, SkylinersRegistry.ROBOT_TRILL.get(), VOLUME);
    }

    private void beep(ServerLevel level, SoundEvent sound, float volume) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, volume, 1.0F);
    }

    private static boolean anyoneWithin(ServerLevel level, Vec3 at, double range) {
        for (Player player : level.players()) {
            if (!player.isSpectator() && player.position().distanceToSqr(at) < range * range) {
                return true;
            }
        }
        return false;
    }

    void clientTick() {
        headYaw.tick();
        clientTicker.accept(this);
    }

    public void turnHead(float yaw) {
        headYaw.toward(yaw);
    }

    public float headYaw(float partialTick) {
        return headYaw.at(partialTick);
    }
}
