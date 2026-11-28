package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class HelmBlockEntity extends BlockEntity {
    private static final float NOTCH = (float) (Math.PI / 4);
    private static final float SWING = 0.25F;

    private float angle;
    private float lastAngle;
    private boolean placed;

    public HelmBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.HELM_ENTITY.get(), pos, state);
    }

    void clientTick() {
        float wanted = (float) (HelmBlock.turn(getBlockState()) * HelmBlock.MOST * NOTCH);
        if (!placed) {
            placed = true;
            angle = wanted;
        }
        lastAngle = angle;
        angle += (wanted - angle) * SWING;
    }

    public float angle(float partialTick) {
        return Mth.lerp(partialTick, lastAngle, angle);
    }
}
