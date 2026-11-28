package dev.skyliners.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.AutopilotBlockEntity.Lateral;
import dev.skyliners.autopilot.AutopilotBlockEntity.Phase;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.client.HudLayout.Box;
import dev.skyliners.client.HudLayout.Placement;
import dev.skyliners.client.PanelArt.Icon;
import dev.skyliners.client.PanelArt.Pictures;
import dev.skyliners.client.ScreenDrawing.Align;
import dev.skyliners.item.PilotHelmetItem;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import org.joml.Matrix4f;

public final class PilotHud {
    private static final int SEARCH_TICKS = 20;
    private static final double TREND_SECONDS = 10;
    private static final double TREND_SMOOTHING = 0.1;
    private static final double TREND_MIN = 1;
    private static final double STEADY = 0.05;
    private static final double BANK_WARNING = 35;
    private static final float FADE_IN_MILLIS = 600;
    private static final float BEEP_VOLUME = 0.4F;

    private static final float ROOM_WIDTH = 300;
    private static final float ROOM_HEIGHT = 280;
    private static final int BOSS_BAR_HEIGHT = 5;
    private static final float EDGE_PADDING = 40;
    private static final float PIXELS_PER_GUI_SCALE = 0.5F;
    private static final float LEAST_PIXELS_PER_UNIT = 1;
    private static final float OPACITY = 0.72F;
    private static final float OUTLINE = 0.4F;

    private static final float TAPE_HALF_HEIGHT = 28;
    private static final float TAPE_NUMBERS = 30;
    private static final float COLUMN_GAP = 6;
    private static final float END_FADE = 8;
    private static final float UNITS_PER_SPEED = 1.2F;
    private static final float UNITS_PER_BLOCK = 0.8F;
    private static final int SPEED_TICK = 5;
    private static final int SPEED_LABEL = 10;
    private static final int ALTITUDE_TICK = 10;
    private static final int ALTITUDE_LABEL = 20;
    private static final float LONG_TICK = 4;
    private static final float SHORT_TICK = 2;
    private static final float LABEL_GAP = 3;
    private static final float BUG_LENGTH = 4;
    private static final float BUG_HALF = 3;
    private static final float BOX_HALF = 5.5F;
    private static final float CLIMB_BAR_GAP = 3;
    private static final float CLIMB_BAR_HALF = 1;
    private static final double CLIMB_BAR_RANGE = 8;
    private static final float GROUND_WIDTH = 7;
    private static final float GROUND_HATCH = 4;
    private static final float GAP = 4;
    private static final float ICON_GAP = 3;

    private static final float HEADING_HALF_WIDTH = 50;
    private static final float UNITS_PER_DEGREE = 1.6F;
    private static final int HEADING_TICK = 5;
    private static final int HEADING_LABEL = 10;
    private static final float HEADING_BOX_HALF = 11;
    private static final float HEADING_BOX_Y = 22;

    private static final float UNITS_PER_PITCH = 2;
    private static final float HORIZON_HALF = 40;
    private static final float HORIZON_GAP = 10;
    private static final int RUNG_STEP = 5;
    private static final int RUNG_LIMIT = 30;
    private static final float LONG_RUNG = 11;
    private static final float SHORT_RUNG = 7;
    private static final float RUNG_GAP = 4;
    private static final float RUNG_TICK = 2;
    private static final float RUNG_LABEL = LABEL_GAP + 5;
    private static final float RUNG_LABEL_HALF = 6;
    private static final float RUNG_SHARE = 0.6F;
    private static final float LADDER_REACH = 40;
    private static final float LADDER_FADE = 10;
    private static final float MARKER_RADIUS = 3;
    private static final float MARKER_WING = 4;
    private static final float MARKER_FIN = 3;
    private static final int MARKER_SIDES = 12;
    private static final float TEXT_MIDDLE = 3.5F;
    private static final float FIGURES = 24;

