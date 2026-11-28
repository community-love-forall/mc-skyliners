package dev.skyliners.client;

import com.mojang.logging.LogUtils;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Brightness;
import dev.skyliners.block.CabinLightBlock;
import dev.skyliners.block.LightStripBlock;
import dev.skyliners.block.Mount;
import dev.skyliners.block.PendantLightBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Vector3d;
import org.slf4j.Logger;

public final class NightLights {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int REACH = 24;
    private static final int REACH_UP = 12;
    private static final long LOOK_EVERY = 500;
    private static final long LOOK_PER_FRAME = 250_000;
    private static final int MAX_LIGHTS = 32;
    private static final int MAX_GAP = 6;
    private static final int MAX_RUN = 24;
    private static final double KEEP_MARGIN = 4;
    private static final double STANDOFF = 1 / 16.0;
    private static final int OPEN_SKY = 15;
    private static final int SKY_MARGIN = 4;
    private static final VeilLights.Buffers BUFFERS = new VeilLights.Buffers("night_lights");
    private static final Predicate<BlockState> MAYBE_LAMP = state -> lamp(state) != null;
    private static final UUID WORLD = new UUID(0, 0);
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final Map<UUID, Cabin> CABINS = new HashMap<>();
    private static final Vector3d MIDDLE = new Vector3d();
    private static final Vector3d ALONG = new Vector3d();
    private static final Vector3d OUT = new Vector3d();
    private static long lookDue;
    @Nullable
    private static Look looking;
    private static boolean failed;

    private NightLights() {
    }

    private enum Lamp {
        STRIP(3.5F, 12, 80, 0.1, -0.3125, 0.34375),
        PANEL(3.0F, 12, 70, 0.5, 0.5, 0),
        PENDANT(2.5F, 9, 75, 0.3, 0.25, 0),
        FLOOR_LAMP(2.5F, 9, 75, 0.3, 0.25, 0.5);

        final float brightness;
        final float distance;
        final float angle;
        final double halfWidth;
        final double forward;
        final double up;

        Lamp(float brightness, float distance, float angle, double halfWidth, double forward, double up) {
            this.brightness = brightness;
            this.distance = distance;
            this.angle = (float) Math.toRadians(angle);
            this.halfWidth = halfWidth;
            this.forward = forward;
            this.up = up;
        }
    }

    private enum Tint {
        NIGHT(0.25F, 0.45F, 1.0F),
        ALARM(1.0F, 0.1F, 0.08F);

        final float red;
        final float green;
        final float blue;

        Tint(float red, float green, float blue) {
            this.red = red;
            this.green = green;
            this.blue = blue;
        }

        static Tint of(BlockState lamp) {
            return Brightness.alarm(lamp) ? ALARM : NIGHT;
        }
    }

    private record Found(Lamp lamp, Tint tint, BlockPos pos, Direction out) {
    }

    private record Row(Lamp lamp, Tint tint, Direction out, Direction.Axis along, BlockPos line) {
    }

    private record Glow(Lamp lamp, Tint tint, Vec3 middle, Vec3 along, Vec3 out, double reach) {
        double distance(Vec3 point) {
            Vec3 offset = point.subtract(middle);
            return offset.subtract(along.scale(Mth.clamp(offset.dot(along), -reach, reach))).length();
        }
    }

    private static final class Cabin {
        final Map<Glow, Object> lights = new HashMap<>();
        @Nullable
        Vec3 anchor;
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !available() || !VeilLights.settled(minecraft)) {
            forget();
            return;
        }
        long now = Util.getMillis();
        try {
            if (looking != null && looking.level != minecraft.level) {
                looking = null;
            }
            if (looking == null && now - lookDue >= 0) {
                lookDue = now + LOOK_EVERY;
                looking = new Look(minecraft.level, minecraft.gameRenderer.getMainCamera().getPosition());
            }
            if (looking != null && looking.lookOn()) {
                light(looking.candidates);
                looking = null;
            }
            place(event.getPartialTick().getGameTimeDeltaPartialTick(false));
            BUFFERS.keep(CABINS.values().stream().anyMatch(cabin -> !cabin.lights.isEmpty()), now);
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOGGER.error("The cabin's blue night lights could not be drawn; they stay off until the game is restarted", e);
            forget();
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
    }

