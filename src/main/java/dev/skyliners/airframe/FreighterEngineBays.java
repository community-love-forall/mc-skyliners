package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterEngineBays {
    private static final int ROWS = 2;
    private static final int BULKHEAD_REACH = 6;
    static final int HOUSING_ALONG = 1;
    private static final int EXHAUST_REACH = 6;

    private final HullLayout layout;
    private final int deck;

    FreighterEngineBays(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    void bulkhead(BlockPos relay) {
        BlockState grating = SkylinersRegistry.ENGINE_GRATING.get().defaultBlockState();
        for (int x = relay.getX() - BULKHEAD_REACH; x <= relay.getX() + BULKHEAD_REACH; x++) {
            for (int y = deck + 1; y <= deck + ROWS; y++) {
                fill(x, y, relay.getZ(), grating);
            }
        }
    }

    void housing(@Nullable BlockPos relay, Direction pushes) {
        if (relay == null) {
            return;
        }
        List<BlockPos> run = run(relay, pushes.getOpposite());
        BlockPos to = run.getLast();
        BlockState grating = SkylinersRegistry.ENGINE_GRATING.get().defaultBlockState();
        BlockState top = SkylinersRegistry.HAZARD_PLATE.get().defaultBlockState();
        for (int x = Math.min(relay.getX(), to.getX()); x <= Math.max(relay.getX(), to.getX()); x++) {
            for (int z = relay.getZ() - HOUSING_ALONG; z <= relay.getZ() + HOUSING_ALONG; z++) {
                housingColumn(run, x, z, grating, top);
            }
        }
    }

    private void housingColumn(List<BlockPos> run, int x, int z, BlockState grating, BlockState top) {
        for (int y = deck + 1; y <= deck + ROWS; y++) {
            if (!run.contains(new BlockPos(x, y, z))) {
                fill(x, y, z, y == deck + 1 ? grating : top);
            }
        }
    }

    private List<BlockPos> run(BlockPos relay, Direction exhaust) {
        List<BlockPos> run = new ArrayList<>(List.of(relay, relay.relative(exhaust)));
        for (int out = 0; out < EXHAUST_REACH; out++) {
            BlockPos next = run.getLast().relative(exhaust);
            if (!openInside(next.getX(), next.getY(), next.getZ())) {
                break;
            }
            run.add(next);
        }
        return run;
    }

    private void fill(int x, int y, int z, BlockState state) {
        if (openInside(x, y, z)) {
            layout.set(x, y, z, state);
        }
    }

    private boolean openInside(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) < 0;
    }
}
