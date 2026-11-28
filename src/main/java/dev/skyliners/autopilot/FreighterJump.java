package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.engineering.JumpDriveBlock;
import dev.skyliners.spaceweather.SpaceWeather;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FreighterJump {
    static final int SPOOL_TICKS = 70;
    static final int GO_TICKS = 25;
    static final int LONGEST_WAIT = 200;
    private static final int MOST_PRELOAD = 10;
    private static final int RING_TICKS = 2;
    private static final int ESTIMATES = 4;
    private static final int UNSEEN_GROWTH = 24;
    private static final int GUESSES_PER_TICK = 2;
    private static final int TICKET_TICKS = LONGEST_WAIT + GO_TICKS + 200;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("skyliners_hyperspace_jump", Comparator.comparingLong(ChunkPos::toLong),
        TICKET_TICKS);
    static final double NEAREST = 128;
    static final int CLEARANCE = 10;
    private static final int SETTLE_TICKS = 5;
    private static final int SETTLE_FROM = 2;
    private static final double LEFT_BEHIND = 2;
    private static final int MARGIN = 4;

    public enum Answer implements StringRepresentable {
        JUMPING,
        NO_PIN,
        NOT_FLYING,
        TOO_NEAR,
        BUSY,
        SWITCHED_OFF;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private boolean jumping;
    private int ticks;
    private int goAt = -1;
    private double toX;
    private double toZ;
    private ChunkPos toChunk = ChunkPos.ZERO;
    private int preload;
    private int under;
    private int asked;
    private int around;
    private int hull;
    private final List<ChunkPos> footprint = new ArrayList<>();
    private final Long2IntMap guesses = new Long2IntOpenHashMap();
    private int guessed;
    private int loadedAfter = -1;
    private long jumpedAt = -1;
    private final List<Rider> riders = new ArrayList<>();
    private int settling;

    private record Rider(Entity entity, Vec3 aboard) {
    }

    boolean jumping() {
        return jumping;
    }

    int loadedAfter() {
        return loadedAfter;
    }

    long jumpedAt() {
        return jumpedAt;
    }

    Answer start(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, @Nullable BlockPos drive) {
        if (jumping) {
            return Answer.BUSY;
        }
        Answer refused = refusal(autopilot, middle);
        if (refused != null) {
            return refused;
        }
        jumping = true;
        ticks = 0;
        goAt = -1;
        loadedAfter = -1;
        toX = autopilot.orbitX;
        toZ = autopilot.orbitZ;
        toChunk = new ChunkPos(BlockPos.containing(toX, 0, toZ));
        hull = reach(autopilot, autopilot.frame());
        around = hull + MARGIN;
        under = Mth.ceil(around / (double) SectionPos.SECTION_SIZE);
        lookAround(Mth.floor(toX), Mth.floor(toZ));
        preload = Math.max(under, Math.min(MOST_PRELOAD, level.getServer().getPlayerList().getViewDistance()));
        asked = under;
        level.getChunkSource().addRegionTicket(TICKET, toChunk, asked, toChunk);
        tell(autopilot, HyperspaceJump.Stage.SPOOL, SPOOL_TICKS);
        JumpDriveBlock.spoolForJump(level, drive == null ? null : autopilot.getBlockPos().offset(drive));
        return Answer.JUMPING;
    }

    @Nullable
    static Answer refusal(AutopilotBlockEntity autopilot, Vec3 middle) {
        if (!SkylinersConfig.FREIGHTER_HYPERSPACE_JUMP.get()) {
            return Answer.SWITCHED_OFF;
        }
        if (autopilot.lateral != AutopilotBlockEntity.Lateral.DESTINATION) {
            return Answer.NO_PIN;
        }
        if (!flyingAlong(autopilot)) {
            return Answer.NOT_FLYING;
        }
        return Math.hypot(autopilot.orbitX - middle.x, autopilot.orbitZ - middle.z) < NEAREST ? Answer.TOO_NEAR : null;
    }

    static boolean flyingAlong(AutopilotBlockEntity autopilot) {
        return (autopilot.phase == AutopilotBlockEntity.Phase.CLIMB || autopilot.phase == AutopilotBlockEntity.Phase.CRUISE) && !autopilot.comingIn();
    }

    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State state, Vec3 middle, FreighterPilot pilot, @Nullable BlockPos drive) {
        settle(level, autopilot);
        if (!jumping) {
            return;
        }
        ticks++;
        if (goAt < 0 && !flyingAlong(autopilot)) {
            callOff(level, autopilot, drive);
            return;
        }
        if (goAt < 0) {
            letGoWhenReady(level, autopilot, state, middle);
        } else if (ticks >= goAt) {
            arrive(level, autopilot, state, middle, pilot, drive);
        }
    }

    private void askFurther(ServerLevel level) {
        if (asked < preload && ticks % RING_TICKS == 0) {
            asked++;
            level.getChunkSource().addRegionTicket(TICKET, toChunk, asked, toChunk);
        }
    }

    private void lookAround(int x, int z) {
        footprint.clear();
        guesses.clear();
        guessed = 0;
        for (int chunkX = (x - around) >> 4; chunkX <= (x + around) >> 4; chunkX++) {
            for (int chunkZ = (z - around) >> 4; chunkZ <= (z + around) >> 4; chunkZ++) {
                footprint.add(new ChunkPos(chunkX, chunkZ));
            }
        }
    }

    private void guessAhead(ServerLevel level) {
        int until = Math.min(footprint.size(), guessed + GUESSES_PER_TICK);
        for (; guessed < until; guessed++) {
            ChunkPos chunk = footprint.get(guessed);
            if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) {
                guesses.put(chunk.toLong(), estimated(level, chunk));
            }
        }
    }

    private void letGoWhenReady(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State state, Vec3 middle) {
        askFurther(level);
        guessAhead(level);
        boolean loaded = loadedAfter >= 0 || landIn(level, under);
        if (loaded && loadedAfter < 0) {
            loadedAfter = ticks;
        }
        if (ticks >= SPOOL_TICKS && (loaded || ticks >= LONGEST_WAIT)) {
            goAt = ticks + GO_TICKS;
            tell(autopilot, HyperspaceJump.Stage.GO, GO_TICKS);
            showLettingGo(level, autopilot, state, middle);
        }
    }

    private void showLettingGo(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State state, Vec3 middle) {
        if (!SkylinersConfig.FREIGHTER_HYPERSPACE_WAKE.get()) {
            return;
        }
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        Vec3 among = SableFlight.toPlot(level, autopilot.getBlockPos(), middle, false);
        show(level, new HyperspaceWake(HyperspaceWake.Stage.GATHER, middle, among, state.nose(), hull, GO_TICKS), aboard);
        sound(level, HyperspaceSound.Part.CHARGE, middle, aboard);
        Vec3 out = new Vec3(toX, middle.y + heightOut(level, autopilot, state) - state.position().y, toZ);
        show(level, new HyperspaceWake(HyperspaceWake.Stage.INBOUND, out, out, state.nose(), hull, GO_TICKS), aboard);
        sound(level, HyperspaceSound.Part.RUSH, out, aboard);
    }

    private boolean landIn(ServerLevel level, int out) {
        for (int x = -out; x <= out; x++) {
            if (!columnIn(level, toChunk.x + x, out)) {
                return false;
            }
        }
        return true;
    }

    private boolean columnIn(ServerLevel level, int chunkX, int out) {
        for (int z = -out; z <= out; z++) {
            if (level.getChunkSource().getChunkNow(chunkX, toChunk.z + z) == null) {
                return false;
            }
        }
        return true;
    }

    private void arrive(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State state, Vec3 middle, FreighterPilot pilot,
                        @Nullable BlockPos drive) {
        jumping = false;
        double height = heightOut(level, autopilot, state);
        Vec3 by = new Vec3(toX - middle.x, height - state.position().y, toZ - middle.z);
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        riders.clear();
        aboard.stream().map(Entity::getRootVehicle).distinct().filter(rider -> !SableFlight.inPlot(rider))
            .forEach(rider -> riders.add(new Rider(rider, SableFlight.toPlot(level, autopilot.getBlockPos(), rider.position(), false))));
        Vec3 among = SableFlight.toPlot(level, autopilot.getBlockPos(), middle, false);
        if (!SableFlight.jump(autopilot, by)) {
            callOff(level, autopilot, drive);
            return;
        }
        settling = SETTLE_FROM + SETTLE_TICKS;
        autopilot.targetAltitude = Math.max(autopilot.targetAltitude, height);
        pilot.jumped();
        SpaceWeather weather = autopilot.spaceWeather();
        if (weather != null) {
            weather.leftBehind(level, autopilot);
        }
        aboard.forEach(player -> PacketDistributor.sendToPlayer(player, new HyperspaceJump(HyperspaceJump.Stage.ARRIVE, GO_TICKS)));
        jumpedAt = level.getGameTime();
        show(level, new HyperspaceWake(HyperspaceWake.Stage.DEPART, middle, middle, state.nose(), hull, 0), aboard);
        sound(level, HyperspaceSound.Part.WHUMP, middle, aboard);
        Vec3 out = middle.add(by);
        show(level, new HyperspaceWake(HyperspaceWake.Stage.ARRIVE, out, among, state.nose(), hull, 0), aboard);
        sound(level, HyperspaceSound.Part.THUNDER, out, aboard);
        JumpDriveBlock.fireForJump(level, drive == null ? null : autopilot.getBlockPos().offset(drive));
        autopilot.changed();
    }

    private double heightOut(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State state) {
        BoundingBox frame = autopilot.frame();
        double below = frame == null ? 0 : autopilot.getBlockPos().getY() - frame.minY();
        int highest = highestAround(level, Mth.floor(toX), Mth.floor(toZ));
        return Math.max(state.position().y, highest + CLEARANCE + below + 1);
    }

    private static void show(ServerLevel level, HyperspaceWake wake, List<ServerPlayer> aboard) {
        tellOutside(level, wake, wake.at(), HyperspaceWake.SEEN_WITHIN, aboard);
    }

    private static void sound(ServerLevel level, HyperspaceSound.Part part, Vec3 at, List<ServerPlayer> aboard) {
        tellOutside(level, new HyperspaceSound(part, at), at, HyperspaceSound.HEARD_WITHIN, aboard);
    }

    private static void tellOutside(ServerLevel level, CustomPacketPayload message, Vec3 at, double within, List<ServerPlayer> aboard) {
        if (!SkylinersConfig.FREIGHTER_HYPERSPACE_WAKE.get()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) < within * within && !aboard.contains(player)) {
                PacketDistributor.sendToPlayer(player, message);
            }
        }
    }

    private void settle(ServerLevel level, AutopilotBlockEntity autopilot) {
        if (settling <= 0) {
            return;
        }
        settling--;
        SableFlight.letGoAboard(autopilot);
        if (settling >= SETTLE_TICKS) {
            return;
        }
        for (Rider rider : riders) {
            Vec3 there = SableFlight.toWorld(level, rider.aboard());
            if (rider.entity().isAlive() && rider.entity().position().distanceTo(there) > LEFT_BEHIND) {
                rider.entity().setDeltaMovement(Vec3.ZERO);
                rider.entity().teleportTo(there.x, there.y, there.z);
            }
        }
        if (settling == 0) {
            riders.clear();
        }
    }

    private static int reach(AutopilotBlockEntity autopilot, @Nullable BoundingBox frame) {
        Vec3 middle = FreighterFlight.middleOf(autopilot);
        if (frame == null || middle == null) {
            return 0;
        }
        double across = Math.max(Math.abs(frame.minX() - middle.x), Math.abs(frame.maxX() + 1 - middle.x));
        double along = Math.max(Math.abs(frame.minZ() - middle.z), Math.abs(frame.maxZ() + 1 - middle.z));
        return (int) Math.ceil(Math.hypot(across, along));
    }

    private int highestAround(ServerLevel level, int x, int z) {
        int highest = level.getMinBuildHeight();
        for (ChunkPos at : footprint) {
            ChunkAccess chunk = level.getChunkSource().getChunkNow(at.x, at.z);
            highest = Math.max(highest, chunk != null ? highestIn(chunk, x, z, around) : guess(level, at));
        }
        return highest;
    }

    private int guess(ServerLevel level, ChunkPos chunk) {
        return guesses.containsKey(chunk.toLong()) ? guesses.get(chunk.toLong()) : estimated(level, chunk);
    }

    private static int estimated(ServerLevel level, ChunkPos chunk) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        int highest = level.getMinBuildHeight();
        int step = SectionPos.SECTION_SIZE / ESTIMATES;
        for (int column = 0; column < (ESTIMATES + 1) * (ESTIMATES + 1); column++) {
            int x = chunk.getMinBlockX() + Math.min(column % (ESTIMATES + 1) * step, SectionPos.SECTION_MAX_INDEX);
            int z = chunk.getMinBlockZ() + Math.min(column / (ESTIMATES + 1) * step, SectionPos.SECTION_MAX_INDEX);
            highest = Math.max(highest, generator.getBaseHeight(x, z, Heightmap.Types.MOTION_BLOCKING, level, level.getChunkSource().randomState()));
        }
        return highest + UNSEEN_GROWTH;
    }

    private static int highestIn(ChunkAccess chunk, int x, int z, int reach) {
        int highest = Integer.MIN_VALUE;
        int fromX = Math.max(chunk.getPos().getMinBlockX(), x - reach);
        int toX = Math.min(chunk.getPos().getMaxBlockX(), x + reach);
        for (int column = fromX; column <= toX; column++) {
            highest = Math.max(highest, highestAlong(chunk, column, x, z, reach));
        }
        return highest;
    }

    private static int highestAlong(ChunkAccess chunk, int column, int x, int z, int reach) {
        int highest = Integer.MIN_VALUE;
        int across = column - x;
        int fromZ = Math.max(chunk.getPos().getMinBlockZ(), z - reach);
        int toZ = Math.min(chunk.getPos().getMaxBlockZ(), z + reach);
        for (int row = fromZ; row <= toZ; row++) {
            int along = row - z;
            if (across * across + along * along <= reach * reach) {
                highest = Math.max(highest, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, column & 15, row & 15));
            }
        }
        return highest;
    }

    private void callOff(ServerLevel level, AutopilotBlockEntity autopilot, @Nullable BlockPos drive) {
        jumping = false;
        tell(autopilot, HyperspaceJump.Stage.CANCEL, 0);
        JumpDriveBlock.spinDown(level, drive == null ? null : autopilot.getBlockPos().offset(drive));
    }

    private static void tell(AutopilotBlockEntity autopilot, HyperspaceJump.Stage stage, int ticks) {
        HyperspaceJump step = new HyperspaceJump(stage, ticks);
        Aboard.players(autopilot).forEach(player -> PacketDistributor.sendToPlayer(player, step));
    }
}
