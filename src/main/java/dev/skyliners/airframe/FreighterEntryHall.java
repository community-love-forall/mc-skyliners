package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CrossbowRackBlock;
import dev.skyliners.block.LedPanelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class FreighterEntryHall {
    private static final int FROM = 30;
    private static final int TO = 90;
    private static final int RACK_UP = 2;
    private static final double RACK_FROM = FreighterLayout.CORRIDOR;
    private static final double RACK_TO = FreighterLayout.CORRIDOR + 5;
    private static final int RACK_BEARING = 40;
    private static final double RACK_NEAR = FreighterLayout.CORRIDOR + 2;
    private static final int ROOM_BEFORE = 3;

    private FreighterEntryHall() {
    }

    static void build(HullLayout layout, int deck) {
        if (!SkylinersConfig.FREIGHTER_LASER_CROSSBOW.get()) {
            return;
        }
        double turn = Math.toRadians(RACK_BEARING);
        LedPanelBlockEntity.Wedge room = new LedPanelBlockEntity.Wedge(BlockPos.ZERO, FROM, TO);
        double towardX = Math.sin(turn) * RACK_NEAR;
        double towardZ = -Math.cos(turn) * RACK_NEAR;
        BlockPos rack = FreighterWalls.nearest(layout, deck + RACK_UP, room, RACK_FROM, RACK_TO, towardX, towardZ, ROOM_BEFORE);
        Direction behind = rack == null ? null : FreighterWalls.wallBehind(layout, rack);
        if (behind != null) {
            layout.set(rack.getX(), rack.getY(), rack.getZ(),
                SkylinersRegistry.CROSSBOW_RACK.get().defaultBlockState().setValue(CrossbowRackBlock.FACING, behind.getOpposite()));
        }
    }
}
