package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.SpacePoster;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterGallery {
    private static final List<SpacePoster> POSTERS =
        List.of(SpacePoster.EARTHRISE, SpacePoster.BLACK_HOLE, SpacePoster.SOLAR_SYSTEM);
    private static final int APART = 2;
    private static final int[] UP = {2, 1};
    private static final double FROM = -FreighterLayout.BULKHEAD;
    private static final double WALL_SEARCH = FreighterShape.PRONG_OUT_ROOT;
    private static final List<List<Supplier<? extends Block>>> MODELS = List.of(
        List.of(SkylinersRegistry.MODEL_AIRLINER, SkylinersRegistry.MODEL_ZEPPELIN),
        List.of(SkylinersRegistry.MODEL_ROCKET, SkylinersRegistry.MODEL_FREIGHTER));
    private static final PlanterBlock.Plant[] PLANTS = {PlanterBlock.Plant.GREENERY, PlanterBlock.Plant.FLOWERS};
    private static final int TUBE_STEP = 2;
    private static final int TUBE_ENDS = 2;
    private static final int LEDGE_SEARCH = 6;

    private final HullLayout layout;
    private final int deck;
    private final double scale;

    private FreighterGallery(HullLayout layout, int deck, double scale) {
        this.layout = layout;
        this.deck = deck;
        this.scale = scale;
    }

    static void build(HullLayout layout, int deck, double scale) {
        if (SkylinersConfig.FREIGHTER_GALLERY.get()) {
            FreighterGallery gallery = new FreighterGallery(layout, deck, scale);
            gallery.hang();
            gallery.lineTube();
        }
    }

    private void hang() {
        int z = (int) Math.round(FROM * scale);
        int tip = (int) Math.round(FreighterShape.PRONG_TIP * scale);
        for (SpacePoster poster : POSTERS) {
            z = hangFrom(poster, z, tip);
        }
    }

    private int hangFrom(SpacePoster poster, int from, int tip) {
        int half = poster.columns() / 2;
        for (int z = from - (poster.columns() - half - 1); z - half >= tip; z--) {
            if (hangAt(poster, z)) {
                return z - half - 1 - APART;
            }
        }
        return from;
    }

    private boolean hangAt(SpacePoster poster, int z) {
        Integer x = tunnelEdge(z);
        if (x == null) {
            return false;
        }
        for (int up : UP) {
            BlockPos middle = new BlockPos(x, deck + up + poster.rowsUnderMiddle(), z);
            if (FreighterPaintings.hangWhole(layout, deck, poster, middle, Direction.WEST)) {
                return true;
            }
        }
        return false;
    }

    private Integer tunnelEdge(int z) {
        int farthest = (int) Math.round(-WALL_SEARCH * scale);
        boolean pastWall = false;
        for (int x = 0; x >= farthest; x--) {
            boolean open = layout.isOpen(x, deck + 1, z) && !layout.isOpen(x, deck, z);
            if (pastWall && open) {
                return x;
            }
            pastWall |= !layout.isOpen(x, deck + 1, z);
        }
        return null;
    }

    private void lineTube() {
        int middle = (int) Math.round(FreighterShape.TUBE_OUT * scale);
        int from = (int) Math.round(FreighterShape.TUBE_FROM * scale);
        int to = (int) Math.round(FreighterShape.POD_FROM * scale) + TUBE_ENDS;
        int placed = 0;
        for (int z = from; z >= to; z -= TUBE_STEP) {
            int side = placed % 2 == 0 ? 1 : -1;
            BlockPos spot = ledgeAt(middle, z, side);
            if (spot == null) {
                side = -side;
                spot = ledgeAt(middle, z, side);
            }
            if (spot != null) {
                layout.set(spot.getX(), spot.getY(), spot.getZ(), piece(placed, side));
                placed++;
            }
        }
    }

    private BlockState piece(int turn, int side) {
        int pair = turn / 2;
        boolean model = pair % 2 == 0 && pair / 2 < MODELS.size();
        if (model) {
            Block block = MODELS.get(pair / 2).get(turn % 2).get();
            return block.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH);
        }
        Direction across = side > 0 ? Direction.WEST : Direction.EAST;
        return PlanterBlock.planted(SkylinersRegistry.PLANTER.get(), PLANTS[turn % PLANTS.length], across);
    }

    private BlockPos ledgeAt(int middle, int z, int side) {
        for (int out = 0; out <= LEDGE_SEARCH; out++) {
            int x = middle + side * out;
            if (!layout.isOpen(x, deck + 1, z)) {
                return ledgeTop(x, z) && layout.isOpen(x, deck + 2, z) ? new BlockPos(x, deck + 2, z) : null;
            }
        }
        return null;
    }

    private boolean ledgeTop(int x, int z) {
        BlockState ledge = layout.stateAt(x, deck + 1, z);
        return !ledge.isAir() && ledge.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
    }
}
