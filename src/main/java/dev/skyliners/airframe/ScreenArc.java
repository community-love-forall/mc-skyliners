package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CockpitDisplayBlock;
import dev.skyliners.block.CockpitDisplayBlock.Shows;
import dev.skyliners.block.CockpitDisplayBlockEntity;
import dev.skyliners.block.CockpitDisplayBlockEntity.Desk;
import dev.skyliners.block.CockpitDisplayBlockEntity.Link;
import dev.skyliners.block.InstrumentPanelBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

final class ScreenArc {
    private static final double[] TURNS = {22.5, 30, 37.5};
    private static final double[] MIDDLE_WIDTHS = {3, 2};
    private static final double WIDEST = 2;
    private static final double NARROWEST = 1.25;
    private static final double NARROWER = 0.25;
    private static final double FACE_BACK = 0.2;
    private static final double SOLID_SHARE = 0.25;
    private static final double MOST_END = 2.5;
    private static final double END_STEP = 1.0 / 16;
    private static final float BOTTOM = 0.75F;
    private static final float TOP = 1.75F;
    private static final float DESK = 0.5F;

    private final AirframeLayout layout;
    private final int floor;
    private final int screenZ;
    private final double deepest;
    private final Set<BlockPos> clear;

    private record Panel(double leftX, double leftZ, double rightX, double rightZ, Shows shows, Desk desk, double leftCut, double rightCut,
                         double leftEnd, double rightEnd) {
        Panel(double leftX, double leftZ, double rightX, double rightZ, Shows shows, Desk desk, double leftCut, double rightCut) {
            this(leftX, leftZ, rightX, rightZ, shows, desk, leftCut, rightCut, 0, 0);
        }

        double width() {
            return Math.hypot(rightX - leftX, rightZ - leftZ);
        }

        double[] at(double across) {
            double width = width();
            return new double[]{leftX + (rightX - leftX) / width * across, leftZ + (rightZ - leftZ) / width * across};
        }

        double[] out(double distance) {
            double width = width();
            return new double[]{-(rightZ - leftZ) / width * distance, (rightX - leftX) / width * distance};
        }

        Set<BlockPos> face() {
            return new LinkedHashSet<>(along(0));
        }

        Set<BlockPos> screen() {
            Set<BlockPos> room = face();
            room.addAll(along(-CockpitDisplayBlock.DEPTH));
            return room;
        }

        Set<BlockPos> under() {
            double[] back = out(-CockpitDisplayBlock.DEPTH);
            double[] front = out(DESK);
            double[] start = at(-leftEnd);
            double[] finish = at(width() + rightEnd);
            Set<BlockPos> room = new LinkedHashSet<>(squares(start[0] + back[0], start[1] + back[1], finish[0] + back[0], finish[1] + back[1]));
            room.addAll(squares(start[0] + front[0], start[1] + front[1], finish[0] + front[0], finish[1] + front[1]));
            room.addAll(squares(start[0] + back[0], start[1] + back[1], start[0] + front[0], start[1] + front[1]));
            room.addAll(squares(finish[0] + back[0], finish[1] + back[1], finish[0] + front[0], finish[1] + front[1]));
            return room;
        }

        List<BlockPos> along(double distance) {
            double[] by = out(distance);
            return squares(leftX + by[0], leftZ + by[1], rightX + by[0], rightZ + by[1]);
        }

        double[][] footprint() {
            double[] back = out(-CockpitDisplayBlock.DEPTH);
            double[] front = out(DESK);
            double[] start = at(-leftEnd);
            double[] finish = at(width() + rightEnd);
            double[] frontStart = at(-leftEnd + leftCut);
            double[] frontFinish = at(width() + rightEnd - rightCut);
            return new double[][]{
                {start[0] + back[0], start[1] + back[1]},
                {finish[0] + back[0], finish[1] + back[1]},
                {frontFinish[0] + front[0], frontFinish[1] + front[1]},
                {frontStart[0] + front[0], frontStart[1] + front[1]}
            };
        }

        BlockPos holder() {
            return new BlockPos(Mth.floor((leftX + rightX) / 2), 0, Mth.floor((leftZ + rightZ) / 2));
        }

        Panel showing(Shows what) {
            return new Panel(leftX, leftZ, rightX, rightZ, what, desk, leftCut, rightCut, leftEnd, rightEnd);
        }

        Panel holding(Desk to) {
            return new Panel(leftX, leftZ, rightX, rightZ, shows, to, leftCut, rightCut, leftEnd, rightEnd);
        }

        Panel cut(double left, double right) {
            return new Panel(leftX, leftZ, rightX, rightZ, shows, desk, left, right, leftEnd, rightEnd);
        }

        Panel ending(double left, double right) {
            return new Panel(leftX, leftZ, rightX, rightZ, shows, desk, leftCut, rightCut, left, right);
        }
    }

