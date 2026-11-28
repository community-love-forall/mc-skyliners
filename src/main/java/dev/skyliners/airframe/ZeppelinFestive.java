package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.NavLightBlock;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinFestive implements ZeppelinPiece {
    private static final double FAIRY_SPACING = 8;
    private static final NavLightBlock.Kind[] FAIRY = {
        NavLightBlock.Kind.FAIRY_RED, NavLightBlock.Kind.FAIRY_GOLD, NavLightBlock.Kind.FAIRY_GREEN, NavLightBlock.Kind.FAIRY_BLUE
    };
    private static final double WREATH_INNER = 5.5;
    private static final double WREATH_OUTER = 7.5;
    private static final int BERRY_ONE_IN = 7;
    private static final int NOSE_DEPTH = 40;

    private final ZeppelinLayout layout;

    ZeppelinFestive(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return options.livery() == Livery.FESTIVE;
    }

    @Override
    public void build() {
        for (int ring = 0; ring <= CELLS; ring++) {
            fairyLights((int) Math.floor(ringAt(ring) * layout.scale()));
        }
        wreath();
        star();
    }

    private void fairyLights(int z) {
        double radius = layout.radiusAt(z);
        int count = (int) Math.floor(2 * Math.PI * radius / FAIRY_SPACING);
        for (int k = 0; k < count; k++) {
            double round = 2 * Math.PI * k / count;
            fairyLight(z, round, FAIRY[k % FAIRY.length]);
        }
    }

    private void fairyLight(int z, double round, NavLightBlock.Kind kind) {
        double across = Math.sin(round);
        double up = Math.cos(round);
        Direction out = Math.abs(across) > Math.abs(up) ? (across > 0 ? Direction.EAST : Direction.WEST) : (up > 0 ? Direction.UP : Direction.DOWN);
        double radius = layout.radiusAt(z) + 2;
        BlockPos outer = null;
        for (double r = radius; r > 0 && outer == null; r -= 0.5) {
            BlockPos at = new BlockPos((int) Math.round(across * r), (int) Math.round(layout.axis() + up * r), z);
            if (layout.stateAt(at.getX(), at.getY(), at.getZ()).is(SkylinersRegistry.ZEPPELIN_COVER.get())) {
                outer = at;
            }
        }
        BlockPos light = outer == null ? null : outer.relative(out);
        if (light != null && light.getY() >= 0 && layout.isOpen(light.getX(), light.getY(), light.getZ())) {
            layout.set(light.getX(), light.getY(), light.getZ(),
                SkylinersRegistry.NAV_LIGHT.get().defaultBlockState().setValue(NavLightBlock.FACING, out).setValue(NavLightBlock.KIND, kind));
            layout.fixToCover(light.getX(), light.getY(), light.getZ(), out.getOpposite());
        }
    }

    private void wreath() {
        BlockState spruce = SkylinersRegistry.FESTIVE_GARLAND.get().defaultBlockState();
        BlockState red = SkylinersRegistry.FESTIVE_BOW.get().defaultBlockState();
        int reach = (int) Math.ceil(WREATH_OUTER);
        for (BlockPos across : BlockPos.betweenClosed(-reach, layout.axis() - reach, 0, reach, layout.axis() + reach, 0)) {
            double from = Math.hypot(across.getX(), across.getY() - layout.axis());
            if (from < WREATH_INNER || from > WREATH_OUTER) {
                continue;
            }
            boolean bow = across.getY() < layout.axis() - WREATH_INNER && Math.abs(across.getX()) <= 1;
            boolean berry = Math.floorMod(HashCommon.mix(across.asLong()), (long) BERRY_ONE_IN) == 0;
            onNose(across.getX(), across.getY(), bow || berry ? red : spruce);
        }
    }

    private void onNose(int x, int y, BlockState state) {
        int front = front(x, y);
        if (front >= 0 && layout.isOpen(x, y, front - 1)) {
            layout.set(x, y, front - 1, state);
            layout.fixToCover(x, y, front - 1, Direction.SOUTH);
        }
    }

    private int front(int x, int y) {
        for (int z = -1; z < NOSE_DEPTH; z++) {
            if (layout.stateAt(x, y, z).is(SkylinersRegistry.ZEPPELIN_COVER.get())) {
                return z;
            }
        }
        return -1;
    }

    private void star() {
        BlockPos beacon = ZeppelinSkyDeck.beacon(layout);
        BlockState there = layout.stateAt(beacon.getX(), beacon.getY(), beacon.getZ());
        if (there.is(SkylinersRegistry.NAV_LIGHT.get())) {
            layout.set(beacon.getX(), beacon.getY(), beacon.getZ(), there.setValue(NavLightBlock.KIND, NavLightBlock.Kind.STAR));
        }
    }
}