    private static final float ATTITUDE_RADIUS = Math.max(HORIZON_HALF, (float) Math.hypot(LADDER_REACH, LONG_RUNG + RUNG_LABEL) + RUNG_LABEL_HALF) + 1;
    private static final Box ATTITUDE_REACH = new Box(-ATTITUDE_RADIUS, -ATTITUDE_RADIUS, ATTITUDE_RADIUS, ATTITUDE_RADIUS);
    private static final float TAPE_TOP = -(TAPE_HALF_HEIGHT + GAP + 2 * TEXT_MIDDLE + 2);
    private static final float TAPE_BOTTOM = TAPE_HALF_HEIGHT + BUG_HALF;
    private static final float CLIMB_BAR_X = TAPE_NUMBERS + CLIMB_BAR_GAP;
    private static final float CLIMB_COLUMN_X = CLIMB_BAR_X + 2 * CLIMB_BAR_HALF + 1 + COLUMN_GAP;
    private static final Box ALTITUDE_REACH = new Box(-GROUND_WIDTH - 1, TAPE_TOP, CLIMB_COLUMN_X + Icon.SIZE + ICON_GAP + FIGURES, TAPE_BOTTOM);
    private static final Box HEADING_REACH = new Box(-HEADING_HALF_WIDTH - ICON_GAP - Icon.SIZE, -HEADING_BOX_Y - BOX_HALF - 1,
        HEADING_HALF_WIDTH + ICON_GAP + FIGURES, 1 + BUG_LENGTH + 1);

    private static final int HUD = 0xFF70FFA0;
    private static final int TARGET = 0xFFFF80F4;
    private static final int WARNING = AutopilotScreenRenderer.AMBER;

    private static final String PHASE_KEY = "message.skyliners.autopilot.phase.";
    private static final String COMPASS_KEY = "screen.skyliners.passenger_screen.compass.";
    private static final Component AP_OFF = Component.translatable("screen.skyliners.pilot_hud.off");

    @Nullable
    private static Cockpit cockpit;
    private static int untilSearch;
    private static boolean on;
    private static boolean wearing;
    private static Boot boot = Boot.NONE;
    private static long bootedAt;
    private static int bossBarsBottom;

    private PilotHud() {
    }

    private enum Boot {
        NONE, HELMET, QUIET
    }

    private static final class Cockpit {
        final AutopilotBlockEntity autopilot;
        final Direction nose;
        final Vec3 centre;
        final double aboveWheels;
        double lastAirspeed = Double.NaN;
        double acceleration;

        Cockpit(AutopilotBlockEntity autopilot, SableClient.Frame frame) {
            this.autopilot = autopilot;
            nose = frame.nose();
            centre = Vec3.atCenterOf(autopilot.getBlockPos());
            aboveWheels = centre.y - frame.origin().y;
        }

        @Nullable
        static Cockpit find(LocalPlayer player) {
            AutopilotBlockEntity autopilot = SableClient.autopilot(player);
            SableClient.Frame frame = autopilot != null ? SableClient.frame(autopilot) : null;
            return frame != null ? new Cockpit(autopilot, frame) : null;
        }

        boolean holds(LocalPlayer player) {
            return !autopilot.isRemoved() && SableClient.isAboard(player, autopilot);
        }

        void sample() {
            SableClient.Attitude attitude = SableClient.attitude(autopilot, nose, 1);
            if (attitude == null) {
                lastAirspeed = Double.NaN;
                acceleration = 0;
                return;
            }
            if (!Double.isNaN(lastAirspeed)) {
                double change = (attitude.airspeed() - lastAirspeed) * SharedConstants.TICKS_PER_SECOND;
                acceleration += TREND_SMOOTHING * (change - acceleration);
            }
            lastAirspeed = attitude.airspeed();
        }

