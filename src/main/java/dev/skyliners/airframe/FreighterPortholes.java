package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import dev.skyliners.block.StandingWindowBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterPortholes {
    private static final int[] ROWS_UP = {2, 3};
    private static final int APART = 5;
    private static final int SKY_CLEAR = 3;
    private static final Set<FreighterShape.Part> PASSAGES =
        Set.of(FreighterShape.Part.PRONG, FreighterShape.Part.TUBE);
    private static final List<Direction> OUT = List.of(Direction.WEST, Direction.EAST);

    private record Wall(FreighterShape.Part passage, Direction out) {
    }

    private final HullLayout layout;
    private final int deck;
    private final double scale;
    private final Map<Wall, Integer> last = new HashMap<>();

    private FreighterPortholes(HullLayout layout, int deck, double scale) {
        this.layout = layout;
        this.deck = deck;
        this.scale = scale;
    }

    static void build(HullLayout layout, int deck, double scale) {
        if (SkylinersConfig.FREIGHTER_PORTHOLES.get()) {
            new FreighterPortholes(layout, deck, scale).setAll();
        }
    }

    private void setAll() {
        HullLayout.Box box = layout.airBox();
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                setAt(x, z);
            }
        }
    }

    private void setAt(int x, int z) {
        for (Direction out : OUT) {
            Wall wall = wall(x, z, out);
            if (wall != null) {
                setAt(x, z, out, wall);
            }
        }
    }

    private void setAt(int x, int z, Direction out, Wall wall) {
        int y = row(x, z, out);
        Integer before = last.get(wall);
        if (y >= 0 && (before == null || z - before >= APART)) {
            BlockState porthole = SkylinersRegistry.PORTHOLE.get().defaultBlockState()
                .setValue(StandingWindowBlock.FACING, out);
            layout.set(x, y, z, porthole);
            last.put(wall, z);
        }
    }

    @Nullable
    private Wall wall(int x, int z, Direction out) {
        int inside = x - out.getStepX();
        double up = (deck + ROWS_UP[0] + 0.5) / scale;
        FreighterShape.Part passage = FreighterShape.nearest(inside / scale, up, z / scale);
        boolean outer = passage != FreighterShape.Part.PRONG || out.getStepX() == Integer.signum(x);
        return PASSAGES.contains(passage) && outer ? new Wall(passage, out) : null;
    }

    private int row(int x, int z, Direction out) {
        for (int up : ROWS_UP) {
            if (fits(x, deck + up, z, out)) {
                return deck + up;
            }
        }
        return -1;
    }

    private boolean fits(int x, int y, int z, Direction out) {
        int dx = out.getStepX();
        boolean walled = HullLayout.skin(layout.stateAt(x, y + 1, z)) && HullLayout.skin(layout.stateAt(x, y - 1, z));
        boolean flat = facesSky(x, y, z - 1, dx) && facesSky(x, y, z + 1, dx);
        return facesSky(x, y, z, dx) && walled && flat && openInside(x - dx, y, z) && skyOut(x, y, z, dx);
    }

    private boolean facesSky(int x, int y, int z, int dx) {
        BlockState there = layout.stateAt(x, y, z);
        boolean cover = there.is(SkylinersRegistry.FREIGHTER_COVER.get());
        return cover && ShellBlock.shape(there) == ShellGeometry.WHOLE && sky(x + dx, y, z);
    }

    private boolean skyOut(int x, int y, int z, int dx) {
        for (int out = 1; out <= SKY_CLEAR; out++) {
            if (!sky(x + out * dx, y, z)) {
                return false;
            }
        }
        return true;
    }

    private boolean sky(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) > 0;
    }

    private boolean openInside(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) < 0;
    }
}
