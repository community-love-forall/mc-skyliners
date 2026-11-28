package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.NavLightBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinLights implements ZeppelinPiece {
    private static final int BULB_SPACING = 4;
    private static final double BEACON_SHARE = 0.5;
    private static final Direction[] FINS = {Direction.UP, Direction.DOWN, Direction.EAST, Direction.WEST};

    private final ZeppelinLayout layout;

    ZeppelinLights(ZeppelinLayout layout) {
        this.layout = layout;
    }

    private int finFarthest() {
        return (int) Math.ceil((RADIUS + FIN_SPAN) * layout.scale()) + 2;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.NAVIGATION_LIGHTS.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        for (BlockPos car : layout.engineCars()) {
            engineCarLight(car);
        }
        tailLight();
        int bulbsTo = layout.length();
        for (Direction way : FINS) {
            BlockPos tip = finTip(way);
            if (tip == null) {
                continue;
            }
            finStrobe(tip, way);
            bulbsTo = way == Direction.UP ? tip.getZ() : bulbsTo;
        }
        bellyBeacon();
        crownBulbs(bulbsTo);
    }

    private void engineCarLight(BlockPos middle) {
        int side = Integer.signum(middle.getX());
        int x = middle.getX();
        while (!layout.isOpen(x + side, middle.getY(), middle.getZ())) {
            x += side;
        }
        NavLightBlock.Kind kind = side > 0 ? NavLightBlock.Kind.GREEN : NavLightBlock.Kind.RED;
        light(x + side, middle.getY(), middle.getZ(), side > 0 ? Direction.EAST : Direction.WEST, kind);
    }

    private void tailLight() {
        int axis = layout.axis();
        for (int z = layout.length() + 1; z > 0; z--) {
            if (!layout.isOpen(0, axis, z)) {
                light(0, axis, z + 1, Direction.SOUTH, NavLightBlock.Kind.WHITE);
                return;
            }
        }
    }

    private void finStrobe(BlockPos tip, Direction way) {
        BlockPos at = way == Direction.DOWN ? tip.south() : tip.relative(way);
        light(at.getX(), at.getY(), at.getZ(), way == Direction.DOWN ? Direction.SOUTH : way, NavLightBlock.Kind.STROBE);
    }

    @Nullable
    private BlockPos finTip(Direction way) {
        BlockPos tip = null;
        int farthest = 0;
        for (int z = (int) Math.floor(FIN_ROOT_FRONT * layout.scale()); z <= Math.ceil(FIN_ROOT_BACK * layout.scale()); z++) {
            int out = finOut(way, z);
            if (out > 0 && out >= farthest) {
                farthest = out;
                tip = new BlockPos(way.getStepX() * out, layout.axis() + way.getStepY() * out, z);
            }
        }
        return tip;
    }

    private int finOut(Direction way, int z) {
        int out = 0;
        for (int k = 1; k <= finFarthest(); k++) {
            int x = way.getStepX() * k;
            int y = layout.axis() + way.getStepY() * k;
            if (layout.stateAt(x, y, z).is(SkylinersRegistry.ZEPPELIN_FABRIC.get()) && !layout.inHull(x, y, z)) {
                out = k;
            }
        }
        return out;
    }

    private void bellyBeacon() {
        int z = (int) Math.round(layout.length() * BEACON_SHARE);
        int y = 1;
        while (y < layout.axis() && layout.stateAt(0, y, z).isAir()) {
            y++;
        }
        light(0, y - 1, z, Direction.DOWN, NavLightBlock.Kind.BEACON);
    }

    private void crownBulbs(int to) {
        for (int z = 0; z < to; z += BULB_SPACING) {
            int top = layout.axis() + finFarthest();
            while (top > layout.axis() && layout.stateAt(0, top, z).isAir()) {
                top--;
            }
            BlockState under = layout.stateAt(0, top, z);
            if (under.is(SkylinersRegistry.ZEPPELIN_COVER.get()) || under.is(SkylinersRegistry.ZEPPELIN_FABRIC.get())) {
                light(0, top + 1, z, Direction.UP, NavLightBlock.Kind.BULB);
            }
        }
    }

    private void light(int x, int y, int z, Direction facing, NavLightBlock.Kind kind) {
        if (y >= 0 && layout.isOpen(x, y, z)) {
            layout.set(x, y, z, SkylinersRegistry.NAV_LIGHT.get().defaultBlockState().setValue(NavLightBlock.FACING, facing).setValue(NavLightBlock.KIND, kind));
            layout.fixToCover(x, y, z, facing.getOpposite());
        }
    }
}
