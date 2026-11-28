package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class DiscoBallBlockEntity extends BlockEntity {
    public static Consumer<DiscoBallBlockEntity> clientTicker = ball -> { };
    private static final float TURN = Mth.TWO_PI / 240;
    private static final float SPIN_UP = 0.08F;
    private static final float STOPPED = 0.002F;

    private float turned;
    private float turnedBefore;
    private float speed;
    private float speedBefore;
    private boolean ticked;

    public DiscoBallBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.DISCO_BALL_ENTITY.get(), pos, state);
    }

    void clientTick() {
        float target = getBlockState().getValue(DiscoBallBlock.LIT) ? 1 : 0;
        if (!ticked) {
            ticked = true;
            speed = target;
        }
        speedBefore = speed;
        speed += (target - speed) * SPIN_UP;
        if (target == 0 && speed < STOPPED) {
            speed = 0;
        }
        if (turned > Mth.TWO_PI) {
            turned -= Mth.TWO_PI;
        }
        turnedBefore = turned;
        turned += speed * TURN;
        clientTicker.accept(this);
    }

    public Vec3 middle() {
        return Vec3.atLowerCornerOf(getBlockPos()).add(DiscoBallBlock.centre(getBlockState()));
    }

    public float turned(float partialTick) {
        return Mth.lerp(partialTick, turnedBefore, turned);
    }

    public float power(float partialTick) {
        return Mth.lerp(partialTick, speedBefore, speed);
    }
}
