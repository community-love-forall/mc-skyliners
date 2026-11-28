package dev.skyliners.engineering;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CoolantValveBlockEntity extends BlockEntity {
    private double shown;
    private double drawnAt = Double.NaN;

    public CoolantValveBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.COOLANT_VALVE_ENTITY.get(), pos, state);
    }

    public double toward(double ticks, int pressure, double ease) {
        double since = Double.isNaN(drawnAt) ? 1 / ease : Math.max(0, Math.min(ticks - drawnAt, 20));
        drawnAt = ticks;
        shown += (pressure - shown) * Math.min(1, ease * since);
        return shown;
    }
}