        @Nullable
        Reading read(Level level, float partialTick) {
            SableClient.Attitude attitude = SableClient.attitude(autopilot, nose, partialTick);
            SableClient.View view = SableClient.view(centre, Vec3.atLowerCornerOf(nose.getNormal()), new Vec3(0, 1, 0), partialTick);
            if (attitude == null || view == null) {
                return null;
            }
            Vec3 at = view.eye();
            int x = Mth.floor(at.x);
            int z = Mth.floor(at.z);
            double radio = Double.NaN;
            if (level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
                radio = Math.max(0, at.y - aboveWheels - level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            }
            return new Reading(attitude.airspeed(), acceleration * TREND_SECONDS, at.y, radio, attitude.verticalSpeed(),
                attitude.pitch(), attitude.roll(), attitude.heading());
        }
    }

    private record Reading(double airspeed, double trend, double altitude, double radio, double climb, double pitch, double roll,
                           double heading) {
        double flightPath() {
            double along = Math.sqrt(Math.max(0, airspeed * airspeed - climb * climb));
            return along < 1e-3 && Math.abs(climb) < 1e-3 ? 0 : Math.toDegrees(Math.atan2(climb, along));
        }
    }

    private record Targets(double speed, double altitude, double heading) {
        static Targets of(AutopilotBlockEntity autopilot) {
            Phase phase = autopilot.phase();
            if (phase == Phase.OFF || phase == Phase.ROLLOUT) {
                return new Targets(Double.NaN, Double.NaN, Double.NaN);
            }
            double altitude = phase == Phase.LAND ? Double.NaN : autopilot.targetAltitude();
            double heading = autopilot.lateral() == Lateral.HEADING ? Mth.positiveModulo(autopilot.targetHeading() + 180, 360) : Double.NaN;
            return new Targets(autopilot.targetSpeed(), altitude, heading);
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !SkylinersClientConfig.PILOT_HUD.get()) {
            cockpit = null;
            switchTo(false, false);
            return;
        }
        Cockpit held = cockpit;
        if (held != null && !held.holds(player)) {
            held = null;
            untilSearch = 0;
        }
        if (held == null && --untilSearch <= 0) {
            untilSearch = SEARCH_TICKS;
            held = Cockpit.find(player);
        }
        cockpit = held;
        if (held != null) {
            held.sample();
        }
        boolean helmet = PilotHelmetItem.worn(player);
        switchTo(helmet && held != null && held.autopilot.canBeWorkedBy(player), helmet);
    }

    private static void switchTo(boolean nowOn, boolean nowWearing) {
        if (nowOn && !on) {
            boot = nowWearing && !wearing ? Boot.HELMET : Boot.QUIET;
        } else if (!nowOn) {
            boot = Boot.NONE;
        }
        on = nowOn;
        wearing = nowWearing;
    }

