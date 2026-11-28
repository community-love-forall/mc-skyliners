package dev.skyliners.engineering;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class JumpDriveBlockEntity extends BlockEntity {
    private double turned;
    private double speed;
    private double drawnAt = Double.NaN;

    public JumpDriveBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.JUMP_DRIVE_ENTITY.get(), pos, state);
    }

    public double turned(double ticks, double wanted, double ease) {
        double since = Double.isNaN(drawnAt) ? 0 : Math.max(0, Math.min(ticks - drawnAt, 20));
        drawnAt = ticks;
        speed += (wanted - speed) * Math.min(1, ease * since);
        turned = (turned + speed * since) % 1;
        return turned;
    }
}
