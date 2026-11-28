package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LedColour;
import dev.skyliners.block.LedMode;
import dev.skyliners.block.LedPanelBlock;
import dev.skyliners.block.LedPanelBlockEntity;
import dev.skyliners.block.LedSetting;
import dev.skyliners.block.LedStripBlock;
import dev.skyliners.block.ShellBlock;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterLedStrips {
    private static final int ROOM_TURN = 60;
    private static final int TWO_THIRDS = 2;
    private static final int DIM = 1;
    private static final List<Room> ROOMS = List.of(
        new Room(330, new LedSetting(LedColour.SUNSHINE, TWO_THIRDS, LedMode.CHASE)),
        new Room(30, new LedSetting(LedColour.SNOW, TWO_THIRDS, LedMode.STEADY)),
        new Room(90, new LedSetting(LedColour.TANGERINE, LedStripBlock.BRIGHTEST, LedMode.STEADY)),
        new Room(150, new LedSetting(LedColour.SKY, LedStripBlock.BRIGHTEST, LedMode.CHASE)),
        new Room(210, new LedSetting(LedColour.GRAPE, DIM, LedMode.BREATHE)),
        new Room(270, new LedSetting(LedColour.PINK, LedStripBlock.BRIGHTEST, LedMode.CLUB)));
    private static final int PANEL_UP = 2;
    private static final double PANEL_FROM = FreighterLayout.CORRIDOR;
    private static final double PANEL_TO = FreighterLayout.CORRIDOR + 3;
    private static final double DOORWAY = FreighterLayout.CORRIDOR + 1;

    private record Room(int from, LedSetting setting) {
        int to() {
            return from + ROOM_TURN;
        }

        int middle() {
            return from + ROOM_TURN / 2;
        }

        LedPanelBlockEntity.Wedge wedge() {
            return new LedPanelBlockEntity.Wedge(BlockPos.ZERO, from, to());
        }
    }

    private final HullLayout layout;
    private final int deck;
    private final int reach;
    private final int ahead;
    private final double scale;

    private FreighterLedStrips(HullLayout layout, int deck, int reach, int ahead, double scale) {
        this.layout = layout;
        this.deck = deck;
        this.reach = reach;
        this.ahead = ahead;
        this.scale = scale;
    }

    static List<BlockPos> build(HullLayout layout, int deck, int reach, int ahead, double scale) {
        if (!SkylinersConfig.FREIGHTER_LED_STRIPS.get()) {
            return List.of();
        }
        FreighterLedStrips strips = new FreighterLedStrips(layout, deck, reach, ahead, scale);
        List<BlockPos> panels = new ArrayList<>();
        ROOMS.forEach(room -> panels.add(strips.room(room)));
        return panels;
    }

    @Nullable
    private BlockPos room(Room room) {
        BlockPos panel = panelSpot(room);
        if (panel == null) {
            return null;
        }
        List<BlockPos> strips = new ArrayList<>();
        LedPanelBlockEntity.Wedge wedge = room.wedge();
        int across = 2 * reach + 1;
        int along = reach - ahead + 1;
        for (int block = 0; block < across * along; block++) {
            BlockPos at = new BlockPos(block / along - reach, deck + 1, block % along + ahead);
            BlockState strip = inRoom(wedge, at) ? strip(at, room.setting().brightness()) : null;
            if (strip != null) {
                layout.set(at.getX(), at.getY(), at.getZ(), strip);
                strips.add(at);
            }
        }
        if (strips.isEmpty()) {
            return null;
        }
        setPanel(room, panel, strips);
        return panel;
    }

    private boolean inRoom(LedPanelBlockEntity.Wedge wedge, BlockPos at) {
        return Math.hypot(at.getX(), at.getZ()) >= FreighterLayout.CORRIDOR && wedge.contains(at)
            && FreighterShape.nearest(at.getX() / scale, (at.getY() + 0.5) / scale, at.getZ() / scale) != FreighterShape.Part.POD;
    }

    @Nullable
    private BlockState strip(BlockPos at, int brightness) {
        if (!layout.isOpen(at.getX(), at.getY(), at.getZ()) || layout.isOpen(at.getX(), deck, at.getZ())) {
            return null;
        }
        BlockState strip = SkylinersRegistry.LED_STRIP.get().defaultBlockState().setValue(LedStripBlock.CEILING, false)
            .setValue(LedStripBlock.BRIGHTNESS, brightness);
        boolean any = false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean wall = wallAt(at.relative(side));
            strip = strip.setValue(LedStripBlock.WALLS.get(side), wall);
            any |= wall;
        }
        return any ? strip : null;
    }

    private boolean wallAt(BlockPos at) {
        BlockState wall = layout.stateAt(at.getX(), at.getY(), at.getZ());
        return wall.is(SkylinersRegistry.PADDED_BULKHEAD.get()) || wall.getBlock() instanceof ShellBlock;
    }

    @Nullable
    private BlockPos panelSpot(Room room) {
        double turn = Math.toRadians(room.middle());
        return FreighterWalls.nearest(layout, deck + PANEL_UP, room.wedge(), PANEL_FROM, PANEL_TO, Math.sin(turn) * DOORWAY,
            -Math.cos(turn) * DOORWAY, 1);
    }

    private void setPanel(Room room, BlockPos panel, List<BlockPos> strips) {
        Direction behind = FreighterWalls.wallBehind(layout, panel);
        layout.set(panel.getX(), panel.getY(), panel.getZ(),
            SkylinersRegistry.LED_PANEL.get().defaultBlockState().setValue(LedPanelBlock.FACING, behind.getOpposite()));
        BlockPos low = strips.get(0);
        BlockPos high = strips.get(0);
        for (BlockPos strip : strips) {
            low = BlockPos.min(low, strip);
            high = BlockPos.max(high, strip);
        }
        BlockPos from = low.subtract(panel);
        BlockPos to = high.subtract(panel);
        BlockPos axis = new BlockPos(0, deck + 1, 0).subtract(panel);
        layout.fit(panel, (blockEntity, rotation) -> tell(blockEntity, rotation, from, to, axis, room));
    }

    private static void tell(BlockEntity blockEntity, Rotation rotation, BlockPos from, BlockPos to, BlockPos axis, Room room) {
        if (blockEntity instanceof LedPanelBlockEntity panel) {
            float bearingFrom = LedPanelBlockEntity.Wedge.turned(room.from(), rotation);
            float bearingTo = LedPanelBlockEntity.Wedge.turned(room.to(), rotation);
            panel.room(from.rotate(rotation), to.rotate(rotation), axis.rotate(rotation), bearingFrom, bearingTo, room.setting());
        }
    }
}
