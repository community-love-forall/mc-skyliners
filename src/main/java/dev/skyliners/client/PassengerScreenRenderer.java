package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.block.PassengerScreenBlock;
import dev.skyliners.block.PassengerScreenBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2d;
import org.joml.Vector3d;

public class PassengerScreenRenderer implements BlockEntityRenderer<PassengerScreenBlockEntity> {
    private static final float FACE = -0.5F + PassengerScreenBlock.DEPTH / 16F + 0.002F;
    private static final double HALF_WIDTH = PassengerScreenBlock.WIDTH / 32.0 - 1 / 32.0;
    private static final double HALF_HEIGHT = PassengerScreenBlock.HEIGHT / 32.0 - 1 / 32.0;
    private static final double HEADER = 0.07;
    private static final double FOOTER = 0.055;
    private static final double STRIPE = 0.004;
    private static final int COLUMNS = 3;
    private static final int ROWS = 2;
    private static final double MARGIN = 0.012;
    private static final double PAD = 0.012;
    private static final double LABEL_DROP = 0.03;
    private static final double FIGURE_DROP = 0.015;
    private static final double UNIT_GAP = 0.008;
    private static final double WELCOME_Y = 0.04;
    private static final double STANDBY_Y = -0.05;
    private static final float BASELINE = 2.5F;
    private static final float LAYER = 0.001F;
    private static final float TEXT_LIFT = 0.004F;
    private static final float TITLE = 1 / 300F;
    private static final float SMALL = 1 / 330F;
    private static final float FIGURE = 1 / 150F;
    private static final float WELCOME = 1 / 190F;
    private static final int DIGIT = 7;
    private static final float SHARP = 3;
    private static final float GONE = 2;
    private static final float FAINTEST = 0.1F;
    private static final long FORGET = 1200;
    private static final int SEA_LEVEL = 63;
    private static final double KMH_PER_BLOCK_A_SECOND = 3.6;
    private static final double LEVEL = 1.5;
    private static final double STEADY = 0.05;
    private static final double MOVING = 1.0;
    private static final double METRES_UP_TO = 1000;
    private static final double TENTHS_UP_TO = 100_000;
    private static final String KEY = "screen.skyliners.passenger_screen.";
    private static final long PAGE_TICKS = 200;
    private static final double ROUTE_STEP = 8;
    private static final int MOST_ROUTE = 2000;

    private static final int BACKGROUND = 0xFF081226;
    private static final int BAND = 0xFF10254A;
    private static final int TILE = 0xFF132D59;
    private static final int LABEL = 0xFF8FB4D6;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int ACCENT = 0xFF46C8F0;
    private static final int CLIMB = 0xFF46E070;
    private static final int SINK = 0xFFF2B830;

    private static final Tile[] TILES = tiles();

    static final double FLIGHT_MAP_WIDTH = 2 * HALF_WIDTH;
    private static final double FLIGHT_MAP_TOP = HALF_WIDTH - HEADER - STRIPE;
    private static final double FLIGHT_MAP_BOTTOM = FLIGHT_MAP_TOP - FLIGHT_MAP_WIDTH * RouteMap.HEIGHT / RouteMap.WIDTH;
    private static final int[] FLIGHT_MAP_READINGS = {0, 1, 5};
    private static final Tile[] FLIGHT_MAP_TILES = flightMapTiles();

    private static final Map<UUID, Flight> FLIGHTS = new HashMap<>();
    private static List<ScreenDrawing.Label> standby = List.of();
    private static long standbyLaidOut = Long.MIN_VALUE;

    private record Tile(double x0, double y0, double x1, double y1) {
    }

    private record Reading(String label, String figure, @Nullable String unit, int colour) {
    }

    @Override
    public boolean shouldRender(PassengerScreenBlockEntity screen, Vec3 camera) {
        follow(screen);
        Direction facing = screen.getBlockState().getValue(PassengerScreenBlock.FACING);
        return Sight.facing(screen.getBlockPos(), facing, FACE, camera, getViewDistance());
    }

