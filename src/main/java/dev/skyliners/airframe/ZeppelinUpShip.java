package dev.skyliners.airframe;

import static dev.skyliners.airframe.ZeppelinShape.*;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BallastValveBlockEntity;
import dev.skyliners.block.BallastValveBlockEntity.Station;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

final class ZeppelinUpShip implements ZeppelinPiece {
    private static final int VALVE_AFT = 2;
    private static final int GROUND = 0;
    private static final double BOW_LINE_ALONG = 12;
    private static final int BOW_LINE_X = 3;
    private static final int BOW_FILE = 2;
    private static final int BOW_OUT = 6;
    private static final int FILE_STEP = 3;
    private static final int CAR_IN = 4;
    private static final int CAR_OUT = 3;
    private static final double FLANK_ACROSS = 12;
    private static final int FLANK_OUT = 8;
    private static final double TAIL_ALONG = 200;
    private static final int TAIL_X = 3;
    private static final int TAIL_OUT = 6;
    private static final int OFFICER_AHEAD = 14;
    private static final int[] SIDES = {-1, 1};

    private final ZeppelinLayout layout;

    ZeppelinUpShip(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.UP_SHIP.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = (int) Math.floor(ringAt(1) * layout.scale()) + VALVE_AFT;
        BlockPos valve = new BlockPos(0, layout.gangwayRow() - 1, z);
        Integer belly = underside(0, z);
        if (belly == null || !layout.isOpen(valve.getX(), valve.getY(), valve.getZ())) {
            return;
        }
        layout.set(valve.getX(), valve.getY(), valve.getZ(), SkylinersRegistry.BALLAST_VALVE.get().defaultBlockState());
        BlockPos outlet = new BlockPos(0, belly, z);
        List<Station> stations = stations();
        layout.fit(valve, (blockEntity, rotation) -> {
            if (blockEntity instanceof BallastValveBlockEntity rigged) {
                rigged.rig(turned(stations, valve, rotation), outlet.subtract(valve).rotate(rotation));
            }
        });
    }

    private List<Station> stations() {
        List<Station> stations = new ArrayList<>();
        ZeppelinLayout.Car car = layout.car();
        stations.add(new Station(new BlockPos(0, GROUND, car.front() - OFFICER_AHEAD), new BlockPos(0, car.floor() + 1, car.front()), null));
        int middle = (int) Math.round(LENGTH * layout.scale() / 2);
        int bow = (int) Math.round(BOW_LINE_ALONG * layout.scale());
        int flank = (int) Math.round(FLANK_ACROSS * layout.scale());
        int tail = (int) Math.round(TAIL_ALONG * layout.scale());
        for (int side : SIDES) {
            for (int man = 0; man < BOW_FILE; man++) {
                int out = BOW_OUT + man * FILE_STEP;
                hullLine(stations, side * BOW_LINE_X, bow, side * out, -out);
            }
            for (int z : new int[]{car.front() + CAR_IN, car.back() - CAR_IN}) {
                BlockPos line = new BlockPos(side * car.half(), car.floor() + 1, z);
                stations.add(new Station(new BlockPos(side * (car.half() + CAR_OUT), GROUND, z), line, line));
            }
            hullLine(stations, side * flank, middle, side * FLANK_OUT, 0);
            hullLine(stations, side * TAIL_X, tail, side * TAIL_OUT, TAIL_OUT);
        }
        return stations;
    }

    private void hullLine(List<Station> stations, int x, int z, int out, int aft) {
        Integer y = underside(x, z);
        if (y != null) {
            BlockPos line = new BlockPos(x, y, z);
            stations.add(new Station(new BlockPos(x + out, GROUND, z + aft), line, line));
        }
    }

    @Nullable
    private Integer underside(int x, int z) {
        double radius = layout.radiusAt(z);
        if (radius <= Math.abs(x) + 1) {
            return null;
        }
        return layout.axis() - (int) Math.ceil(Math.sqrt(radius * radius - x * x)) - 1;
    }

    private static List<Station> turned(List<Station> stations, BlockPos valve, Rotation rotation) {
        List<Station> turned = new ArrayList<>();
        for (Station station : stations) {
            BlockPos line = station.line() == null ? null : station.line().subtract(valve).rotate(rotation);
            turned.add(new Station(station.stand().subtract(valve).rotate(rotation), station.faces().subtract(valve).rotate(rotation), line));
        }
        return turned;
    }
}
