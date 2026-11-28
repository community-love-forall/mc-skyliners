package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LightTone;
import dev.skyliners.block.WallLightBlock;
import java.util.List;

final class RocketWallLights implements RocketPiece {
    private static final double[] ROUNDS = {30, 60, 120, 150, 210, 240, 300, 330};
    private static final int UP = 3;
    private static final int ROOM_ROWS = 2;
    private static final List<Integer> UNLIT = List.of(RocketObservationDeck.STORY);

    private final RocketLayout layout;

    RocketWallLights(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return layout.rooms();
    }

    @Override
    public void build() {
        List<Integer> floors = layout.floors();
        for (int story = 0; story < floors.size(); story++) {
            if (!UNLIT.contains(story)) {
                story(story, floors.get(story));
            }
        }
    }

    private void story(int story, int floor) {
        LightTone tone = story == RocketBunks.STORY ? LightTone.COOL : story == RocketClub.STORY ? LightTone.PINK : LightTone.WARM;
        int y = floor + UP;
        for (double round : ROUNDS) {
            SkinMount mount = SkinMount.find(layout, round, y, ROOM_ROWS);
            if (mount != null) {
                layout.set(mount.at().getX(), y, mount.at().getZ(), SkylinersRegistry.WALL_LIGHT.get().shining(mount.facing(), tone));
            }
        }
    }
}