    private static boolean available() {
        return VeilLights.USABLE && !failed && SkylinersClientConfig.NIGHT_LIGHTS.get();
    }

    private record Candidate(UUID frame, Glow glow, double distance) {
    }

    private static final class Look {
        final Level level;
        final Deque<Box> boxes = new ArrayDeque<>();
        final List<Candidate> candidates = new ArrayList<>();

        Look(Level level, Vec3 camera) {
            this.level = level;
            boxes.add(new Box(WORLD, camera));
            for (SableClient.Near airliner : SableClient.near(level, camera, REACH)) {
                boxes.add(new Box(airliner.airliner(), airliner.point()));
            }
        }

        boolean lookOn() {
            long until = Util.getNanos() + LOOK_PER_FRAME;
            do {
                Box box = boxes.peek();
                if (box == null) {
                    return true;
                }
                if (!box.next(level)) {
                    boxes.remove();
                    for (Glow glow : rows(box.found)) {
                        candidates.add(new Candidate(box.frame, glow, glow.distance(box.centre)));
                    }
                }
            } while (Util.getNanos() - until < 0);
            return boxes.isEmpty();
        }
    }

    private static final class Box {
        final UUID frame;
        final Vec3 centre;
        final int minX;
        final int maxX;
        final int minY;
        final int maxY;
        final int minZ;
        final int maxZ;
        final List<Found> found = new ArrayList<>();
        int chunkX;
        int chunkZ;
        int sectionY;

        Box(UUID frame, Vec3 centre) {
            this.frame = frame;
            this.centre = centre;
            minX = sectionStart(Mth.floor(centre.x) - REACH);
            maxX = sectionEnd(Mth.floor(centre.x) + REACH);
            minY = sectionStart(Mth.floor(centre.y) - REACH_UP);
            maxY = sectionEnd(Mth.floor(centre.y) + REACH_UP);
            minZ = sectionStart(Mth.floor(centre.z) - REACH);
            maxZ = sectionEnd(Mth.floor(centre.z) + REACH);
            chunkX = minX >> 4;
            chunkZ = minZ >> 4;
            sectionY = minY >> 4;
        }

        private static int sectionStart(int block) {
            return block & ~15;
        }

        private static int sectionEnd(int block) {
            return block | 15;
        }

        boolean next(Level level) {
            if (chunkX > maxX >> 4) {
                return false;
            }
            lamps(level);
            if (++sectionY > maxY >> 4) {
                sectionY = minY >> 4;
                if (++chunkZ > maxZ >> 4) {
                    chunkZ = minZ >> 4;
                    chunkX++;
                }
            }
            return true;
        }

        private void lamps(Level level) {
            LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
            if (chunk == null) {
                return;
            }
            int index = chunk.getSectionIndexFromSectionY(sectionY);
            if (index < 0 || index >= chunk.getSectionsCount()) {
                return;
            }
            LevelChunkSection section = chunk.getSection(index);
            if (section.hasOnlyAir() || !section.maybeHas(MAYBE_LAMP)) {
                return;
            }
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int x = Math.max(minX, chunkX << 4); x <= Math.min(maxX, (chunkX << 4) + 15); x++) {
                for (int y = Math.max(minY, sectionY << 4); y <= Math.min(maxY, (sectionY << 4) + 15); y++) {
                    for (int z = Math.max(minZ, chunkZ << 4); z <= Math.min(maxZ, (chunkZ << 4) + 15); z++) {
                        lampAt(level, section, pos, x, y, z);
                    }
                }
            }
        }

