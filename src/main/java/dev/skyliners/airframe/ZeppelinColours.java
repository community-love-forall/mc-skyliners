package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FlagHalyardBlock;
import dev.skyliners.block.FlagstaffBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinColours implements ZeppelinPiece {
    private static final int AFT = 2;
    private static final int STAFF_HEIGHT = 15;

    private final ZeppelinLayout layout;

    ZeppelinColours(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SHIPS_COLOURS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = ZeppelinSkyDeck.station(layout) + AFT;
        int deck = ZeppelinSkyDeck.floor(layout);
        if (!layout.stateAt(0, deck, z).is(SkylinersRegistry.ZEPPELIN_CATWALK.get()) || !clear(deck, z)) {
            return;
        }
        layout.set(0, deck + 1, z, SkylinersRegistry.FLAG_HALYARD.get().defaultBlockState().setValue(FlagHalyardBlock.FACING, Direction.SOUTH));
        BlockState staff = SkylinersRegistry.FLAGSTAFF.get().defaultBlockState();
        for (int y = deck + 2; y <= deck + STAFF_HEIGHT; y++) {
            layout.set(0, y, z, staff.setValue(FlagstaffBlock.TOP, y == deck + STAFF_HEIGHT));
        }
    }

    private boolean clear(int deck, int z) {
        for (int y = deck + 1; y <= deck + STAFF_HEIGHT; y++) {
            if (!layout.isOpen(0, y, z)) {
                return false;
            }
        }
        return true;
    }
}