    private record Plan(Panel middle, List<Panel[]> pairs, double turn) {
        double width() {
            double width = middle.width();
            for (Panel[] pair : pairs) {
                width += pair[0].width() + pair[1].width();
            }
            return width;
        }

        List<Panel> panels() {
            List<Panel> panels = new ArrayList<>(List.of(middle));
            pairs.forEach(pair -> panels.addAll(List.of(pair)));
            return panels;
        }
    }

    ScreenArc(AirframeLayout layout, int floor, int screenZ, double deepest, Set<BlockPos> clear) {
        this.layout = layout;
        this.floor = floor;
        this.screenZ = screenZ;
        this.deepest = deepest;
        this.clear = clear;
    }

    double fit() {
        Plan plan = best();
        return plan == null || plan.pairs().isEmpty() ? 0 : plan.pairs().size() * 100 + plan.width();
    }

    boolean apply(Map<Link, BlockPos> controls) {
        Plan plan = best();
        if (plan == null || plan.pairs().isEmpty()) {
            return false;
        }
        List<Panel> panels = withEnds(withDesks(plan));
        Map<BlockPos, Double> covered = covered(panels);
        for (Panel panel : panels) {
            standUp(panel, covered);
        }
        for (Panel panel : panels) {
            hold(panel, controls, covered);
        }
        desk(plan);
        return true;
    }

    private static List<Panel> withDesks(Plan plan) {
        Plan cut = mitred(plan);
        List<Panel> panels = new ArrayList<>();
        panels.add(cut.middle().holding(Desk.AUTOPILOT));
        Panel[] inner = cut.pairs().get(0);
        if (cut.pairs().size() == 1) {
            panels.add(inner[0].showing(Shows.MAP).holding(Desk.GROUND));
            panels.add(inner[1].showing(Shows.CAMERA).holding(Desk.TILLER));
            return panels;
        }
        Panel[] outer = cut.pairs().get(1);
        panels.add(inner[0].showing(Shows.FLIGHT).holding(Desk.TILLER));
        panels.add(inner[1].showing(Shows.FLIGHT).holding(Desk.TILLER));
        panels.add(outer[0].showing(Shows.MAP).holding(Desk.GROUND));
        panels.add(outer[1].showing(Shows.CAMERA).holding(Desk.CAMERA));
        return panels;
    }

    private List<Panel> withEnds(List<Panel> panels) {
        Panel port = panels.stream().min(Comparator.comparingDouble(Panel::leftX)).orElseThrow();
        Panel starboard = panels.stream().max(Comparator.comparingDouble(Panel::rightX)).orElseThrow();
        return panels.stream().map(panel -> panel.ending(panel == port ? endRoom(panel, -1) : 0, panel == starboard ? endRoom(panel, 1) : 0)).toList();
    }

    private double endRoom(Panel panel, int side) {
        double room = 0;
        while (room + END_STEP <= MOST_END && clearPast(panel, side, room + END_STEP)) {
            room += END_STEP;
        }
        return room;
    }

    private boolean clearPast(Panel panel, int side, double past) {
        double[] end = panel.at(side < 0 ? -past : panel.width() + past);
        for (double depth : new double[]{-CockpitDisplayBlock.DEPTH, 0, DESK}) {
            double[] by = panel.out(depth);
            if (!layout.isOpen(Mth.floor(end[0] + by[0]), floor, Mth.floor(end[1] + by[1]))) {
                return false;
            }
        }
        return true;
    }

    private static Plan mitred(Plan plan) {
        double cut = DESK * Math.tan(Math.toRadians(plan.turn() / 2));
        List<Panel[]> pairs = new ArrayList<>();
        for (int step = 0; step < plan.pairs().size(); step++) {
            Panel[] pair = plan.pairs().get(step);
            double outer = step + 1 < plan.pairs().size() ? cut : 0;
            pairs.add(new Panel[]{pair[0].cut(outer, cut), pair[1].cut(cut, outer)});
        }
        return new Plan(plan.middle().cut(cut, cut), pairs, plan.turn());
    }

    @Nullable
    private Plan best() {
        Plan best = null;
        for (double middleWidth : MIDDLE_WIDTHS) {
            for (double turn : TURNS) {
                Plan plan = plan(middleWidth, turn);
                best = plan != null && better(plan, best) ? plan : best;
            }
        }
        return best;
    }

    private static boolean better(Plan plan, @Nullable Plan than) {
        if (than == null || plan.pairs().size() != than.pairs().size()) {
            return than == null || plan.pairs().size() > than.pairs().size();
        }
        return plan.width() > than.width() + 1e-6;
    }

