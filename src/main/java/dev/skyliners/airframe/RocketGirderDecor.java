package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.GirderDecorBlock;
import dev.skyliners.block.GirderDecorBlock.Kind;
import dev.skyliners.block.GirderDecorBlock.Part;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class RocketGirderDecor implements RocketPiece {
    private static final int FROM = RocketLayout.SHAFT + 2;
    private static final Map<Integer, Hanging> BY_STORY = Map.of(
        RocketEntry.STORY, new Hanging(Kind.MISSION_PATCHES, 2, 1),
        RocketCargoHold.STORY, new Hanging(Kind.CHAIN_HOIST, 3, 1),
        RocketMess.STORY, new Hanging(Kind.POT_RACK, 3, 2),
        RocketBunks.STORY, new Hanging(Kind.FAIRY_LIGHTS, 2, 2),
        RocketGreenhouse.STORY, new Hanging(Kind.HANGING_BASKET, 3, 1),
        RocketPool.STORY, new Hanging(Kind.BUNTING, 2, 2),
        RocketClub.STORY, new Hanging(Kind.SPOTLIGHT, 2, 1),
        RocketLab.STORY, new Hanging(Kind.CABLE_TRAY, 1, 1));

    private record Hanging(Kind kind, int every, int length) {
    }

    private final RocketLayout layout;

    RocketGirderDecor(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return layout.rooms();
    }

    @Override
    public void build() {
        for (Map.Entry<Integer, Hanging> room : BY_STORY.entrySet()) {
            if (room.getKey() < layout.floors().size()) {
                ceiling(room.getValue(), layout.storyTop(room.getKey()));
            }
        }
    }

    private void ceiling(Hanging hanging, int top) {
        for (Direction way : Direction.Plane.HORIZONTAL) {
            int last = lastUnderGirder(way, top);
            int places = 0;
            for (int out = FROM; out + hanging.length() - 1 <= last; out += hanging.every()) {
                hang(hanging, way, top - 1, out, places++);
            }
        }
    }

    private int lastUnderGirder(Direction way, int top) {
        int out = FROM;
        while (girderAt(new BlockPos(0, top, 0).relative(way, out))) {
            out++;
        }
        return out - 1;
    }

    private boolean girderAt(BlockPos at) {
        return layout.stateAt(at.getX(), at.getY(), at.getZ()).is(SkylinersRegistry.STEEL_GIRDER.get());
    }

    private void hang(Hanging hanging, Direction way, int y, int out, int before) {
        BlockPos start = new BlockPos(0, y, 0).relative(way, out);
        for (int along = 0; along < hanging.length(); along++) {
            BlockPos at = start.relative(way, along);
            if (!layout.isOpen(at.getX(), at.getY(), at.getZ())) {
                return;
            }
        }
        GirderDecorBlock decor = SkylinersRegistry.GIRDER_DECOR.get();
        for (int along = 0; along < hanging.length(); along++) {
            BlockPos at = start.relative(way, along);
            layout.set(at.getX(), at.getY(), at.getZ(), decor.hung(hanging.kind(), way.getAxis(), part(hanging, way, along, before)));
        }
    }

    private static Part part(Hanging hanging, Direction way, int along, int before) {
        if (!hanging.kind().twoLooks()) {
            return Part.FIRST;
        }
        if (hanging.length() == 1) {
            return before % 2 == 0 ? Part.FIRST : Part.SECOND;
        }
        boolean runsEastOrSouth = way.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return (along == 0) == runsEastOrSouth ? Part.FIRST : Part.SECOND;
    }
}
