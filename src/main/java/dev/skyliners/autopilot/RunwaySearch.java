package dev.skyliners.autopilot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;

final class RunwaySearch {
    static final int REACH = 320;
    private static final int SPACING = 24;
    private static final int HEADING_STEP = 15;
    private static final int HEADINGS = 360 / HEADING_STEP;
    private static final int SAMPLES_PER_TICK = 40_000;
    private static final int REST = 10 * 20;
    private static final int PATIENCE = 3;

    enum Outcome {
        LOOKING, FOUND, NOWHERE
    }

    private static final List<int[]> POINTS = points();

    private int next;
    private int resting;
    private int rounds;
    private boolean undecided;
    @Nullable
    private Runway best;
    private int bestObstacles;
    @Nullable
    private Runway found;

    private static List<int[]> points() {
        List<int[]> points = new ArrayList<>();
        int steps = REACH / SPACING;
        for (int i = -steps; i <= steps; i++) {
            addRow(points, i, steps);
        }
        points.sort(Comparator.comparingInt(point -> point[0] * point[0] + point[1] * point[1]));
        return List.copyOf(points);
    }

    private static void addRow(List<int[]> points, int i, int steps) {
        for (int j = -steps; j <= steps; j++) {
            if (i * i + j * j <= steps * steps) {
                points.add(new int[]{i * SPACING, j * SPACING});
            }
        }
    }

    void restart() {
        next = 0;
        resting = 0;
        rounds = 0;
        undecided = false;
        best = null;
        found = null;
    }

    @Nullable
    Runway found() {
        return found;
    }

    Outcome step(GroundSurvey ground, AirlinerShape shape, int pinX, int pinZ, double speed, boolean overflown) {
        if (resting > 0) {
            resting--;
            return Outcome.LOOKING;
        }
        RunwayCheck glance = new RunwayCheck(ground, shape, speed, RunwayCheck.COARSE);
        RunwayCheck close = new RunwayCheck(ground, shape, speed, 1);
        double rollout = RunwayCheck.rollout(speed);
        while (glance.samples() + close.samples() < SAMPLES_PER_TICK && next < POINTS.size() * HEADINGS) {
            Runway runway = candidate(ground, pinX, pinZ, rollout, next++);
            int verdict = runway == null ? RunwayCheck.UNKNOWN : look(glance, close, runway);
            if (verdict == 0) {
                found = runway;
                return Outcome.FOUND;
            }
            weigh(runway, verdict);
        }
        return next < POINTS.size() * HEADINGS ? Outcome.LOOKING : endRound(overflown);
    }

    private int look(RunwayCheck glance, RunwayCheck close, Runway runway) {
        int verdict = glance.check(runway, best == null ? Integer.MAX_VALUE : bestObstacles - 1);
        if (verdict != 0) {
            return verdict;
        }
        int closely = close.check(runway, 0);
        return closely <= 0 ? closely : 1;
    }

    private void weigh(@Nullable Runway runway, int verdict) {
        if (verdict == RunwayCheck.UNKNOWN) {
            undecided = true;
            return;
        }
        if (verdict > 0 && (best == null || verdict < bestObstacles)) {
            best = runway;
            bestObstacles = verdict;
        }
    }

    private Outcome endRound(boolean overflown) {
        if (overflown) {
            rounds++;
        }
        boolean decided = overflown && (!undecided || rounds >= PATIENCE);
        Runway chosen = best;
        next = 0;
        resting = REST;
        undecided = false;
        best = null;
        if (decided && chosen != null) {
            found = chosen;
            return Outcome.FOUND;
        }
        return decided ? Outcome.NOWHERE : Outcome.LOOKING;
    }

    @Nullable
    private static Runway candidate(GroundSurvey ground, int pinX, int pinZ, double rollout, int count) {
        int[] point = POINTS.get(count / HEADINGS);
        int x = pinX + point[0];
        int z = pinZ + point[1];
        GroundSurvey.Patch patch = ground.at(x, z);
        if (patch == null) {
            return null;
        }
        double heading = Math.floorMod(count, HEADINGS) * HEADING_STEP;
        return new Runway(x + 0.5, z + 0.5, heading, patch.top(x, z), rollout);
    }
}