    @Nullable
    private Plan plan(double middleWidth, double turn) {
        double faceZ = screenZ + FACE_BACK;
        double left = 0.5 - middleWidth / 2;
        Panel middle = new Panel(left, faceZ, left + middleWidth, faceZ, Shows.SYSTEMS, Desk.NONE, 0, 0);
        if (!fits(middle, Set.of())) {
            return null;
        }
        Plan best = new Plan(middle, List.of(), turn);
        for (double inner = WIDEST; inner > NARROWEST - NARROWER / 2; inner -= NARROWER) {
            Plan plan = withPairs(middle, turn, inner);
            best = better(plan, best) ? plan : best;
        }
        return best;
    }

    private Plan withPairs(Panel middle, double turn, double innerWidth) {
        Set<BlockPos> taken = new HashSet<>(blocks(middle));
        Panel[] inner = pair(0, turn, innerWidth, middle, middle);
        if (!fits(inner[0], taken) || !fits(inner[1], taken)) {
            return new Plan(middle, List.of(), turn);
        }
        taken.addAll(blocks(inner[0]));
        taken.addAll(blocks(inner[1]));
        Panel[] outer = widestPair(1, turn, inner[0], inner[1], taken);
        return new Plan(middle, outer == null ? List.<Panel[]>of(inner) : List.of(inner, outer), turn);
    }

    @Nullable
    private Panel[] widestPair(int step, double turn, Panel captainInside, Panel firstOfficerInside, Set<BlockPos> taken) {
        for (double width = WIDEST; width > NARROWEST - NARROWER / 2; width -= NARROWER) {
            Panel[] pair = pair(step, turn, width, captainInside, firstOfficerInside);
            if (fits(pair[0], taken) && fits(pair[1], taken)) {
                return pair;
            }
        }
        return null;
    }

    private static Panel[] pair(int step, double turn, double width, Panel captainInside, Panel firstOfficerInside) {
        double angle = Math.toRadians(turn * (step + 1));
        double across = Math.cos(angle) * width;
        double back = Math.sin(angle) * width;
        Panel captain = new Panel(captainInside.leftX - across, captainInside.leftZ + back, captainInside.leftX, captainInside.leftZ, Shows.FLIGHT,
            Desk.NONE, 0, 0);
        Panel firstOfficer = new Panel(firstOfficerInside.rightX, firstOfficerInside.rightZ, firstOfficerInside.rightX + across,
            firstOfficerInside.rightZ + back, Shows.FLIGHT, Desk.NONE, 0, 0);
        return new Panel[]{captain, firstOfficer};
    }

    private boolean fits(Panel panel, Set<BlockPos> taken) {
        double[] front = panel.out(DESK);
        if (Math.max(panel.leftZ, panel.rightZ) + Math.max(front[1], 0) > screenZ + deepest) {
            return false;
        }
        for (BlockPos block : blocks(panel)) {
            boolean free = taken.contains(block) || layout.isOpen(block.getX(), block.getY(), block.getZ());
            if (!free || clear.contains(new BlockPos(block.getX(), 0, block.getZ()))) {
                return false;
            }
        }
        return true;
    }

    private List<BlockPos> blocks(Panel panel) {
        List<BlockPos> blocks = new ArrayList<>();
        panel.under().forEach(square -> blocks.add(square.offset(0, floor, 0)));
        panel.screen().forEach(square -> blocks.add(square.offset(0, floor + 1, 0)));
        return blocks;
    }

    private void standUp(Panel panel, Map<BlockPos, Double> covered) {
        panel.under().forEach(square -> layout.set(square.getX(), floor, square.getZ(), part(panel, square, covered)));
        panel.face().forEach(square -> layout.set(square.getX(), floor + 1, square.getZ(), part(panel, square, covered)));
    }

    private static Map<BlockPos, Double> covered(List<Panel> panels) {
        Map<BlockPos, Double> covered = new HashMap<>();
        for (Panel panel : panels) {
            double[][] footprint = panel.footprint();
            panel.under().forEach(square -> covered.merge(square, coverage(footprint, square.getX(), square.getZ()), Double::sum));
        }
        return covered;
    }

    private static double coverage(double[][] outline, int squareX, int squareZ) {
        List<double[]> inside = List.of(outline);
        inside = clip(inside, 0, squareX, 1);
        inside = clip(inside, 0, squareX + 1, -1);
        inside = clip(inside, 1, squareZ, 1);
        inside = clip(inside, 1, squareZ + 1, -1);
        double area = 0;
        for (int i = 0; i < inside.size(); i++) {
            double[] from = inside.get(i);
            double[] to = inside.get((i + 1) % inside.size());
            area += from[0] * to[1] - to[0] * from[1];
        }
        return Math.abs(area) / 2;
    }

