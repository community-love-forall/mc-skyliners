package dev.skyliners.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.spaceweather.IncomingStrike;
import dev.skyliners.spaceweather.RockBurst;
import dev.skyliners.spaceweather.RockField;
import dev.skyliners.spaceweather.RockReal;
import dev.skyliners.spaceweather.RockShape;
import dev.skyliners.spaceweather.SpaceRocks;
import dev.skyliners.spaceweather.SpaceWeather;
import dev.skyliners.spaceweather.SpaceWeatherShown;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SpaceWeatherSky {
    private static final int GRACE_TICKS = 200;
    private static final int LOST_TICKS = 5 * 60 * 20;
    private static final int CLEAR_TICKS = 60;
    private static final double TOLD_METEORS = 2;
    private static final double STORM_METEORS = 12;
    private static final double TOLD_NEAREST = 380;
    private static final double TOLD_FARTHEST = 560;
    private static final double TOLD_ACROSS = 260;
    private static final double STORM_NEAREST = 25;
    private static final double STORM_FARTHEST = 320;
    private static final double STREAK_SLOWEST = 140;
    private static final double STREAK_FASTEST = 240;
    private static final double STREAK_PATH = 1600;
    private static final double TAIL_SHORTEST = 18;
    private static final double TAIL_LONGEST = 40;
    private static final float STREAK_WIDTH = 0.5F;
    private static final double STREAK_SEEN_WIDTH = 0.004;
    private static final double STREAK_STRAY = 25;
    private static final double STREAK_STRAY_UP = 15;
    private static final int STREAK_HEAD = 0xFFF8E8;
    private static final int STREAK_TAIL = 0xFF7A1E;
    private static final double STORM_DUST = 3;
    private static final double SEEN_SHARE = 0.92;
    private static final double SEEN_FARTHEST = 720;
    private static final double WHOLE_SHARE = 0.55;
    private static final double FADE_TICKS = 40;
    private static final double TRAIL_SHARE = 3;
    private static final float TRAIL_WIDTH = 0.3F;
    private static final float TRAIL_BRIGHT = 0.3F;
    private static final int ROCK_DUST = 0xC8B8A0;
    private static final int FLIES_ON_TICKS = 100;
    private static final int CHUNKS = 8;
    private static final int MORE_CHUNKS = 7;
    private static final double CHUNK_SMALLEST = 0.12;
    private static final double CHUNK_BIGGEST = 0.35;
    private static final double CHUNK_SPEED = 1.6;
    private static final double CHUNK_CARRIED = 0.3;
    private static final double CHUNK_KEEPS = 0.6;
    private static final double CHUNK_SPREAD = 0.6;
    private static final double CHUNK_TUMBLE = 400;
    private static final double CHUNK_TICKS = 80;
    private static final int PUFFS = 6;
    private static final double PUFF_FROM = 0.5;
    private static final double PUFF_TO = 2.2;
    private static final double PUFF_TICKS = 60;
    private static final int DUST = 0x8C7E6E;
    private static final float DUST_BRIGHT = 0.55F;
    private static final double FLASH_SIZE = 1.6;
    private static final double FLASH_TICKS = 8;
    private static final int FLASH = 0xFFE6B0;
    private static final float CRUNCH_LEAST = 2;
    private static final double CRUNCH_PER_BLOCK = 1.0 / 10;
    private static final float CRUNCH_PITCH = 1.15F;
    private static final RenderType GLOWING = RenderType.create(Skyliners.MOD_ID + "_space_streak", DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
            .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));
    private static final double TICKS = 20;
    private static final long NEVER = Long.MAX_VALUE;
    private static final double BURST_SIZE_UNKNOWN = 3;
    private static final double SIGHTED_EVERY = 5;
    private static final double FLOWN_OFF_MOST = 2 * 60 * TICKS;

    private static long blackoutBegins = NEVER;
    @Nullable
    private static SpaceWeatherShown shown;
    private static long overAt = NEVER;
    private static double overSince = Double.MAX_VALUE;
    private static double lastWayEnds;
    private static final List<Streak> STREAKS = new ArrayList<>();
    private static List<RockField.Rock> rocks = List.of();
    private static final Map<Integer, RockShape.Look> LOOKS = new HashMap<>();
    private static final Map<Integer, IncomingStrike> INCOMING = new LinkedHashMap<>();
    private static final Map<Integer, UUID> REAL = new HashMap<>();
    private static final Map<Integer, Float> REAL_SIZES = new HashMap<>();
    private static final Set<Integer> SEEN_REAL = new HashSet<>();
    private static final Set<Integer> BURST = new HashSet<>();
    private static final Set<Integer> LET_GO = new HashSet<>();
    private static final List<Chunk> CHUNKS_FLYING = new ArrayList<>();
    private static final List<Puff> PUFFS_SEEN = new ArrayList<>();
    private static final Map<Integer, Sighting> SIGHTED = new HashMap<>();
    private static final List<FlownOff> FLOWN_OFF = new ArrayList<>();

    private record Streak(double born, Vec3 passing, Vec3 way, double speed, double tail) {
        double life() {
            return STREAK_PATH / speed * TICKS;
        }
    }

    private record Chunk(Vec3 from, double born, Vec3 velocity, double size, RockShape.Look look) {
    }

    private record Puff(Vec3 at, double born, double from, double to, double life, int colour, float bright) {
    }

    private record Sighting(Vec3 at, double time, Vec3 velocity) {
    }

    private record FlownOff(Vec3 from, double at, Vec3 velocity, double size, RockShape.Look look) {
        Vec3 now(double time) {
            return from.add(velocity.scale((time - at) / TICKS));
        }
    }

    private SpaceWeatherSky() {
    }

    public static void shown(SpaceWeatherShown told) {
        if (told.over()) {
            if (shown != null && shown.startedAt() == told.startedAt()) {
                overAt = DrawingClock.wholeTicks();
                overSince = DrawingClock.gameTime(0F) - told.startedAt();
                shown = told;
                lastWayEnds = lastWayEnds();
                callOffBlackout();
            }
            return;
        }
        forget();
        shown = told;
        if (told.kind() == SpaceWeather.Kind.SOLAR_FLARE) {
            blackoutBegins = told.startedAt() + told.warningTicks() + SpaceWeather.BLACKOUT_AFTER;
        }
        RandomSource random = RandomSource.create(told.seed());
        Vec3 out = SpaceWeather.toward(told.from());
        if (told.kind() == SpaceWeather.Kind.METEOR_SHOWER) {
            meteors(random, out, 0, told.warningTicks(), TOLD_METEORS, true);
            meteors(random, out, told.warningTicks(), told.warningTicks() + told.stormTicks(), STORM_METEORS, false);
        } else if (told.kind().rocky()) {
            meteors(random, out, told.warningTicks(), told.warningTicks() + told.stormTicks(), STORM_DUST, false);
        }
        rocks = RockField.of(told);
        lastWayEnds = lastWayEnds();
    }

    private static double lastWayEnds() {
        double last = shown.warningTicks() + shown.stormTicks();
        for (Streak streak : STREAKS) {
            last = streak.born() <= overSince ? Math.max(last, streak.born() + streak.life()) : last;
        }
        for (RockField.Rock rock : rocks) {
            last = rock.born() <= overSince ? Math.max(last, rock.born() + rock.life()) : last;
        }
        return last;
    }

    public static void incoming(IncomingStrike strike) {
        if (shown != null) {
            INCOMING.put(strike.id(), strike);
        }
    }

    public static void burst(RockBurst burst) {
        if (shown == null || shown.startedAt() != burst.startedAt() || !BURST.add(burst.id())) {
            return;
        }
        double now = DrawingClock.gameTime(0);
        IncomingStrike strike = INCOMING.remove(burst.id());
        RockField.Rock rock = burst.id() >= 0 && burst.id() < rocks.size() ? rocks.get(burst.id()) : null;
        double size = burstSize(burst.id(), strike, rock);
        Vec3 drawn = strike != null ? strike.position(target(strike, 0), now) : rock != null ? rock.at(shown.anchor(now - shown.startedAt()), now - shown.startedAt()) : null;
        Vec3 at = drawn != null && drawn.distanceTo(burst.at()) < size * 2 ? drawn : burst.at();
        RandomSource random = RandomSource.create(burst.id() * 31L + burst.startedAt());
        Vec3 moving = strike != null ? strike.way().scale(strike.speed()) : rock != null ? rock.way().scale(rock.speed()) : Vec3.ZERO;
        bursting(random, at, burst.way(), moving, size, now);
        crunch(at, size);
    }

    private static double burstSize(int id, @Nullable IncomingStrike strike, @Nullable RockField.Rock rock) {
        if (REAL_SIZES.containsKey(id)) {
            return REAL_SIZES.get(id);
        }
        return strike != null ? strike.size() : rock != null ? rock.size() : BURST_SIZE_UNKNOWN;
    }

    public static int burstsSeen() {
        return BURST.size();
    }

    public static int rocksFlying() {
        if (shown == null) {
            return 0;
        }
        double since = DrawingClock.gameTime(0F) - shown.startedAt();
        long drawn = rocks.stream().filter(rock -> rock.age(since) > 0 && rock.age(since) < 1 && rock.born() <= overSince && !gone(rock.id())).count();
        return (int) drawn + REAL.size() + FLOWN_OFF.size();
    }

    public static double realFarthest() {
        LocalPlayer player = Minecraft.getInstance().player;
        double farthest = 0;
        for (UUID body : REAL.values()) {
            Vec3 at = player == null ? null : SableClient.bodyCentre(body);
            farthest = at == null ? farthest : Math.max(farthest, at.distanceTo(player.getEyePosition()));
        }
        return farthest;
    }

    private static boolean gone(int id) {
        UUID body = REAL.get(id);
        if (body != null && SableClient.bodyCentre(body) != null) {
            SEEN_REAL.add(id);
        }
        return BURST.contains(id) || LET_GO.contains(id) || body != null && SEEN_REAL.contains(id);
    }

    public static void real(RockReal told) {
        if (shown == null || shown.startedAt() != told.startedAt()) {
            return;
        }
        if (told.stage() == RockReal.Stage.BODY) {
            REAL.put(told.id(), told.body());
            REAL_SIZES.put(told.id(), told.size());
            return;
        }
        REAL.remove(told.id());
        Float size = REAL_SIZES.remove(told.id());
        SEEN_REAL.remove(told.id());
        Sighting last = SIGHTED.remove(told.id());
        if (told.stage() == RockReal.Stage.GONE) {
            LET_GO.add(told.id());
            flyOff(told.id(), last, size);
        }
    }

    private static void flyOff(int id, @Nullable Sighting last, @Nullable Float size) {
        if (last != null && size != null && last.velocity().lengthSqr() > 0) {
            FLOWN_OFF.add(new FlownOff(last.at(), last.time(), last.velocity(), size, look(id, seedOf(id))));
        }
    }

    private static long seedOf(int id) {
        IncomingStrike strike = INCOMING.get(id);
        if (strike != null) {
            return strike.seed();
        }
        return id >= 0 && id < rocks.size() ? rocks.get(id).seed() : id * 31L + shown.startedAt();
    }

    private static void sight(double now) {
        for (Map.Entry<Integer, UUID> real : REAL.entrySet()) {
            Vec3 at = SableClient.bodyCentre(real.getValue());
            Sighting last = SIGHTED.get(real.getKey());
            if (at != null && (last == null || now - last.time() >= SIGHTED_EVERY)) {
                Vec3 velocity = last == null ? Vec3.ZERO : at.subtract(last.at()).scale(TICKS / (now - last.time()));
                SIGHTED.put(real.getKey(), new Sighting(at, now, velocity));
            }
        }
    }

    private static void bursting(RandomSource random, Vec3 at, Vec3 shot, Vec3 moving, double size, double now) {
        int count = CHUNKS + random.nextInt(MORE_CHUNKS + 1);
        for (int i = 0; i < count; i++) {
            Vec3 out = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).normalize();
            double speed = CHUNK_SPEED * size * (1 + (random.nextDouble() * 2 - 1) * CHUNK_SPREAD);
            Vec3 velocity = out.scale(speed).add(shot.scale(CHUNK_SPEED * size * CHUNK_CARRIED)).add(moving.scale(CHUNK_KEEPS));
            double chunk = size * Mth.lerp(random.nextDouble(), CHUNK_SMALLEST, CHUNK_BIGGEST);
            CHUNKS_FLYING.add(new Chunk(at.add(out.scale(size * 0.3)), now, velocity, chunk, RockShape.look(random.nextLong())));
        }
        for (int i = 0; i < PUFFS; i++) {
            Vec3 off = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(size * 0.6);
            PUFFS_SEEN.add(new Puff(at.add(off), now, size * PUFF_FROM, size * PUFF_TO * (0.7 + random.nextDouble() * 0.6), PUFF_TICKS, DUST, DUST_BRIGHT));
        }
        PUFFS_SEEN.add(new Puff(at, now, size * FLASH_SIZE, size * FLASH_SIZE * 1.4, FLASH_TICKS, FLASH, 1));
    }

    private static void crunch(Vec3 at, double size) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 ear = minecraft.gameRenderer.getMainCamera().getPosition();
        float volume = (float) (CRUNCH_LEAST + ear.distanceTo(at) * CRUNCH_PER_BLOCK);
        float pitch = (float) (CRUNCH_PITCH * Mth.clamp(4 / Math.max(size, 1), 0.5, 1.4));
        minecraft.getSoundManager().play(new SimpleSoundInstance(SkylinersRegistry.SPACE_ASTEROID_STRIKE.get(), SoundSource.BLOCKS, volume, pitch,
            RandomSource.create(), at.x, at.y, at.z));
    }

    @Nullable
    static SpaceWeather.Kind blowing() {
        return shown == null || overAt != NEVER ? null : shown.kind();
    }

    private static void callOffBlackout() {
        if (DrawingClock.gameTime(0F) < blackoutBegins) {
            blackoutBegins = NEVER;
        }
    }

    public static boolean blackedOut() {
        double into = DrawingClock.gameTime(0F) - blackoutBegins;
        return into >= 0 && into < SpaceWeather.blackoutTicks();
    }

    @Nullable
    static SpaceWeatherShown shown() {
        return shown;
    }

    static long sinceOver() {
        return overAt == NEVER ? -1 : DrawingClock.wholeTicks() - overAt;
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
        shown = null;
        blackoutBegins = NEVER;
    }

    private static void forget() {
        overAt = NEVER;
        overSince = Double.MAX_VALUE;
        SIGHTED.clear();
        FLOWN_OFF.clear();
        STREAKS.clear();
        rocks = List.of();
        LOOKS.clear();
        INCOMING.clear();
        REAL.clear();
        REAL_SIZES.clear();
        SEEN_REAL.clear();
        BURST.clear();
        LET_GO.clear();
        CHUNKS_FLYING.clear();
        PUFFS_SEEN.clear();
    }

    static boolean rockSighted(Vec3 from, Vec3 way, double reach) {
        if (shown == null) {
            return false;
        }
        Vec3 unit = way.normalize();
        for (Map.Entry<Integer, UUID> real : REAL.entrySet()) {
            Vec3 at = SableClient.bodyCentre(real.getValue());
            if (at != null && SpaceRocks.meets(from, unit, at, sizeOf(real.getKey()) / 2 + SpaceRocks.GRACE, reach) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static double sizeOf(int id) {
        Float real = REAL_SIZES.get(id);
        if (real != null) {
            return real;
        }
        IncomingStrike strike = INCOMING.get(id);
        if (strike != null) {
            return strike.size();
        }
        return id >= 0 && id < rocks.size() ? rocks.get(id).size() : 0;
    }

    private static void meteors(RandomSource random, Vec3 out, double from, double to, double perSecond, boolean onHorizon) {
        int count = (int) Math.round((to - from) / TICKS * perSecond);
        Vec3 across = new Vec3(-out.z, 0, out.x);
        for (int i = 0; i < count; i++) {
            Vec3 way = strayed(random, onHorizon ? across.scale(random.nextBoolean() ? 1 : -1) : out.reverse(), STREAK_STRAY, STREAK_STRAY_UP);
            Vec3 passing = onHorizon ? onHorizon(random, out) : beside(random, way);
            double speed = Mth.lerp(random.nextDouble(), STREAK_SLOWEST, STREAK_FASTEST);
            double born = Math.max(0, Mth.lerp(random.nextDouble(), from, to) - STREAK_PATH / 2 / speed * TICKS);
            STREAKS.add(new Streak(born, passing, way, speed, Mth.lerp(random.nextDouble(), TAIL_SHORTEST, TAIL_LONGEST)));
        }
    }

    private static Vec3 strayed(RandomSource random, Vec3 way, double round, double up) {
        return way.yRot((float) Math.toRadians((random.nextDouble() * 2 - 1) * round))
            .add(0, Math.sin(Math.toRadians((random.nextDouble() * 2 - 1) * up)), 0).normalize();
    }

    private static Vec3 onHorizon(RandomSource random, Vec3 out) {
        Vec3 across = new Vec3(-out.z, 0, out.x);
        double off = Mth.lerp(random.nextDouble(), TOLD_NEAREST, TOLD_FARTHEST);
        return out.scale(off).add(across.scale((random.nextDouble() * 2 - 1) * TOLD_ACROSS)).add(0, (random.nextDouble() - 0.3) * off * 0.15, 0);
    }

    private static Vec3 beside(RandomSource random, Vec3 way) {
        Vec3 side = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        Vec3 across = side.subtract(way.scale(side.dot(way)));
        if (across.lengthSqr() < 1e-6) {
            across = new Vec3(-way.z, 0, way.x);
        }
        return across.normalize().scale(Mth.lerp(Math.sqrt(random.nextDouble()), STORM_NEAREST, STORM_FARTHEST));
    }

    private static Vec3 target(IncomingStrike strike, float partial) {
        return LaserBolts.inWorld(SableClient.placing(strike.onHer(), partial), strike.onHer());
    }

    public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || shown == null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = DrawingClock.gameTime(partial);
        double since = now - shown.startedAt();
        if (passed(since)) {
            forget();
            shown = null;
            return;
        }
        INCOMING.values().removeIf(strike -> now > strike.at() + FLIES_ON_TICKS);
        CHUNKS_FLYING.removeIf(chunk -> now - chunk.born() > CHUNK_TICKS);
        PUFFS_SEEN.removeIf(puff -> now - puff.born() > puff.life());
        sight(now);
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Vec3 anchor = shown.anchor(since);
        Vector3f sun = sunWay(partial);
        double seen = Math.min(SEEN_FARTHEST, Minecraft.getInstance().gameRenderer.getDepthFar() * SEEN_SHARE);
        FLOWN_OFF.removeIf(rock -> rock.now(now).distanceTo(eye) > seen || now - rock.at() > FLOWN_OFF_MOST);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        FogRenderer.setupNoFog();
        Sky sky = new Sky(pose, buffers, event.getFrustum(), eye, sun, seen);
        drawRocks(sky, anchor, since);
        drawFlownOff(sky, now);
        drawIncoming(sky, now, partial);
        drawChunks(sky, now);
        buffers.endBatch(RockMeshes.ROCK);
        drawStreaks(sky, anchor, since);
        drawTrails(sky, now, partial);
        drawPuffs(sky, camera, now);
        buffers.endBatch(GLOWING);
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
        pose.popPose();
    }

    private static boolean passed(double since) {
        boolean bodies = !REAL.isEmpty() || !FLOWN_OFF.isEmpty();
        boolean toldOver = overAt != NEVER && DrawingClock.wholeTicks() - overAt > CLEAR_TICKS;
        boolean ended = since > lastWayEnds && !bodies && (toldOver || since > lastWayEnds + GRACE_TICKS);
        return ended || since > lastWayEnds + LOST_TICKS;
    }

    private record Sky(PoseStack pose, MultiBufferSource buffers, Frustum frustum, Vec3 eye, Vector3f sun, double seen) {
        float fade(Vec3 at) {
            double away = at.distanceTo(eye);
            double whole = seen * WHOLE_SHARE;
            return away >= seen ? 0 : away <= whole ? 1 : (float) (1 - (away - whole) / (seen - whole));
        }

        boolean inSight(Vec3 at, double size) {
            return frustum.isVisible(AABB.ofSize(at, size, size, size));
        }
    }

    static Vector3f sunWay(float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        double turned = level == null ? 0 : level.getTimeOfDay(partial) * Math.PI * 2;
        return new Vector3f((float) -Math.sin(turned), (float) Math.cos(turned), 0);
    }

    private static RockShape.Look look(int id, long seed) {
        return LOOKS.computeIfAbsent(id, key -> RockShape.look(seed));
    }

    private static void drawRocks(Sky sky, Vec3 anchor, double since) {
        VertexConsumer buffer = sky.buffers().getBuffer(RockMeshes.ROCK);
        for (RockField.Rock rock : rocks) {
            double age = rock.age(since);
            if (age <= 0 || age >= 1 || rock.born() > overSince || gone(rock.id())) {
                continue;
            }
            Vec3 at = rock.at(anchor, since);
            float fade = Math.min(sky.fade(at), (float) Math.min(1, Math.min(age, 1 - age) * rock.life() / FADE_TICKS));
            if (fade > 0 && sky.inSight(at, rock.size() * 2)) {
                RockShape.Look look = look(rock.id(), rock.seed());
                Vec3 off = at.subtract(sky.eye());
                RockMeshes.draw(buffer, sky.pose(), off.x, off.y, off.z, rock.size(), look, look.turned(since / TICKS), fade, sky.sun());
            }
        }
    }

    private static void drawFlownOff(Sky sky, double now) {
        VertexConsumer buffer = sky.buffers().getBuffer(RockMeshes.ROCK);
        for (FlownOff rock : FLOWN_OFF) {
            Vec3 at = rock.now(now);
            float fade = sky.fade(at);
            if (fade > 0 && sky.inSight(at, rock.size() * 2)) {
                Vec3 off = at.subtract(sky.eye());
                RockMeshes.draw(buffer, sky.pose(), off.x, off.y, off.z, rock.size(), rock.look(), rock.look().turned(now / TICKS), fade, sky.sun());
            }
        }
    }

    private static void drawIncoming(Sky sky, double now, float partial) {
        VertexConsumer buffer = sky.buffers().getBuffer(RockMeshes.ROCK);
        for (IncomingStrike strike : INCOMING.values()) {
            if (!strike.rock() || gone(strike.id())) {
                continue;
            }
            Vec3 at = strike.position(target(strike, partial), now);
            float fade = sky.fade(at);
            if (fade > 0 && sky.inSight(at, strike.size() * 2)) {
                RockShape.Look look = look(strike.id(), strike.seed());
                Vec3 off = at.subtract(sky.eye());
                RockMeshes.draw(buffer, sky.pose(), off.x, off.y, off.z, strike.size(), look, look.turned((strike.at() - now) / TICKS), fade, sky.sun());
            }
        }
    }

    private static void drawChunks(Sky sky, double now) {
        VertexConsumer buffer = sky.buffers().getBuffer(RockMeshes.ROCK);
        for (Chunk chunk : CHUNKS_FLYING) {
            double age = now - chunk.born();
            Vec3 at = chunk.from().add(chunk.velocity().scale(age / TICKS));
            float fade = Math.min(sky.fade(at), (float) Math.min(1, (CHUNK_TICKS - age) / FADE_TICKS));
            if (fade > 0 && sky.inSight(at, chunk.size() * 2)) {
                Vec3 off = at.subtract(sky.eye());
                Quaternionf turned = chunk.look().turned(age / TICKS * CHUNK_TUMBLE / Math.max(1, Math.abs(chunk.look().firstTumble())));
                RockMeshes.draw(buffer, sky.pose(), off.x, off.y, off.z, chunk.size(), chunk.look(), turned, fade, sky.sun());
            }
        }
    }

    private static void drawStreaks(Sky sky, Vec3 anchor, double since) {
        VertexConsumer glow = sky.buffers().getBuffer(GLOWING);
        Matrix4f matrix = sky.pose().last().pose();
        for (Streak streak : STREAKS) {
            double age = (since - streak.born()) / streak.life();
            if (age <= 0 || age >= 1 || streak.born() > overSince) {
                continue;
            }
            double along = (age - 0.5) * STREAK_PATH;
            Vec3 head = anchor.add(streak.passing()).add(streak.way().scale(along));
            Vec3 tail = head.subtract(streak.way().scale(Math.min(streak.tail(), along + STREAK_PATH / 2)));
            ribbon(glow, matrix, sky.eye(), head, tail, STREAK_WIDTH, sky.fade(head));
        }
    }

    private static void drawTrails(Sky sky, double now, float partial) {
        VertexConsumer glow = sky.buffers().getBuffer(GLOWING);
        Matrix4f matrix = sky.pose().last().pose();
        for (IncomingStrike strike : INCOMING.values()) {
            if (gone(strike.id())) {
                continue;
            }
            Vec3 at = strike.position(target(strike, partial), now);
            Vec3 course = strike.way();
            if (strike.rock()) {
                float width = (float) Math.max(STREAK_WIDTH, strike.size() * TRAIL_WIDTH);
                dustWake(glow, matrix, sky.eye(), at, at.subtract(course.scale(strike.size() * TRAIL_SHARE)), width, sky.fade(at) * TRAIL_BRIGHT);
            } else {
                ribbon(glow, matrix, sky.eye(), at, at.subtract(course.scale(TAIL_LONGEST)), STREAK_WIDTH * 1.5F, sky.fade(at));
            }
        }
    }

    private static void drawPuffs(Sky sky, Camera camera, double now) {
        VertexConsumer glow = sky.buffers().getBuffer(GLOWING);
        Matrix4f matrix = sky.pose().last().pose();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        for (Puff puff : PUFFS_SEEN) {
            double age = (now - puff.born()) / puff.life();
            if (age < 0 || age >= 1 || !sky.inSight(puff.at(), puff.to())) {
                continue;
            }
            float half = (float) (Mth.lerp(Math.sqrt(age), puff.from(), puff.to()) / 2);
            float bright = (float) (puff.bright() * (1 - age) * (1 - age)) * sky.fade(puff.at());
            Vec3 off = puff.at().subtract(sky.eye());
            billboard(glow, matrix, off, left, up, half, FastColor.ARGB32.color(Math.round(255 * bright), puff.colour()));
        }
    }

    private static void billboard(VertexConsumer glow, Matrix4f matrix, Vec3 off, Vector3f left, Vector3f up, float half, int colour) {
        float x = (float) off.x;
        float y = (float) off.y;
        float z = (float) off.z;
        int faded = FastColor.ARGB32.color(0, colour);
        float lx = left.x() * half;
        float ly = left.y() * half;
        float lz = left.z() * half;
        float ux = up.x() * half;
        float uy = up.y() * half;
        float uz = up.z() * half;
        quad(glow, matrix, x, y, z, faded, colour, x + lx, y + ly, z + lz, x + ux, y + uy, z + uz);
        quad(glow, matrix, x, y, z, faded, colour, x + ux, y + uy, z + uz, x - lx, y - ly, z - lz);
        quad(glow, matrix, x, y, z, faded, colour, x - lx, y - ly, z - lz, x - ux, y - uy, z - uz);
        quad(glow, matrix, x, y, z, faded, colour, x - ux, y - uy, z - uz, x + lx, y + ly, z + lz);
    }

    private static void quad(VertexConsumer glow, Matrix4f matrix, float x, float y, float z, int faded, int colour, float ax, float ay, float az,
        float bx, float by, float bz) {
        glow.addVertex(matrix, x, y, z).setColor(colour);
        glow.addVertex(matrix, ax, ay, az).setColor(faded);
        glow.addVertex(matrix, (ax + bx) / 2, (ay + by) / 2, (az + bz) / 2).setColor(faded);
        glow.addVertex(matrix, bx, by, bz).setColor(faded);
    }

    private static void ribbon(VertexConsumer glow, Matrix4f matrix, Vec3 eye, Vec3 head, Vec3 tail, float width, float strength) {
        Vec3 from = head.subtract(eye);
        Vec3 to = tail.subtract(eye);
        Vec3 half = halfAcross(from, to, width);
        if (half == null || strength <= 0) {
            return;
        }
        int headColour = FastColor.ARGB32.color(Math.round(255 * Math.min(1, strength)), STREAK_HEAD);
        int tailColour = FastColor.ARGB32.color(0, STREAK_TAIL);
        glow.addVertex(matrix, (float) (from.x + half.x), (float) (from.y + half.y), (float) (from.z + half.z)).setColor(headColour);
        glow.addVertex(matrix, (float) (from.x - half.x), (float) (from.y - half.y), (float) (from.z - half.z)).setColor(headColour);
        glow.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z).setColor(tailColour);
        glow.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z).setColor(tailColour);
    }

    private static void dustWake(VertexConsumer glow, Matrix4f matrix, Vec3 eye, Vec3 head, Vec3 tail, float width, float strength) {
        Vec3 from = head.subtract(eye);
        Vec3 to = tail.subtract(eye);
        Vec3 half = halfAcross(from, to, width);
        if (half == null || strength <= 0) {
            return;
        }
        int middle = FastColor.ARGB32.color(Math.round(255 * Math.min(1, strength)), ROCK_DUST);
        wakeSide(glow, matrix, from, half, to, middle);
        wakeSide(glow, matrix, from, half.reverse(), to, middle);
    }

    private static void wakeSide(VertexConsumer glow, Matrix4f matrix, Vec3 from, Vec3 half, Vec3 to, int middle) {
        int faded = FastColor.ARGB32.color(0, middle);
        glow.addVertex(matrix, (float) from.x, (float) from.y, (float) from.z).setColor(middle);
        glow.addVertex(matrix, (float) (from.x + half.x), (float) (from.y + half.y), (float) (from.z + half.z)).setColor(faded);
        glow.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z).setColor(faded);
        glow.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z).setColor(faded);
    }

    @Nullable
    private static Vec3 halfAcross(Vec3 from, Vec3 to, float width) {
        Vec3 side = from.subtract(to).cross(from);
        return side.lengthSqr() < 1e-9 ? null : side.normalize().scale(Math.max(width, from.length() * STREAK_SEEN_WIDTH));
    }
}
