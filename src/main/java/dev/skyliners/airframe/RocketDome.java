package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.OrreryBlockEntity;
import dev.skyliners.block.RocketFinish;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;

final class RocketDome implements RocketPiece {
    private static final int SUN_UP = 4;
    private static final int SUN_LEAST = 2;
    private static final double HIGHER_FOR = 0.97;
    private static final double OCULUS_LEAST = 1;
    private static final int SUN_LIGHT = 10;

    private final RocketLayout layout;

    RocketDome(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return layout.rooms() && SkylinersConfig.ROCKET_DOME.get();
    }

    @Override
    public void build() {
        layout.finishNose(RocketFinish.DOME);
        double oculus = opening(layout.domeFloor());
        if (oculus < OCULUS_LEAST) {
            return;
        }
        int sun = sunRow(oculus);
        int tip = tip(sun);
        if (tip <= sun + 1 || !layout.isOpen(0, sun, 0)) {
            return;
        }
        double widest = OrreryBlockEntity.reachIn(oculus, opening(sun + 1));
        double reach = widest >= OrreryBlockEntity.REACH_LEAST ? widest : 0;
        BlockPos mount = new BlockPos(0, tip, 0);
        layout.set(0, tip, 0, SkylinersRegistry.ORRERY.get().defaultBlockState());
        if (reach > 0) {
            layout.set(0, sun, 0, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, SUN_LIGHT));
        }
        double drop = tip - sun;
        BlockPos head = layout.autopilot();
        layout.fit(mount, (blockEntity, rotation) -> {
            if (blockEntity instanceof OrreryBlockEntity orrery) {
                orrery.configure(drop, reach, head == null ? null : head.subtract(mount).rotate(rotation));
            }
        });
    }

    private int sunRow(double oculus) {
        int floor = layout.domeFloor();
        double widest = 0;
        for (int up = SUN_LEAST; up <= SUN_UP; up++) {
            widest = Math.max(widest, OrreryBlockEntity.reachIn(oculus, opening(floor + up + 1)));
        }
        for (int up = SUN_UP; up > SUN_LEAST; up--) {
            if (OrreryBlockEntity.reachIn(oculus, opening(floor + up + 1)) >= widest * HIGHER_FOR) {
                return floor + up;
            }
        }
        return floor + SUN_LEAST;
    }

    private int tip(int sun) {
        for (int y = layout.height(); y > sun; y--) {
            if (layout.isOpen(0, y, 0) && layout.inFrom(0, y, 0, 0)) {
                return y;
            }
        }
        return sun;
    }

    private double opening(int y) {
        int out = (int) Math.ceil(layout.radius()) + 2;
        int side = 2 * out + 1;
        double nearest = out;
        for (int i = 0; i < side * side; i++) {
            int x = i % side - out;
            int z = i / side - out;
            if (!layout.isOpen(x, y, z)) {
                nearest = Math.min(nearest, OrreryBlockEntity.nearAxis(x, z));
            }
        }
        return nearest;
    }
}