    public static void bossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        bossBarsBottom = Math.max(bossBarsBottom, event.getY() + BOSS_BAR_HEIGHT);
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        int bossBars = bossBarsBottom;
        bossBarsBottom = 0;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Cockpit held = cockpit;
        if (player == null || held == null || !on || hidden(minecraft, player)) {
            return;
        }
        Reading reading = held.read(player.level(), deltaTracker.getGameTimeDeltaPartialTick(true));
        if (reading == null) {
            return;
        }
        if (boot != Boot.NONE) {
            if (boot == Boot.HELMET) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SkylinersRegistry.HUD_ON.get(), 1F, BEEP_VOLUME));
            }
            boot = Boot.NONE;
            bootedAt = Util.getMillis();
        }
        float fade = Math.min(1, (Util.getMillis() - bootedAt) / FADE_IN_MILLIS);
        AutopilotBlockEntity autopilot = held.autopilot;
        Targets targets = Targets.of(autopilot);
        Pictures pictures = Pictures.of(autopilot.craft());
        Window window = minecraft.getWindow();
        float pixelsPerUnit = pixelsPerUnit(window);
        float unit = pixelsPerUnit / (float) window.getGuiScale();
        Font font = minecraft.font;
        Box speedReach = speedReach(font);
        ChatComponent chat = minecraft.gui.getChat();
        VisorCurve curve = new VisorCurve(graphics.guiWidth(), graphics.guiHeight(), unit);
        HudLayout layout = new HudLayout(curve, chat.getWidth(), chat.getHeight(), minecraft.options.showSubtitles().get(), bossBars,
            EDGE_PADDING / (float) window.getGuiScale());
        Placement at = layout.place(speedReach.scaled(unit), ALTITUDE_REACH.scaled(unit), HEADING_REACH.scaled(unit), ATTITUDE_REACH.scaled(unit));
        HelmetVisor.draw(graphics, curve, OPACITY * fade, OUTLINE * fade, List.of(
            new HelmetVisor.Part(at.attitude(), ATTITUDE_REACH, painter(graphics, font, pixelsPerUnit, canvas -> attitude(canvas, reading))),
            new HelmetVisor.Part(at.speed(), speedReach,
                painter(graphics, font, pixelsPerUnit, canvas -> speedTape(canvas, pictures, autopilot.phase(), reading, targets.speed(), speedReach.left()))),
            new HelmetVisor.Part(at.altitude(), ALTITUDE_REACH,
                painter(graphics, font, pixelsPerUnit, canvas -> altitudeTape(canvas, pictures, reading, targets.altitude()))),
            new HelmetVisor.Part(at.heading(), HEADING_REACH,
                painter(graphics, font, pixelsPerUnit, canvas -> headingScale(canvas, pictures, autopilot, reading, targets.heading())))));
    }

    private static HelmetVisor.Painter painter(GuiGraphics graphics, Font font, float pixelsPerUnit, Consumer<Canvas> drawing) {
        return () -> {
            Canvas canvas = new Canvas(graphics, font, pixelsPerUnit);
            drawing.accept(canvas);
            canvas.flush();
        };
    }

    private static boolean hidden(Minecraft minecraft, LocalPlayer player) {
        return minecraft.options.hideGui || minecraft.screen != null || minecraft.getDebugOverlay().showDebugScreen()
            || !minecraft.options.getCameraType().isFirstPerson() || PassengerCameras.looking() || minecraft.getCameraEntity() != player;
    }

    private static float pixelsPerUnit(Window window) {
        double size = window.getGuiScale() * PIXELS_PER_GUI_SCALE * SkylinersClientConfig.PILOT_HUD_SCALE.get();
        float wanted = Math.max(LEAST_PIXELS_PER_UNIT, (float) size);
        return Math.min(wanted, Math.min(window.getWidth() / ROOM_WIDTH, window.getHeight() / ROOM_HEIGHT));
    }

    private static void attitude(Canvas canvas, Reading reading) {
        double roll = Math.toRadians(reading.roll());
        float upX = (float) -Math.sin(roll);
        float upY = (float) -Math.cos(roll);
        float alongX = -upY;
        float alongY = upX;
        float drop = (float) (reading.pitch() * UNITS_PER_PITCH);
        for (int degrees = -RUNG_LIMIT; degrees <= RUNG_LIMIT; degrees += RUNG_STEP) {
            float x = upX * (degrees * UNITS_PER_PITCH - drop);
            float y = upY * (degrees * UNITS_PER_PITCH - drop);
            float reach = degrees == 0 ? HORIZON_HALF : degrees % (2 * RUNG_STEP) == 0 ? LONG_RUNG : SHORT_RUNG;
            float gap = degrees == 0 ? HORIZON_GAP : RUNG_GAP;
            int colour = degrees == 0 && Math.abs(reading.roll()) > BANK_WARNING ? WARNING : HUD;
            float shown = Mth.clamp((LADDER_REACH - (float) Math.hypot(x, y)) / LADDER_FADE, 0, 1);
            int faded = fade(colour, degrees == 0 ? shown : shown * RUNG_SHARE);
            if (faded >>> 24 == 0) {
                continue;
            }
            for (int side = -1; side <= 1; side += 2) {
                float startX = x + side * alongX * gap;
                float startY = y + side * alongY * gap;
                float endX = x + side * alongX * reach;
                float endY = y + side * alongY * reach;
                if (degrees < 0) {
                    float midX = (startX + endX) / 2;
                    float midY = (startY + endY) / 2;
                    canvas.line(startX, startY, midX - side * alongX, midY - side * alongY, 1, faded);
                    canvas.line(midX + side * alongX, midY + side * alongY, endX, endY, 1, faded);
                } else {
                    canvas.line(startX, startY, endX, endY, 1, faded);
                }
                if (degrees != 0 && degrees % (2 * RUNG_STEP) == 0) {
                    float toward = -Math.signum(degrees) * RUNG_TICK;
                    canvas.line(endX, endY, endX + upX * toward, endY + upY * toward, 1, faded);
                    canvas.text(String.valueOf(Math.abs(degrees)), endX + side * alongX * RUNG_LABEL, endY + side * alongY * RUNG_LABEL, faded,
                        Align.CENTRE);
                }
            }
        }
        float rise = (float) Mth.clamp((reading.flightPath() - reading.pitch()) * UNITS_PER_PITCH, -LADDER_REACH, LADDER_REACH);
        float markerX = upX * rise;
        float markerY = upY * rise;
        canvas.ring(markerX, markerY, MARKER_RADIUS, HUD);
        canvas.line(markerX - MARKER_RADIUS - MARKER_WING, markerY, markerX - MARKER_RADIUS, markerY, 1, HUD);
        canvas.line(markerX + MARKER_RADIUS, markerY, markerX + MARKER_RADIUS + MARKER_WING, markerY, 1, HUD);
        canvas.line(markerX, markerY - MARKER_RADIUS, markerX, markerY - MARKER_RADIUS - MARKER_FIN, 1, HUD);
    }

    private static void speedTape(Canvas canvas, Pictures pictures, Phase phase, Reading reading, double target, float left) {
        Tape tape = new Tape(0, 1, reading.airspeed(), UNITS_PER_SPEED, 0);
        tape.draw(canvas, SPEED_TICK, SPEED_LABEL);
        if (Math.abs(reading.trend()) >= TREND_MIN) {
            float x = tape.spine() + 2;
            float end = tape.clamp(tape.y(reading.airspeed() + reading.trend()));
            float way = -Math.signum(end);
            canvas.line(x, 0, x, end + way * 2, 1, HUD);
            canvas.triangle(x, end, x - 2, end + way * 3, x + 2, end + way * 3, HUD);
        }
        tape.bug(canvas, target);
        tape.readout(canvas, String.valueOf(Math.round(reading.airspeed())));
        tape.set(canvas, target);

        float middle = (left + tape.spine() - TAPE_NUMBERS - COLUMN_GAP) / 2;
        canvas.flush();
        canvas.icon(pictures.phase(phase), middle - Icon.SIZE / 2F, -Icon.SIZE);
        canvas.text(phaseName(phase), middle, ICON_GAP + TEXT_MIDDLE, phase == Phase.OFF ? WARNING : HUD, Align.CENTRE);
    }

    private static Box speedReach(Font font) {
        int widest = Icon.SIZE;
        for (Phase phase : Phase.values()) {
            widest = Math.max(widest, font.width(phaseName(phase)));
        }
        return new Box(-(TAPE_NUMBERS + COLUMN_GAP + widest), TAPE_TOP, 1 + BUG_LENGTH + 1, TAPE_BOTTOM);
    }

    private static Component phaseName(Phase phase) {
        return phase == Phase.OFF ? AP_OFF : Component.translatable(PHASE_KEY + phase.name().toLowerCase(Locale.ROOT));
    }

    private static void altitudeTape(Canvas canvas, Pictures pictures, Reading reading, double target) {
        Tape tape = new Tape(0, -1, reading.altitude(), UNITS_PER_BLOCK, Double.NEGATIVE_INFINITY);
        tape.draw(canvas, ALTITUDE_TICK, ALTITUDE_LABEL);
        if (!Double.isNaN(reading.radio())) {
            tape.ground(canvas, reading.altitude() - reading.radio());
        }
        climbBar(canvas, CLIMB_BAR_X, reading.climb());
        tape.bug(canvas, target);
        tape.readout(canvas, String.valueOf(Math.round(reading.altitude())));
        tape.set(canvas, target);

        float x = CLIMB_COLUMN_X;
        float radioY = -Icon.SIZE;
        float climbY = 0;
        float textX = x + Icon.SIZE + ICON_GAP;
        double climb = reading.climb();
        float arrowX = x + Icon.SIZE / 2F;
        float arrowY = climbY + Icon.SIZE / 2F;
        if (climb > STEADY) {
            canvas.triangle(arrowX, arrowY - 4, arrowX - 4, arrowY + 3, arrowX + 4, arrowY + 3, HUD);
        } else if (climb < -STEADY) {
            canvas.triangle(arrowX, arrowY + 4, arrowX + 4, arrowY - 3, arrowX - 4, arrowY - 3, WARNING);
        }
        canvas.flush();
        canvas.icon(pictures.groundHeight(), x, radioY);
        if (!Double.isNaN(reading.radio())) {
            canvas.text(String.valueOf(Math.round(reading.radio())), textX, radioY + Icon.SIZE / 2F, HUD, Align.LEFT);
        }
        canvas.text(String.format(Locale.ROOT, "%.1f", Math.abs(climb)), textX, arrowY, HUD, Align.LEFT);
    }

    private static void climbBar(Canvas canvas, float x, double climb) {
        float end = -(float) (Mth.clamp(climb / CLIMB_BAR_RANGE, -1, 1) * TAPE_HALF_HEIGHT);
        canvas.rect(x - CLIMB_BAR_HALF, Math.min(0, end), x + CLIMB_BAR_HALF, Math.max(0, end), climb >= 0 ? HUD : WARNING);
        canvas.rect(x - 2 * CLIMB_BAR_HALF - 1, -0.5F, x + 2 * CLIMB_BAR_HALF + 1, 0.5F, HUD);
    }

    private static void headingScale(Canvas canvas, Pictures pictures, AutopilotBlockEntity autopilot, Reading reading, double target) {
        double heading = reading.heading();
        float span = HEADING_HALF_WIDTH / UNITS_PER_DEGREE;
        for (int bearing = Mth.ceil((heading - span) / HEADING_TICK) * HEADING_TICK; bearing <= heading + span; bearing += HEADING_TICK) {
            float x = (float) ((bearing - heading) * UNITS_PER_DEGREE);
            int colour = fade(HUD, (HEADING_HALF_WIDTH - Math.abs(x)) / END_FADE);
            boolean numbered = bearing % HEADING_LABEL == 0;
            canvas.rect(x - 0.5F, -(numbered ? LONG_TICK : SHORT_TICK), x + 0.5F, 0, colour);
            if (numbered) {
                canvas.text(headingLabel(Math.floorMod(bearing, 360)), x, -LONG_TICK - LABEL_GAP - TEXT_MIDDLE, colour, Align.CENTRE);
            }
        }
        if (!Double.isNaN(target)) {
            float x = (float) (Mth.clamp(Mth.wrapDegrees(target - heading), -span, span) * UNITS_PER_DEGREE);
            canvas.triangle(x, 1, x - BUG_HALF, 1 + BUG_LENGTH, x + BUG_HALF, 1 + BUG_LENGTH, TARGET);
        }
        canvas.triangle(0, 1, -2, 4, 2, 4, HUD);
        float boxY = -HEADING_BOX_Y;
        canvas.box(-HEADING_BOX_HALF, boxY - BOX_HALF, HEADING_BOX_HALF, boxY + BOX_HALF);
        canvas.text(String.format(Locale.ROOT, "%03d", Math.round(heading) % 360), 0, boxY, HUD, Align.CENTRE);
        if (autopilot.phase() != Phase.OFF) {
            float middle = -LONG_TICK;
            canvas.flush();
            canvas.icon(pictures.lateral(AutopilotRenderer.shownLateral(autopilot), autopilot.circle()), -HEADING_HALF_WIDTH - ICON_GAP - Icon.SIZE,
                middle - Icon.SIZE / 2F);
            String set = autopilot.craft() == Craft.ROCKET ? ""
                : autopilot.lateral() != Lateral.HEADING ? String.valueOf(Math.round(autopilot.orbitRadius()))
                : !Double.isNaN(target) ? String.format(Locale.ROOT, "%03d", Math.round(target) % 360) : "";
            canvas.text(set, HEADING_HALF_WIDTH + ICON_GAP, middle, TARGET, Align.LEFT);
        }
    }

    private static Component headingLabel(int bearing) {
        return bearing % 90 == 0 ? Component.translatable(COMPASS_KEY + bearing / 45) : Component.literal(String.valueOf(bearing / 10));
    }

    private static int fade(int colour, float share) {
        return Math.round((colour >>> 24) * Mth.clamp(share, 0, 1)) << 24 | colour & 0xFFFFFF;
    }

    private record Tape(float spine, float inward, double value, float unitsPer, double lowest) {
        float y(double of) {
            return (float) -((of - value) * unitsPer);
        }

        float clamp(float y) {
            return Mth.clamp(y, -TAPE_HALF_HEIGHT, TAPE_HALF_HEIGHT);
        }

        float shown(float y) {
            return (TAPE_HALF_HEIGHT - Math.abs(y)) / END_FADE;
        }

        void draw(Canvas canvas, int tick, int label) {
            canvas.rect(spine - 0.5F, -TAPE_HALF_HEIGHT, spine + 0.5F, TAPE_HALF_HEIGHT, HUD);
            float reach = TAPE_HALF_HEIGHT / unitsPer;
            for (int mark = Mth.ceil(Math.max(lowest, value - reach) / tick) * tick; mark <= value + reach; mark += tick) {
                float y = y(mark);
                float length = mark % label == 0 ? LONG_TICK : SHORT_TICK;
                canvas.rect(Math.min(spine, spine + inward * length), y - 0.5F, Math.max(spine, spine + inward * length), y + 0.5F, fade(HUD, shown(y)));
            }
            float textX = spine - inward * LABEL_GAP;
            for (int mark = Mth.ceil(Math.max(lowest, value - reach) / label) * label; mark <= value + reach; mark += label) {
                float y = y(mark);
                float clear = (Math.abs(y) - BOX_HALF - 1) / BOX_HALF;
                canvas.text(String.valueOf(mark), textX, y, fade(HUD, Math.min(shown(y), clear)), inward > 0 ? Align.RIGHT : Align.LEFT);
            }
        }

        void ground(Canvas canvas, double ground) {
            float top = y(ground);
            if (top >= TAPE_HALF_HEIGHT) {
                return;
            }
            float inner = spine + inward * GROUND_WIDTH;
            canvas.rect(Math.min(spine, inner), top - 0.5F, Math.max(spine, inner), top + 0.5F, fade(WARNING, shown(top)));
            for (float y = top; y + GROUND_HATCH <= TAPE_HALF_HEIGHT; y += GROUND_HATCH) {
                canvas.line(spine, y + GROUND_HATCH, inner, y, 1, fade(WARNING, shown(y + GROUND_HATCH)));
            }
        }

        void bug(Canvas canvas, double target) {
            if (Double.isNaN(target)) {
                return;
            }
            float y = clamp(y(target));
            float tip = spine + inward;
            float base = tip + inward * BUG_LENGTH;
            canvas.triangle(tip, y, base, y - BUG_HALF, base, y + BUG_HALF, TARGET);
        }

        void readout(Canvas canvas, String figure) {
            float near = spine - inward;
            float far = spine - inward * TAPE_NUMBERS;
            canvas.box(Math.min(near, far), -BOX_HALF, Math.max(near, far), BOX_HALF);
            canvas.text(figure, (near + far) / 2, 0, HUD, Align.CENTRE);
        }

        void set(Canvas canvas, double target) {
            if (!Double.isNaN(target)) {
                canvas.text(String.valueOf(Math.round(target)), spine - inward * LABEL_GAP, -TAPE_HALF_HEIGHT - GAP - TEXT_MIDDLE, TARGET,
                    inward > 0 ? Align.RIGHT : Align.LEFT);
            }
        }
    }

    private static final class Canvas {
        private static final int FAINTEST_TEXT = 0x04000000;

        private final GuiGraphics graphics;
        private final Font font;
        private final float pixelsPerUnit;
        private final Matrix4f matrix;

        Canvas(GuiGraphics graphics, Font font, float pixelsPerUnit) {
            this.graphics = graphics;
            this.font = font;
            this.pixelsPerUnit = pixelsPerUnit;
            matrix = graphics.pose().last().pose();
        }

        void box(float x0, float y0, float x1, float y1) {
            rect(x0, y0, x1, y0 + 1, HUD);
            rect(x0, y1 - 1, x1, y1, HUD);
            rect(x0, y0 + 1, x0 + 1, y1 - 1, HUD);
            rect(x1 - 1, y0 + 1, x1, y1 - 1, HUD);
        }

        void rect(float x0, float y0, float x1, float y1, int colour) {
            quad(x0, y0, x0, y1, x1, y1, x1, y0, colour);
        }

        void triangle(float ax, float ay, float bx, float by, float cx, float cy, int colour) {
            GuiShapes.triangle(graphics, matrix, ax, ay, bx, by, cx, cy, colour);
        }

        void line(float ax, float ay, float bx, float by, float width, int colour) {
            GuiShapes.line(graphics, matrix, ax, ay, bx, by, width, colour);
        }

        void ring(float cx, float cy, float radius, int colour) {
            GuiShapes.arc(graphics, matrix, cx, cy, radius, 0, 2 * Math.PI, MARKER_SIDES, 1, colour);
        }

        void quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, int colour) {
            GuiShapes.quad(graphics, matrix, ax, ay, bx, by, cx, cy, dx, dy, colour);
        }

        void text(String text, float x, float y, int colour, Align align) {
            text(Component.literal(text), x, y, colour, align);
        }

        void text(Component text, float x, float y, int colour, Align align) {
            if (Integer.compareUnsigned(colour, FAINTEST_TEXT) < 0) {
                return;
            }
            float left = switch (align) {
                case LEFT -> x;
                case CENTRE -> x - font.width(text) / 2F;
                case RIGHT -> x - font.width(text);
            };
            font.drawInBatch(text, snap(left), snap(y - TEXT_MIDDLE), colour, false, matrix, graphics.bufferSource(), Font.DisplayMode.NORMAL, 0,
                LightTexture.FULL_BRIGHT);
        }

        private float snap(float at) {
            return Math.round(at * pixelsPerUnit) / pixelsPerUnit;
        }

        void icon(Icon icon, float x, float y) {
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            graphics.pose().pushPose();
            graphics.pose().translate(snap(x), snap(y), 0);
            graphics.blit(icon.texture(), 0, 0, Icon.SIZE, Icon.SIZE, 0, 0, Icon.SIZE, Icon.SIZE, Icon.SIZE, Icon.SIZE);
            graphics.pose().popPose();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }

        void flush() {
            graphics.flush();
        }
    }
}