    @Override
    public void render(PassengerScreenBlockEntity screen, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (SpaceWeatherSky.blackedOut()) {
            return;
        }
        Level level = screen.getLevel();
        if (level == null) {
            return;
        }
        Direction facing = screen.getBlockState().getValue(PassengerScreenBlock.FACING);
        Flight flight = follow(screen);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0, 0, FACE);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, -HALF_HEIGHT, HALF_WIDTH, HALF_HEIGHT, 0, BACKGROUND);
        long now = DrawingClock.wholeTicks();
        boolean map = flight != null && now / PAGE_TICKS % 2 == 1;
        if (map) {
            header(shapes, matrix, HALF_HEIGHT);
            flight.map(level, now).draw(buffers, matrix, -HALF_WIDTH, -HALF_HEIGHT, HALF_WIDTH, HALF_HEIGHT - HEADER - STRIPE, LAYER);
        } else if (flight != null) {
            panels(shapes, matrix);
        }
        text(pose, buffers, font -> flight == null ? standby(font, now) : map ? flight.mapPage(font, now) : flight.page(font, now));
        pose.popPose();
    }

    static void drawFlightMap(@Nullable Flight flight, Level level, PoseStack pose, MultiBufferSource buffers) {
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, -HALF_WIDTH, HALF_WIDTH, HALF_WIDTH, 0, BACKGROUND);
        long now = DrawingClock.wholeTicks();
        if (flight != null) {
            header(shapes, matrix, HALF_WIDTH);
            for (Tile tile : FLIGHT_MAP_TILES) {
                ScreenDrawing.rect(shapes, matrix, tile.x0(), tile.y0(), tile.x1(), tile.y1(), LAYER, TILE);
            }
            flight.map(level, now).draw(buffers, matrix, -HALF_WIDTH, FLIGHT_MAP_BOTTOM, HALF_WIDTH, FLIGHT_MAP_TOP, LAYER);
        }
        text(pose, buffers, font -> flight == null ? standby(font, now) : flight.flightMapPage(font, now));
    }

    private static void text(PoseStack pose, MultiBufferSource buffers, Function<Font, List<ScreenDrawing.Label>> layout) {
        float strength = Math.clamp((Sight.pixels(pose.last(), DIGIT * FIGURE) - GONE) / (SHARP - GONE), 0F, 1F);
        if (strength < FAINTEST) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int alpha = Math.round(255 * strength);
        for (ScreenDrawing.Label label : layout.apply(font)) {
            label.draw(font, pose, buffers, TEXT_LIFT, alpha);
        }
    }

    @Nullable
    static Flight follow(BlockEntity screen) {
        Level level = screen.getLevel();
        UUID airliner = level != null ? SableClient.airliner(screen) : null;
        if (airliner == null) {
            return null;
        }
        long now = DrawingClock.wholeTicks();
        Flight flight = FLIGHTS.get(airliner);
        if (flight == null) {
            forgetOld(now);
            flight = new Flight(airliner, now);
            FLIGHTS.put(airliner, flight);
        }
        flight.follow(screen, now);
        return flight;
    }

    private static void forgetOld(long now) {
        Iterator<Flight> each = FLIGHTS.values().iterator();
        while (each.hasNext()) {
            Flight old = each.next();
            if (old.forgotten(now)) {
                old.close();
                each.remove();
            }
        }
    }

    private static List<ScreenDrawing.Label> standby(Font font, long now) {
        if (standbyLaidOut != now) {
            standbyLaidOut = now;
            standby = List.of(
                ScreenDrawing.Label.of(font, Component.translatable(KEY + "welcome"), 0, WELCOME_Y, WELCOME, WHITE, ScreenDrawing.Align.CENTRE),
                ScreenDrawing.Label.of(font, Component.translatable(KEY + "standby"), 0, STANDBY_Y, SMALL, ACCENT, ScreenDrawing.Align.CENTRE));
        }
        return standby;
    }

    private static void header(VertexConsumer shapes, Matrix4f matrix, double top) {
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, top - HEADER, HALF_WIDTH, top, LAYER, BAND);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, top - HEADER - STRIPE, HALF_WIDTH, top - HEADER, LAYER, ACCENT);
    }

    private static void panels(VertexConsumer shapes, Matrix4f matrix) {
        header(shapes, matrix, HALF_HEIGHT);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, -HALF_HEIGHT, HALF_WIDTH, -HALF_HEIGHT + FOOTER, LAYER, BAND);
        for (Tile tile : TILES) {
            ScreenDrawing.rect(shapes, matrix, tile.x0(), tile.y0(), tile.x1(), tile.y1(), LAYER, TILE);
        }
    }

    private static List<ScreenDrawing.Label> header(Font font, String title, String status, double top) {
        List<ScreenDrawing.Label> text = new ArrayList<>();
        double header = top - HEADER / 2;
        text.add(ScreenDrawing.Label.of(font, Component.translatable(KEY + title), -HALF_WIDTH + MARGIN, header, TITLE, WHITE, ScreenDrawing.Align.LEFT));
        text.add(ScreenDrawing.Label.of(font, Component.translatable(KEY + "status." + status), HALF_WIDTH - MARGIN, header, TITLE, ACCENT,
            ScreenDrawing.Align.RIGHT));
        return text;
    }

    private static List<ScreenDrawing.Label> flightInfo(Font font, Reading[] readings, String status, long flightTicks) {
        List<ScreenDrawing.Label> text = header(font, "title", status, HALF_HEIGHT);
        for (int i = 0; i < TILES.length; i++) {
            reading(font, text, TILES[i], readings[i]);
        }
        double footer = -HALF_HEIGHT + FOOTER / 2;
        text.add(ScreenDrawing.Label.of(font, Component.translatable(KEY + "flight_time", time(flightTicks)), -HALF_WIDTH + MARGIN, footer, SMALL, LABEL,
            ScreenDrawing.Align.LEFT));
        text.add(ScreenDrawing.Label.of(font, Component.translatable(KEY + "cameras"), HALF_WIDTH - MARGIN, footer, SMALL, ACCENT, ScreenDrawing.Align.RIGHT));
        return text;
    }

    private static void reading(Font font, List<ScreenDrawing.Label> text, Tile tile, Reading reading) {
        text.add(ScreenDrawing.Label.of(font, Component.translatable(KEY + reading.label()), tile.x0() + PAD, tile.y1() - LABEL_DROP, SMALL, LABEL,
            ScreenDrawing.Align.LEFT));
        Component figure = Component.literal(reading.figure());
        Component unit = reading.unit() != null ? Component.translatable(KEY + reading.unit()) : Component.empty();
        double unitWidth = font.width(unit) * SMALL;
        double gap = reading.unit() != null ? UNIT_GAP : 0;
        double room = tile.x1() - tile.x0() - 2 * PAD - unitWidth - gap;
        float size = (float) Math.min(FIGURE, room / Math.max(1, font.width(figure)));
        double figureWidth = font.width(figure) * size;
        double left = (tile.x0() + tile.x1() - figureWidth - gap - unitWidth) / 2;
        double y = (tile.y0() + tile.y1()) / 2 - FIGURE_DROP;
        text.add(ScreenDrawing.Label.of(font, figure, left, y, size, reading.colour(), ScreenDrawing.Align.LEFT));
        text.add(ScreenDrawing.Label.of(font, unit, left + figureWidth + gap, y - BASELINE * (size - SMALL), SMALL, LABEL, ScreenDrawing.Align.LEFT));
    }

    private static Reading[] readings(SableClient.Ride ride, Trip trip) {
        Vector3d velocity = ride.velocity();
        double climb = velocity.y;
        String arrow = climb > STEADY ? "▲ " : climb < -STEADY ? "▼ " : "";
        int climbColour = climb > STEADY ? CLIMB : climb < -STEADY ? SINK : WHITE;
        double track = trip.track();
        boolean heading = !Double.isNaN(track);
        double distance = trip.distance();
        return new Reading[]{
            new Reading("altitude", whole(ride.position().y - SEA_LEVEL), "unit.metres", WHITE),
            new Reading("ground_speed", whole(Math.hypot(velocity.x, velocity.z) * KMH_PER_BLOCK_A_SECOND), "unit.kilometres_per_hour", WHITE),
            new Reading("vertical_speed", arrow + String.format(Locale.ROOT, "%.1f", Math.abs(climb)), "unit.metres_per_second", climbColour),
            new Reading("heading", heading ? String.format(Locale.ROOT, "%03d°", Math.round(track) % 360) : "---",
                heading ? "compass." + Math.round(track / 45) % 8 : null, WHITE),
            new Reading("height", whole(trip.wheelHeight(ride)), "unit.metres", WHITE),
            distance < METRES_UP_TO ? new Reading("distance", whole(distance), "unit.metres", WHITE)
                : new Reading("distance", distance < TENTHS_UP_TO ? String.format(Locale.ROOT, "%.1f", distance / 1000) : whole(distance / 1000),
                    "unit.kilometres", WHITE)
        };
    }

    private static String whole(double value) {
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    private static String time(long ticks) {
        long seconds = ticks / 20;
        return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    private static Tile[] tiles() {
        double top = HALF_HEIGHT - HEADER - STRIPE - MARGIN;
        double bottom = -HALF_HEIGHT + FOOTER + MARGIN;
        double width = (2 * HALF_WIDTH - (COLUMNS + 1) * MARGIN) / COLUMNS;
        double height = (top - bottom - (ROWS - 1) * MARGIN) / ROWS;
        Tile[] tiles = new Tile[COLUMNS * ROWS];
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                double x0 = -HALF_WIDTH + MARGIN + column * (width + MARGIN);
                double y1 = top - row * (height + MARGIN);
                tiles[row * COLUMNS + column] = new Tile(x0, y1 - height, x0 + width, y1);
            }
        }
        return tiles;
    }

    private static Tile[] flightMapTiles() {
        double top = FLIGHT_MAP_BOTTOM - MARGIN;
        double bottom = -HALF_WIDTH + MARGIN;
        double width = (FLIGHT_MAP_WIDTH - (FLIGHT_MAP_READINGS.length + 1) * MARGIN) / FLIGHT_MAP_READINGS.length;
        Tile[] tiles = new Tile[FLIGHT_MAP_READINGS.length];
        for (int column = 0; column < tiles.length; column++) {
            double x0 = -HALF_WIDTH + MARGIN + column * (width + MARGIN);
            tiles[column] = new Tile(x0, bottom, x0 + width, top);
        }
        return tiles;
    }

    static final class Flight implements AutoCloseable {
        private final UUID airliner;
        private final Trip trip = new Trip();
        @Nullable
        private SableClient.Ride ride;
        @Nullable
        private RouteMap map;
        private List<ScreenDrawing.Label> mapPage = List.of();
        private long mapLaidOut = Long.MIN_VALUE;
        private List<ScreenDrawing.Label> flightMapPage = List.of();
        private long flightMapLaidOut = Long.MIN_VALUE;
        private long asked;
        private long followed = Long.MIN_VALUE;
        private long laidOut = Long.MIN_VALUE;
        private List<ScreenDrawing.Label> page = List.of();

        Flight(UUID airliner, long now) {
            this.airliner = airliner;
            asked = now;
        }

        void follow(BlockEntity screen, long now) {
            asked = now;
            if (now == followed) {
                return;
            }
            SableClient.Ride found = SableClient.ride(screen);
            if (found != null) {
                followed = now;
                ride = found;
                trip.update(found, now);
                see(screen.getLevel(), found);
            }
        }

        private static void see(@Nullable Level level, SableClient.Ride ride) {
            TerrainMap terrain = level != null ? TerrainMap.of(level) : null;
            if (terrain != null) {
                terrain.see(level, ride.position().x, ride.position().z);
            }
        }

        boolean forgotten(long now) {
            return now < asked || now - asked > FORGET;
        }

        List<ScreenDrawing.Label> page(Font font, long now) {
            if (laidOut != now && ride != null) {
                laidOut = now;
                page = flightInfo(font, readings(ride, trip), trip.status(ride), trip.flightTicks(now));
            }
            return page;
        }

        List<ScreenDrawing.Label> mapPage(Font font, long now) {
            if (mapLaidOut != now && ride != null) {
                mapLaidOut = now;
                mapPage = header(font, "map_title", trip.status(ride), HALF_HEIGHT);
            }
            return mapPage;
        }

        List<ScreenDrawing.Label> flightMapPage(Font font, long now) {
            if (flightMapLaidOut != now && ride != null) {
                flightMapLaidOut = now;
                flightMapPage = header(font, "map_title", trip.status(ride), HALF_WIDTH);
                Reading[] readings = readings(ride, trip);
                for (int i = 0; i < FLIGHT_MAP_TILES.length; i++) {
                    reading(font, flightMapPage, FLIGHT_MAP_TILES[i], readings[FLIGHT_MAP_READINGS[i]]);
                }
            }
            return flightMapPage;
        }

        RouteMap map(Level level, long now) {
            if (map == null) {
                map = new RouteMap(airliner);
            }
            if (ride != null) {
                map.update(level, trip.route(), ride.position().x, ride.position().z, trip.track(), now);
            }
            return map;
        }

        @Override
        public void close() {
            if (map != null) {
                map.close();
                map = null;
            }
        }
    }

    private static final class Trip {
        private final GroundContact ground = new GroundContact();
        @Nullable
        private Vector3d last;
        private boolean airborne;
        private long tookOff = -1;
        private long landed = -1;
        private double distance;
        private final List<Vector2d> route = new ArrayList<>();
        private double track = Double.NaN;

        void update(SableClient.Ride ride, long gameTime) {
            boolean onGround = ground.onGround(ride);
            if (!onGround && !airborne) {
                airborne = true;
                tookOff = gameTime;
                distance = 0;
                route.clear();
            } else if (onGround && airborne) {
                airborne = false;
                landed = gameTime;
            }
            Vector3d here = ride.position();
            if (airborne && last != null) {
                distance += Math.hypot(here.x - last.x, here.z - last.z);
            }
            if (airborne && (route.isEmpty() || route.getLast().distance(here.x, here.z) >= ROUTE_STEP)) {
                addToRoute(here);
            }
            last = here;
            Vector3d velocity = ride.velocity();
            if (Math.hypot(velocity.x, velocity.z) > MOVING) {
                track = (Math.toDegrees(Math.atan2(velocity.x, -velocity.z)) + 360) % 360;
            }
        }

        private void addToRoute(Vector3d here) {
            route.add(new Vector2d(here.x, here.z));
            if (route.size() <= MOST_ROUTE) {
                return;
            }
            for (int i = route.size() - 2; i > 0; i -= 2) {
                route.remove(i);
            }
        }

        String status(SableClient.Ride ride) {
            if (!airborne) {
                return "ground";
            }
            double climb = ride.velocity().y;
            return climb > LEVEL ? "climbing" : climb < -LEVEL ? "descending" : "cruising";
        }

        long flightTicks(long gameTime) {
            if (tookOff < 0) {
                return 0;
            }
            return (airborne ? gameTime : landed) - tookOff;
        }

        double distance() {
            return distance;
        }

        List<Vector2d> route() {
            return route;
        }

        double track() {
            return track;
        }

        double wheelHeight(SableClient.Ride ride) {
            return ground.wheelHeight(ride);
        }
    }
}