        private void lampAt(Level level, LevelChunkSection section, BlockPos.MutableBlockPos pos, int x, int y, int z) {
            BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
            Lamp lamp = lamp(state);
            if (lamp != null) {
                BlockPos at = pos.set(x, y, z).immutable();
                for (Direction out : shining(level, at, lamp, state)) {
                    found.add(new Found(lamp, Tint.of(state), at, out));
                }
            }
        }
    }

    private static void light(List<Candidate> candidates) {
        candidates.sort(Comparator.comparingDouble(candidate -> candidate.distance() - (drawn(candidate) ? KEEP_MARGIN : 0)));
        Map<UUID, Set<Glow>> wanted = new HashMap<>();
        for (Candidate candidate : candidates.subList(0, Math.min(MAX_LIGHTS, candidates.size()))) {
            wanted.computeIfAbsent(candidate.frame(), frame -> new HashSet<>()).add(candidate.glow());
        }
        Iterator<Map.Entry<UUID, Cabin>> cabins = CABINS.entrySet().iterator();
        while (cabins.hasNext()) {
            Map.Entry<UUID, Cabin> entry = cabins.next();
            Set<Glow> keep = wanted.getOrDefault(entry.getKey(), Set.of());
            Iterator<Map.Entry<Glow, Object>> lights = entry.getValue().lights.entrySet().iterator();
            while (lights.hasNext()) {
                Map.Entry<Glow, Object> light = lights.next();
                if (!keep.contains(light.getKey())) {
                    VeilLights.remove(light.getValue());
                    lights.remove();
                }
            }
            if (entry.getValue().lights.isEmpty() && keep.isEmpty()) {
                cabins.remove();
            }
        }
        wanted.forEach(NightLights::lightCabin);
    }

    private static void lightCabin(UUID frame, Set<Glow> glows) {
        Cabin cabin = CABINS.computeIfAbsent(frame, key -> new Cabin());
        for (Glow glow : glows) {
            if (!cabin.lights.containsKey(glow)) {
                Object light = add(glow);
                cabin.lights.put(glow, light);
                if (frame.equals(WORLD)) {
                    VeilLights.place(light, set(MIDDLE, glow.middle()), set(ALONG, glow.along()), set(OUT, glow.out()));
                }
            }
        }
        cabin.anchor = frame.equals(WORLD) ? null : glows.iterator().next().middle();
    }

    private static boolean drawn(Candidate candidate) {
        Cabin cabin = CABINS.get(candidate.frame());
        return cabin != null && cabin.lights.containsKey(candidate.glow());
    }

    private static void place(float partialTick) {
        for (Cabin cabin : CABINS.values()) {
            if (cabin.anchor == null) {
                continue;
            }
            SableClient.Placing placing = SableClient.placing(cabin.anchor, partialTick);
            if (placing == null) {
                continue;
            }
            cabin.lights.forEach((glow, light) -> VeilLights.place(light,
                placing.transform().transformPosition(set(MIDDLE, glow.middle())),
                placing.turn().transform(set(ALONG, glow.along())),
                placing.turn().transform(set(OUT, glow.out()))));
        }
    }

    private static void forget() {
        looking = null;
        if (CABINS.isEmpty() && !BUFFERS.held()) {
            return;
        }
        try {
            CABINS.values().forEach(cabin -> cabin.lights.values().forEach(VeilLights::remove));
            BUFFERS.release();
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOGGER.error("The cabin's blue night lights could not be let go; they stay off until the game is restarted", e);
            }
        } finally {
            CABINS.clear();
        }
    }

    @Nullable
    private static Lamp lamp(BlockState state) {
        if (!state.hasProperty(Brightness.PROPERTY)) {
            return null;
        }
        boolean alarm = Brightness.alarm(state);
        if (!alarm && state.getValue(Brightness.PROPERTY) != Brightness.NIGHT) {
            return null;
        }
        if (state.is(SkylinersRegistry.CABIN_LIGHT.get())) {
            return !alarm && state.getValue(CabinLightBlock.KEPT_ON) ? null : Lamp.PANEL;
        }
        if (state.is(SkylinersRegistry.LIGHT_STRIP.get())) {
            return Lamp.STRIP;
        }
        if (state.is(SkylinersRegistry.PENDANT_LIGHT.get())) {
            return state.getValue(PendantLightBlock.MOUNT) == Mount.FLOOR ? Lamp.FLOOR_LAMP : Lamp.PENDANT;
        }
        return null;
    }

    private static List<Direction> shining(Level level, BlockPos pos, Lamp lamp, BlockState state) {
        return switch (lamp) {
            case STRIP -> List.of(state.getValue(LightStripBlock.FACING).getOpposite());
            case PENDANT, FLOOR_LAMP -> List.of(Direction.DOWN);
            case PANEL -> panel(level, pos);
        };
    }

    private static List<Direction> panel(Level level, BlockPos pos) {
        int[] daylight = new int[DIRECTIONS.length];
        for (Direction way : DIRECTIONS) {
            daylight[way.ordinal()] = daylight(level, pos.relative(way));
        }
        List<Direction> ways = new ArrayList<>(2);
        for (Direction way : DIRECTIONS) {
            int sky = daylight[way.ordinal()];
            int across = daylight[way.getOpposite().ordinal()];
            if (sky >= 0 && sky < OPEN_SKY && (across < 0 || sky <= across + SKY_MARGIN)) {
                ways.add(way);
            }
        }
        return ways;
    }

    private static int daylight(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || !state.getFluidState().isEmpty() ? level.getBrightness(LightLayer.SKY, pos) : -1;
    }

    private static List<Glow> rows(List<Found> lamps) {
        Direction.Axis cabin = cabinAxis(lamps);
        Map<Row, List<Found>> rows = new HashMap<>();
        for (Found lamp : lamps) {
            Direction.Axis along = switch (lamp.out().getAxis()) {
                case X -> Direction.Axis.Z;
                case Z -> Direction.Axis.X;
                case Y -> cabin;
            };
            BlockPos line = along == Direction.Axis.X ? new BlockPos(0, lamp.pos().getY(), lamp.pos().getZ()) : new BlockPos(lamp.pos().getX(), lamp.pos().getY(), 0);
            rows.computeIfAbsent(new Row(lamp.lamp(), lamp.tint(), lamp.out(), along, line), row -> new ArrayList<>()).add(lamp);
        }
        List<Glow> glows = new ArrayList<>();
        rows.forEach((row, members) -> runs(row, members, glows));
        return glows;
    }

    private static void runs(Row row, List<Found> members, List<Glow> glows) {
        members.sort(Comparator.comparingInt(lamp -> lamp.pos().get(row.along())));
        Found first = members.getFirst();
        Found last = first;
        for (Found lamp : members.subList(1, members.size())) {
            int at = lamp.pos().get(row.along());
            boolean nextRun = Math.floorDiv(at, MAX_RUN) != Math.floorDiv(first.pos().get(row.along()), MAX_RUN);
            if (at - last.pos().get(row.along()) > MAX_GAP || nextRun) {
                glows.add(glow(row, first, last));
                first = lamp;
            }
            last = lamp;
        }
        glows.add(glow(row, first, last));
    }

    private static Glow glow(Row row, Found first, Found last) {
        Vec3 along = Vec3.atLowerCornerOf(Direction.fromAxisAndDirection(row.along(), Direction.AxisDirection.POSITIVE).getNormal());
        Vec3 out = Vec3.atLowerCornerOf(row.out().getNormal());
        Lamp lamp = row.lamp();
        Vec3 middle = Vec3.atCenterOf(first.pos()).add(Vec3.atCenterOf(last.pos())).scale(0.5)
            .add(out.scale(lamp.forward + STANDOFF)).add(0, lamp.up, 0);
        double reach = (last.pos().get(row.along()) - first.pos().get(row.along())) / 2.0 + 0.5;
        return new Glow(lamp, row.tint(), middle, along, out, reach);
    }

    private static Direction.Axis cabinAxis(List<Found> lamps) {
        int alongX = 0;
        int alongZ = 0;
        for (Found lamp : lamps) {
            switch (lamp.out().getAxis()) {
                case X -> alongZ++;
                case Z -> alongX++;
                default -> {
                }
            }
        }
        return alongX > alongZ ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static Vector3d set(Vector3d into, Vec3 vector) {
        return into.set(vector.x, vector.y, vector.z);
    }

    private static Object add(Glow glow) {
        Lamp lamp = glow.lamp();
        Object light = VeilLights.add(glow.reach(), lamp.halfWidth, lamp.angle);
        Tint tint = glow.tint();
        VeilLights.shine(light, lamp.distance, tint.red, tint.green, tint.blue, lamp.brightness);
        return light;
    }
}
