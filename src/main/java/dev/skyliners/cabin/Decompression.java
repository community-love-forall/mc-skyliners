package dev.skyliners.cabin;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinLightsBlock;
import dev.skyliners.block.PlugDoorBlock;
import dev.skyliners.block.PlugDoorBlockEntity;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.entity.Basketball;
import dev.skyliners.entity.PaperPlane;
import dev.skyliners.entity.Trolley;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Decompression {
    private static final Map<BlockEntity, Decompression> AIRLINERS = new WeakHashMap<>();
    private static final double MIN_HEIGHT = 20;
    private static final double MIN_SPEED = 20;
    private static final double KEEP_ON = 0.75;
    private static final double SEARCH_BACK_PER_SCALE = 52;
    private static final double SEARCH_ACROSS_PER_SCALE = 4;
    private static final double SEARCH_BELOW_PER_SCALE = 9;
    private static final double HULL_SIDE_PER_SCALE = 2;
    public static final double REACH_PER_SCALE = 3;
    private static final double PULL = 0.15;
    private static final double FLING_RANGE = 1.5;
    private static final double FLING = 0.5;
    private static final float WIND_VOLUME = 3;
    private static final int WIND_TICKS = 200;
    private static final int SHUT_AFTER = 10 * SharedConstants.TICKS_PER_SECOND;
    private static final int ALARM_TICKS = 2 * SharedConstants.TICKS_PER_SECOND;
    private static final float ALARM_VOLUME = 1;
    private static final float BANG_VOLUME = 2;
    private static final float BANG_PITCH = 0.5F;
    private static final int PUFFS = 4;
    private static final double PUFF_INSIDE = 2;
    private static final double PUFF_SPEED = 0.4;
    private static final double PUFF_MARGIN = 0.1;
    private static final int LEAF_ROWS = 2;

    private final List<BlockPos> doors = new ArrayList<>();
    private int searched;
    private boolean blowing;
    private final Map<BlockPos, Long> wind = new HashMap<>();
    private final Map<BlockPos, Long> shutAt = new HashMap<>();
    private long alarmUntil;
    @Nullable
    private Boolean red;

    public static void tick(ServerLevel level, BlockEntity autopilot, Direction nose, SableFlight.State flight, double height) {
        AIRLINERS.computeIfAbsent(autopilot, ignored -> new Decompression()).blow(level, autopilot, nose, flight, height);
    }

    public static void stop(BlockEntity autopilot) {
        AIRLINERS.computeIfAbsent(autopilot, ignored -> new Decompression()).calm(autopilot);
    }

    private void blow(ServerLevel level, BlockEntity autopilot, Direction nose, SableFlight.State flight, double height) {
        if (!SkylinersConfig.DECOMPRESSION.get()) {
            calm(autopilot);
            return;
        }
        search(level, autopilot.getBlockPos(), nose);
        double share = blowing ? KEEP_ON : 1;
        boolean flying = height >= MIN_HEIGHT * share && flight.airspeed() >= MIN_SPEED * share;
        List<Doorway> open = flying ? openDoorways(level) : List.of();
        if (open.isEmpty()) {
            calm(autopilot);
            return;
        }
        if (!blowing) {
            blowing = true;
            lights(level, autopilot, true);
            Component warning = Component.translatable("message.skyliners.decompression").withStyle(ChatFormatting.RED);
            for (ServerPlayer player : Aboard.players(autopilot)) {
                player.displayClientMessage(warning, false);
            }
        }
        alarm(level, autopilot);
        List<BlockPos> feet = open.stream().map(Doorway::foot).toList();
        wind.keySet().retainAll(feet);
        shutAt.keySet().retainAll(feet);
        shutInTime(level, feet);
        double reach = REACH_PER_SCALE * SkylinersConfig.SCALE.get();
        AABB around = null;
        for (Doorway doorway : open) {
            roar(level, doorway);
            AABB near = new AABB(doorway.world(), doorway.world()).inflate(reach);
            around = around == null ? near : around.minmax(near);
        }
        for (Entity entity : level.getEntities((Entity) null, around, Decompression::loose)) {
            Vec3 centre = SableFlight.toWorld(level, entity.getBoundingBox().getCenter());
            pull(level, entity, centre, nearest(open, centre), flight.up(), reach);
        }
    }

    private void search(ServerLevel level, BlockPos autopilot, Direction nose) {
        double scale = SkylinersConfig.SCALE.get();
        if (searched > SEARCH_BACK_PER_SCALE * scale) {
            return;
        }
        BlockPos slice = autopilot.relative(nose.getOpposite(), searched++);
        int across = (int) Math.ceil(SEARCH_ACROSS_PER_SCALE * scale);
        int below = (int) Math.ceil(SEARCH_BELOW_PER_SCALE * scale);
        for (int side = -across; side <= across; side++) {
            if (Math.abs(side) < HULL_SIDE_PER_SCALE * scale) {
                continue;
            }
            BlockPos column = slice.relative(nose.getClockWise(), side);
            if (!level.isLoaded(column)) {
                continue;
            }
            for (int down = 0; down <= below; down++) {
                BlockPos at = column.below(down);
                BlockState state = level.getBlockState(at);
                boolean leaf = state.is(SkylinersRegistry.AIRLINER_DOOR.get()) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER;
                if (PlugDoorBlock.isController(state) || leaf) {
                    doors.add(at);
                }
            }
        }
    }

    private void shutInTime(ServerLevel level, List<BlockPos> feet) {
        long now = level.getGameTime();
        for (BlockPos foot : feet) {
            if (now >= shutAt.computeIfAbsent(foot, ignored -> now + SHUT_AFTER)) {
                PlugDoorBlockEntity door = PlugDoorBlockEntity.of(level, foot);
                if (door != null) {
                    door.set(false);
                }
                shutAt.remove(foot);
            }
        }
    }

    private List<Doorway> openDoorways(ServerLevel level) {
        List<Doorway> open = new ArrayList<>();
        for (BlockPos foot : doors) {
            BlockState door = level.getBlockState(foot);
            if (PlugDoorBlock.isController(door) && door.getValue(PlugDoorBlock.OPEN)) {
                open.add(Doorway.of(level, foot, door.getValue(PlugDoorBlock.FACING), PlugDoorBlock.right(door), PlugDoorBlock.COLUMNS,
                    PlugDoorBlock.rows(level, foot)));
            } else if (door.is(SkylinersRegistry.AIRLINER_DOOR.get()) && door.getValue(DoorBlock.OPEN)) {
                Direction out = door.getValue(DoorBlock.FACING).getOpposite();
                open.add(Doorway.of(level, foot, out, out.getCounterClockWise(), 1, LEAF_ROWS));
            }
        }
        return open;
    }

    private void roar(ServerLevel level, Doorway doorway) {
        Vec3 middle = doorway.middle();
        long now = level.getGameTime();
        Long until = wind.get(doorway.foot());
        if (until == null) {
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.WIND_CHARGE_BURST, SoundSource.AMBIENT, BANG_VOLUME, BANG_PITCH);
        }
        if (until == null || now >= until) {
            level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, WIND_VOLUME, 1.0F);
            wind.put(doorway.foot(), now + WIND_TICKS);
        }
        RandomSource random = level.getRandom();
        Vec3 out = Vec3.atLowerCornerOf(doorway.out().getNormal());
        Vec3 across = Vec3.atLowerCornerOf(doorway.across().getNormal());
        Vec3 sill = middle.subtract(0, 1, 0);
        for (int i = 0; i < PUFFS; i++) {
            Vec3 at = sill.add(out.scale(-random.nextDouble() * PUFF_INSIDE))
                .add(across.scale((random.nextDouble() - 0.5) * doorway.width()))
                .add(0, PUFF_MARGIN + random.nextDouble() * (doorway.rows() - 2 * PUFF_MARGIN), 0);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, out.x, out.y, out.z, PUFF_SPEED);
        }
    }

    private void calm(BlockEntity autopilot) {
        if (autopilot.getLevel() instanceof ServerLevel level) {
            lights(level, autopilot, false);
        }
        if (!blowing) {
            return;
        }
        blowing = false;
        wind.clear();
        shutAt.clear();
        alarmUntil = 0;
        ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(SoundEvents.ELYTRA_FLYING.getLocation(), SoundSource.AMBIENT);
        ClientboundStopSoundPacket silence = new ClientboundStopSoundPacket(SkylinersRegistry.DOOR_ALARM.getId(), SoundSource.BLOCKS);
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.connection.send(stop);
            player.connection.send(silence);
        }
    }

    private void lights(ServerLevel level, BlockEntity autopilot, boolean on) {
        if (!Boolean.valueOf(on).equals(red)) {
            red = on;
            CabinLightsBlock.alarm(level, autopilot, on);
        }
    }

    private void alarm(ServerLevel level, BlockEntity autopilot) {
        long now = level.getGameTime();
        if (now < alarmUntil) {
            return;
        }
        alarmUntil = now + ALARM_TICKS;
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : Aboard.players(autopilot)) {
            player.connection.send(new ClientboundSoundEntityPacket(SkylinersRegistry.DOOR_ALARM, SoundSource.BLOCKS, player, ALARM_VOLUME, 1.0F, seed));
        }
    }

    private static boolean loose(Entity entity) {
        boolean takes = entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof Basketball || entity instanceof Trolley
            || entity instanceof PaperPlane;
        return takes && !entity.isPassenger() && !entity.isSpectator() && !(entity instanceof Player player && player.getAbilities().flying);
    }

    private static Doorway nearest(List<Doorway> open, Vec3 centre) {
        return open.stream().min(Comparator.comparingDouble(doorway -> doorway.world().distanceToSqr(centre))).orElseThrow();
    }

    private static void pull(ServerLevel level, Entity entity, Vec3 centre, Doorway doorway, Vec3 up, double reach) {
        Vec3 offset = centre.subtract(doorway.world());
        double distance = offset.length();
        double depth = offset.dot(doorway.outward());
        if (distance >= reach) {
            return;
        }
        if (depth > 0) {
            if (distance < FLING_RANGE) {
                fling(level, entity, doorway, depth);
            }
            return;
        }
        if (depth < -0.5 && !clearWay(level, entity, centre, doorway)) {
            return;
        }
        Vec3 push = offset.scale(-PULL * (1 - distance / reach) / Math.max(distance, 1e-3));
        if (distance < FLING_RANGE) {
            push = push.add(doorway.outward().scale(FLING));
        }
        push = push.subtract(up.scale(push.dot(up)));
        push(level, entity, push);
    }

    private static void fling(ServerLevel level, Entity entity, Doorway doorway, double depth) {
        Vec3 out = doorway.outward().scale(FLING);
        if (entity instanceof LivingEntity || depth <= 0.5 + entity.getBbWidth() / 2) {
            push(level, entity, out);
        } else if (SableFlight.sendOut(entity)) {
            push(level, entity, out);
        } else {
            entity.setDeltaMovement(doorway.velocity().add(out));
            entity.hurtMarked = true;
        }
    }

    private static void push(ServerLevel level, Entity entity, Vec3 push) {
        if (entity instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new DecompressionPush(push));
            return;
        }
        entity.push(SableFlight.turnToPlot(level, entity.blockPosition(), push));
        entity.hurtMarked = true;
    }

    private static boolean clearWay(ServerLevel level, Entity entity, Vec3 from, Doorway doorway) {
        Vec3 inside = doorway.middle().subtract(Vec3.atLowerCornerOf(doorway.out().getNormal()).scale(0.5));
        Vec3 start = SableFlight.toPlot(level, doorway.foot(), from, false);
        BlockHitResult hit = level.clip(new ClipContext(start, inside, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        BlockState hitState = level.getBlockState(hit.getBlockPos());
        return hit.getType() == HitResult.Type.MISS || PlugDoorBlock.isDoor(hitState) || hitState.is(SkylinersRegistry.AIRLINER_DOOR.get());
    }

    private record Doorway(BlockPos foot, Direction out, Direction across, int width, int rows, Vec3 middle, Vec3 world, Vec3 outward,
                           Vec3 velocity) {
        static Doorway of(ServerLevel level, BlockPos foot, Direction out, Direction across, int width, int rows) {
            Vec3 middle = Vec3.atCenterOf(foot).add(0, 0.5, 0).add(Vec3.atLowerCornerOf(across.getNormal()).scale((width - 1) / 2.0));
            Vec3 world = SableFlight.toWorld(level, middle);
            Vec3 outward = SableFlight.toWorld(level, middle.add(Vec3.atLowerCornerOf(out.getNormal()))).subtract(world);
            Vec3 velocity = SableFlight.velocity(level, middle).scale(1.0 / SharedConstants.TICKS_PER_SECOND);
            return new Doorway(foot, out, across, width, rows, middle, world, outward, velocity);
        }
    }
}