    private static List<double[]> clip(List<double[]> outline, int axis, double at, int keep) {
        List<double[]> kept = new ArrayList<>();
        for (int i = 0; i < outline.size(); i++) {
            double[] from = outline.get(i);
            double[] to = outline.get((i + 1) % outline.size());
            double fromSide = (from[axis] - at) * keep;
            double toSide = (to[axis] - at) * keep;
            if (fromSide >= 0) {
                kept.add(from);
            }
            if (fromSide >= 0 != toSide >= 0) {
                double share = fromSide / (fromSide - toSide);
                kept.add(new double[]{from[0] + (to[0] - from[0]) * share, from[1] + (to[1] - from[1]) * share});
            }
        }
        return kept;
    }

    private void hold(Panel panel, Map<Link, BlockPos> controls, Map<BlockPos, Double> covered) {
        BlockPos holder = panel.holder().offset(0, floor, 0);
        layout.set(holder.getX(), holder.getY(), holder.getZ(), part(panel, panel.holder(), covered).setValue(CockpitDisplayBlock.HOLDER, true));
        double middleX = holder.getX() + 0.5;
        double middleZ = holder.getZ() + 0.5;
        CockpitDisplayBlockEntity.Panel where = new CockpitDisplayBlockEntity.Panel((float) (panel.leftX - middleX), (float) (panel.leftZ - middleZ),
            (float) (panel.rightX - middleX), (float) (panel.rightZ - middleZ), BOTTOM, TOP, DESK, (float) panel.leftCut, (float) panel.rightCut,
            (float) panel.leftEnd, (float) panel.rightEnd);
        layout.fit(holder, (blockEntity, rotation) -> {
            if (blockEntity instanceof CockpitDisplayBlockEntity display) {
                display.configure(where, panel.desk(), turned(controls, holder, rotation));
            }
        });
    }

    private static Map<Link, BlockPos> turned(Map<Link, BlockPos> controls, BlockPos holder, Rotation rotation) {
        Map<Link, BlockPos> links = new EnumMap<>(Link.class);
        controls.forEach((link, at) -> links.put(link, at.subtract(holder).rotate(rotation)));
        return links;
    }

    private void desk(Plan plan) {
        Panel captainOuter = plan.pairs().get(plan.pairs().size() - 1)[0];
        Panel firstOfficerOuter = plan.pairs().get(plan.pairs().size() - 1)[1];
        int back = Mth.floor(Math.max(captainOuter.leftZ, firstOfficerOuter.rightZ));
        BlockState desk = SkylinersRegistry.INSTRUMENT_PANEL.get().defaultBlockState().setValue(InstrumentPanelBlock.BLANK, true);
        for (BlockPos block : BlockPos.betweenClosed(Mth.floor(captainOuter.leftX) - 1, floor, screenZ, Mth.floor(firstOfficerOuter.rightX) + 1,
            floor, back)) {
            if (layout.isOpen(block.getX(), block.getY(), block.getZ()) && behind(plan, block.getX() + 0.5, block.getZ() + 0.5)) {
                layout.set(block.getX(), block.getY(), block.getZ(), desk);
            }
        }
    }

    private static boolean behind(Plan plan, double x, double z) {
        boolean captainSide = x < plan.middle().leftX;
        Panel outer = plan.pairs().get(plan.pairs().size() - 1)[captainSide ? 0 : 1];
        double outerX = captainSide ? outer.leftX : outer.rightX;
        double outerZ = captainSide ? outer.leftZ : outer.rightZ;
        if (captainSide ? x < outerX : x > outerX) {
            return z < outerZ;
        }
        for (Panel panel : plan.panels()) {
            double share = (x - panel.leftX) / (panel.rightX - panel.leftX);
            if (share >= 0 && share <= 1) {
                return z < panel.leftZ + share * (panel.rightZ - panel.leftZ);
            }
        }
        return false;
    }

    private static BlockState part(Panel panel, BlockPos square, Map<BlockPos, Double> covered) {
        return SkylinersRegistry.COCKPIT_DISPLAY.get().defaultBlockState()
            .setValue(CockpitDisplayBlock.FACING, Direction.SOUTH)
            .setValue(CockpitDisplayBlock.SHOWS, panel.shows())
            .setValue(CockpitDisplayBlock.SOLID, covered.getOrDefault(square, 0.0) >= SOLID_SHARE);
    }

    private static List<BlockPos> squares(double x0, double z0, double x1, double z1) {
        List<BlockPos> squares = new ArrayList<>();
        for (BlockPos square : BlockPos.betweenClosed(Mth.floor(Math.min(x0, x1)), 0, Mth.floor(Math.min(z0, z1)), Mth.floor(Math.max(x0, x1)), 0,
            Mth.floor(Math.max(z0, z1)))) {
            if (CockpitDisplayBlock.crossesSquare(x0, z0, x1, z1, square.getX(), square.getZ())) {
                squares.add(square.immutable());
            }
        }
        return squares;
    }
}
