package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.FreighterLayout;
import dev.skyliners.block.LegBayBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

public final class PadSearch {
    private static final int STEP = 4;
    private static final int LEVEL = LegBayBlockEntity.MOST_REACH - 1;
    private static final int PLATE_LEVEL = 1;
    private static final double NEAR_PIN = 32;
    private static final int ROUNDS_UNCHANGED = 2;
    private static final int SAMPLE = 1;
    private static final int PER_TICK = 8;
    private static final double SWING = 5;
    private static final double[] SWINGS = {0, -SWING, SWING};
    private static final int REFUSED_WITHIN = 30;

    public record Pad(int x, int z) {
    }

    private enum Fit { YES, NO, UNREAD }

    private record Standing(Fit fit, int ground) {
    }

    private final GroundSurvey ground = new GroundSurvey();
    private final List<int[]> spots = new ArrayList<>();
    private int next;
    private int spotsReach = -1;
    private boolean unread;
    private int readAtRound;
    private boolean overPin;
    private int roundsUnchanged;
    private int pinX = Integer.MIN_VALUE;
    private int pinZ = Integer.MIN_VALUE;
    private double heading;
    private boolean headingFixed;
    @Nullable
    private Pad found;
    private boolean verified;
    private boolean exhausted;
    private final List<Pad> refused = new ArrayList<>();

    private void readySpots() {
        int reach = reach();
        if (reach == spotsReach) {
            return;
        }
        spotsReach = reach;
        spots.clear();
        for (int dx = -reach; dx <= reach; dx += STEP) {
            addRow(dx, reach);
        }
        spots.sort(Comparator.comparingInt(spot -> spot[0] * spot[0] + spot[1] * spot[1]));
    }

    private void addRow(int dx, int reach) {
        for (int dz = -reach; dz <= reach; dz += STEP) {
            if (dx * dx + dz * dz <= reach * reach) {
                spots.add(new int[]{dx, dz});
            }
        }
    }

    void reset() {
        ground.forget();
        pinX = Integer.MIN_VALUE;
        pinZ = Integer.MIN_VALUE;
        headingFixed = false;
        found = null;
        verified = false;
        exhausted = false;
        refused.clear();
    }

    void refuse(int x, int z) {
        refused.add(new Pad(x, z));
        pinX = Integer.MIN_VALUE;
        pinZ = Integer.MIN_VALUE;
    }

    void tick(ServerLevel level, Vec3 middle, int x, int z, double pointing) {
        if (x != pinX || z != pinZ) {
            restart(x, z, pointing);
        }
        overPin = Math.hypot(middle.x - x, middle.z - z) < NEAR_PIN;
        ground.tick(level, middle);
        for (int tried = 0; tried < PER_TICK && found == null && !exhausted; tried++) {
            tryNext(pointing);
        }
    }

    void verify(double pointing) {
        if (found == null || verified) {
            return;
        }
        heading = pointing;
        headingFixed = true;
        if (fits(found.x(), found.z()) == Fit.YES) {
            verified = true;
            return;
        }
        found = null;
        next = 0;
        unread = false;
    }

    @Nullable
    Pad pad() {
        return found;
    }

    boolean verified() {
        return found != null && verified;
    }

    boolean settleAt(int x, int z) {
        if (!verified() || fits(x, z) != Fit.YES) {
            return false;
        }
        found = new Pad(x, z);
        return true;
    }

    double heading() {
        return heading;
    }

    boolean headingFixed() {
        return headingFixed;
    }

    int reach() {
        return SkylinersConfig.FREIGHTER_PAD_REACH.get();
    }

    boolean exhausted() {
        return exhausted;
    }

    private void restart(int x, int z, double pointing) {
        readySpots();
        pinX = x;
        pinZ = z;
        readAtRound = -1;
        roundsUnchanged = 0;
        ground.aim(x, z);
        next = 0;
        unread = false;
        heading = pointing;
        headingFixed = false;
        found = null;
        verified = false;
        exhausted = false;
    }

    private void tryNext(double pointing) {
        if (next >= spots.size()) {
            roundsUnchanged = ground.read() == readAtRound ? roundsUnchanged + 1 : 0;
            exhausted = !unread || overPin && roundsUnchanged >= ROUNDS_UNCHANGED;
            readAtRound = ground.read();
            next = 0;
            unread = false;
            heading = headingFixed ? heading : pointing;
            return;
        }
        int[] spot = spots.get(next++);
        Fit fit = fits(pinX + spot[0], pinZ + spot[1]);
        if (fit == Fit.UNREAD) {
            unread = true;
        } else if (fit == Fit.YES) {
            found = new Pad(pinX + spot[0], pinZ + spot[1]);
            verified = false;
        }
    }

    private Fit fits(int x, int z) {
        if (refused.stream().anyMatch(pad -> Math.hypot(pad.x() - x, pad.z() - z) < REFUSED_WITHIN)) {
            return Fit.NO;
        }
        for (double swing : SWINGS) {
            Fit fit = fits(x, z, heading + swing);
            if (fit != Fit.YES) {
                return fit;
            }
        }
        return Fit.YES;
    }

    private Fit fits(int x, int z, double pointing) {
        double turn = Math.toRadians(pointing);
        double sin = Math.sin(turn);
        double cos = Math.cos(turn);
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        List<FreighterLayout.Offset> feet = FreighterLayout.feet();
        for (int plate = 0; plate < feet.size(); plate += FreighterLayout.FOOT_CELLS) {
            Standing on = standing(feet.subList(plate, plate + FreighterLayout.FOOT_CELLS), x, z, sin, cos);
            if (on.fit() != Fit.YES) {
                return on.fit();
            }
            lowest = Math.min(lowest, on.ground());
            highest = Math.max(highest, on.ground());
        }
        return highest - lowest > LEVEL ? Fit.NO : clearUnder(x, z, sin, cos, highest);
    }

    private Standing standing(List<FreighterLayout.Offset> plate, int x, int z, double sin, double cos) {
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (FreighterLayout.Offset cell : plate) {
            int cellX = atX(x, cell, sin, cos);
            int cellZ = atZ(z, cell, sin, cos);
            GroundSurvey.Patch patch = ground.at(cellX, cellZ);
            if (patch == null) {
                return new Standing(Fit.UNREAD, 0);
            }
            int under = patch.ground(cellX, cellZ);
            if (patch.wet(cellX, cellZ) || patch.top(cellX, cellZ) != under) {
                return new Standing(Fit.NO, 0);
            }
            lowest = Math.min(lowest, under);
            highest = Math.max(highest, under);
        }
        return new Standing(highest - lowest > PLATE_LEVEL ? Fit.NO : Fit.YES, highest);
    }

    private Fit clearUnder(int x, int z, double sin, double cos, int feet) {
        for (FreighterLayout.Offset column : FreighterLayout.underHull(SAMPLE)) {
            int columnX = atX(x, column, sin, cos);
            int columnZ = atZ(z, column, sin, cos);
            GroundSurvey.Patch patch = ground.at(columnX, columnZ);
            if (patch == null) {
                return Fit.UNREAD;
            }
            if (patch.top(columnX, columnZ) > feet + column.up()) {
                return Fit.NO;
            }
        }
        return Fit.YES;
    }

    private static int atX(int x, FreighterLayout.Offset point, double sin, double cos) {
        return x + (int) Math.round(-cos * point.right() + sin * point.astern());
    }

    private static int atZ(int z, FreighterLayout.Offset point, double sin, double cos) {
        return z + (int) Math.round(-sin * point.right() - cos * point.astern());
    }
}
