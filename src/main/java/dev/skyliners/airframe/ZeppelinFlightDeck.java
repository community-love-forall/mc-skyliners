package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CarrierLeverBlock;
import dev.skyliners.block.NavLightBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinFlightDeck implements ZeppelinPiece {
    private static final int HALF_WIDTH = 7;
    private static final int DECK_LENGTH = 60;
    private static final int GAP = 4;
    private static final int CLAMP_OUT = 3;
    private static final int CLAMP_ALONG = 9;
    private static final int DASH = 2;
    private static final int EDGE_LIGHTS = 10;
    private static final int LOOK_FROM = 3;

    private final ZeppelinLayout layout;

    ZeppelinFlightDeck(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.FLYING_CARRIER.get();
    }

    @Override
    public void build() {
        int aft = Math.min(ZeppelinSkyDeck.front(layout) - GAP, (int) Math.floor(TAPER * LENGTH * layout.scale()));
        int front = aft - DECK_LENGTH + 1;
        int y = deckRow(front, aft);
        for (int z = front; z <= aft; z++) {
            clearBulb(z);
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++) {
                layout.coverUnder(x, y, z);
                layout.set(x, y, z, deckAt(x, z, front).defaultBlockState());
            }
        }
        int middle = (front + aft) / 2;
        for (int side = -1; side <= 1; side += 2) {
            layout.set(side * CLAMP_OUT, y, middle - CLAMP_ALONG, SkylinersRegistry.DECK_CLAMP.get().defaultBlockState());
            layout.set(side * CLAMP_OUT, y, middle + CLAMP_ALONG, SkylinersRegistry.DECK_CLAMP.get().defaultBlockState());
            for (int z = front; z < aft; z += EDGE_LIGHTS) {
                bulb(side * HALF_WIDTH, y + 1, z);
            }
            bulb(side * HALF_WIDTH, y + 1, aft);
        }
        layout.set(-HALF_WIDTH, y + 1, front + 1, SkylinersRegistry.CARRIER_LEVER.get().defaultBlockState().setValue(CarrierLeverBlock.FACING, Direction.NORTH));
    }

    private int deckRow(int front, int aft) {
        int highest = layout.axis();
        for (int z = front; z <= aft; z++) {
            highest = Math.max(highest, crownTop(z));
        }
        return highest + 1;
    }

    private int crownTop(int z) {
        int top = layout.axis() + (int) Math.ceil(RADIUS * layout.scale()) + LOOK_FROM;
        while (top > layout.axis() && !crown(layout.stateAt(0, top, z))) {
            top--;
        }
        return top;
    }

    private void clearBulb(int z) {
        int over = crownTop(z) + 1;
        if (layout.stateAt(0, over, z).is(SkylinersRegistry.NAV_LIGHT.get())) {
            layout.clear(0, over, z);
        }
    }

    private static boolean crown(BlockState state) {
        return state.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || state.is(SkylinersRegistry.ZEPPELIN_FABRIC.get());
    }

    private static Block deckAt(int x, int z, int front) {
        boolean edge = Math.abs(x) == HALF_WIDTH;
        boolean dash = x == 0 && (z - front) / DASH % 2 == 0;
        return edge || dash ? SkylinersRegistry.FLIGHT_DECK_STRIPE.get() : SkylinersRegistry.FLIGHT_DECK.get();
    }

    private void bulb(int x, int y, int z) {
        layout.set(x, y, z, SkylinersRegistry.NAV_LIGHT.get().defaultBlockState().setValue(NavLightBlock.FACING, Direction.UP)
            .setValue(NavLightBlock.KIND, NavLightBlock.Kind.BULB));
    }
}
