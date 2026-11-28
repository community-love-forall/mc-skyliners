package dev.skyliners.cabin;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.block.CabinSeatBlock;
import dev.skyliners.block.PilotSeatBlock;
import dev.skyliners.compat.SableFlight;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class Passengers {
    private static final int CHECK_TICKS = 10;
    private static final int SEEK_ACROSS = 24;
    private static final int SEEK_UP_DOWN = 6;
    private static final int SEARCH_TICKS = 4 * CHECK_TICKS;
    private static final double SIT_REACH = 2.0;
    private static final float WALK_SPEED = 0.6F;
    private static final int GIVE_UP_TICKS = 3 * 60 * 20;
    private static final double BLOCKS_PER_EMERALD = 200;
    private static final int MOST_EMERALDS = 32;
    private static final double STILL = 0.5;
    private static final int STILL_LOOKS = 6;

    private static final Map<Villager, Sought> SOUGHT = new WeakHashMap<>();

    private Passengers() {
    }

    private record Sought(@Nullable BlockPos seat) {
    }

    public record Trip(Vec3 origin, Optional<UUID> agent, int unseated, int still) {
        public static final Codec<Trip> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Vec3.CODEC.fieldOf("origin").forGetter(Trip::origin),
            UUIDUtil.CODEC.optionalFieldOf("agent").forGetter(Trip::agent),
            Codec.INT.optionalFieldOf("unseated", 0).forGetter(Trip::unseated),
            Codec.INT.optionalFieldOf("still", 0).forGetter(Trip::still)
        ).apply(instance, Trip::new));

        public static Trip boarding(Vec3 origin, @Nullable UUID agent) {
            return new Trip(origin, Optional.ofNullable(agent), 0, 0);
        }
    }

    public static boolean allowed() {
        return SkylinersConfig.VILLAGER_PASSENGERS.get();
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack pass = event.getItemStack();
        if (!pass.is(SkylinersRegistry.BOARDING_PASS.get()) || !(event.getTarget() instanceof Villager villager)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player player = event.getEntity();
        if (!allowed()) {
            player.displayClientMessage(Component.translatable("message.skyliners.passengers.off"), true);
            return;
        }
        if (villager.hasData(SkylinersRegistry.TRIP)) {
            player.displayClientMessage(Component.translatable("message.skyliners.boarding_pass.already", villager.getDisplayName()), true);
            return;
        }
        Vec3 here = SableFlight.toWorld(level, villager.position());
        villager.setData(SkylinersRegistry.TRIP, Trip.boarding(here, player.getUUID()));
        pass.consume(1, player);
        player.displayClientMessage(Component.translatable("message.skyliners.boarding_pass.boarding", villager.getDisplayName()), true);
        cheer(level, here, SoundEvents.VILLAGER_YES);
    }

    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager) || !(villager.level() instanceof ServerLevel level)
            || !due(level, villager, CHECK_TICKS) || !allowed()) {
            return;
        }
        Trip trip = villager.getExistingDataOrNull(SkylinersRegistry.TRIP);
        if (trip == null) {
            return;
        }
        Trip next = villager.getVehicle() instanceof SeatEntity seat ? seated(level, villager, seat, trip) : seek(level, villager, trip);
        if (next == null) {
            villager.removeData(SkylinersRegistry.TRIP);
        } else {
            villager.setData(SkylinersRegistry.TRIP, next);
        }
    }

    @Nullable
    private static Trip seek(ServerLevel level, Villager villager, Trip trip) {
        Vec3 here = SableFlight.toWorld(level, villager.position());
        if (trip.unseated() >= GIVE_UP_TICKS) {
            SOUGHT.remove(villager);
            villager.spawnAtLocation(new ItemStack(SkylinersRegistry.BOARDING_PASS.get()));
            cheer(level, here, SoundEvents.VILLAGER_NO);
            return null;
        }
        BlockPos seat = seat(level, villager);
        if (seat != null) {
            Vec3 seatInWorld = SableFlight.toWorld(level, Vec3.atBottomCenterOf(seat));
            if (seatInWorld.distanceTo(here) <= SIT_REACH) {
                SOUGHT.remove(villager);
                SeatBlock.sitDown(level, seat, villager);
                return new Trip(trip.origin(), trip.agent(), 0, 0);
            }
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(seatInWorld, WALK_SPEED, 1));
        }
        return new Trip(trip.origin(), trip.agent(), trip.unseated() + CHECK_TICKS, 0);
    }

    @Nullable
    private static BlockPos seat(ServerLevel level, Villager villager) {
        Sought sought = SOUGHT.get(villager);
        if (sought != null && !due(level, villager, SEARCH_TICKS)) {
            return sought.seat() != null && freeSeat(level, sought.seat()) ? sought.seat() : null;
        }
        BlockPos seat = SableFlight.nearest(villager, SEEK_ACROSS, SEEK_UP_DOWN, Passengers::seatToSitIn, at -> freeSeat(level, at));
        SOUGHT.put(villager, new Sought(seat));
        return seat;
    }

    private static boolean due(ServerLevel level, Villager villager, int every) {
        return Math.floorMod(level.getGameTime() + villager.getId(), every) == 0;
    }

    @Nullable
    private static Trip seated(ServerLevel level, Villager villager, SeatEntity seat, Trip trip) {
        Vec3 here = SableFlight.toWorld(level, seat.position());
        boolean still = SableFlight.velocity(level, seat.position()).length() < STILL && !Seatbelts.areOn(villager);
        int stillFor = still ? trip.still() + 1 : 0;
        double flown = Math.hypot(here.x - trip.origin().x, here.z - trip.origin().z);
        if (flown < BLOCKS_PER_EMERALD || stillFor < STILL_LOOKS) {
            return new Trip(trip.origin(), trip.agent(), 0, stillFor);
        }
        villager.stopRiding();
        int emeralds = (int) Math.min(MOST_EMERALDS, flown / BLOCKS_PER_EMERALD);
        ItemStack fare = new ItemStack(Items.EMERALD, emeralds);
        Player agent = trip.agent().map(level::getPlayerByUUID).orElse(null);
        if (agent == null) {
            villager.spawnAtLocation(fare);
        } else {
            agent.getInventory().placeItemBackInInventory(fare);
            agent.displayClientMessage(Component.translatable("message.skyliners.passengers.fare", villager.getDisplayName(), emeralds, (int) flown), false);
            if (agent instanceof ServerPlayer collector) {
                FirstFlight.FREQUENT_FLYER.award(collector);
            }
        }
        cheer(level, here, SoundEvents.VILLAGER_CELEBRATE);
        return null;
    }

    private static boolean freeSeat(Level level, BlockPos at) {
        return seatToSitIn(level.getBlockState(at)) && Aboard.insideHull(level, at.above()) && !SeatBlock.isSeatOccupied(level, at);
    }

    private static boolean seatToSitIn(BlockState state) {
        Block seat = state.getBlock();
        return seat instanceof SeatBlock && !(seat instanceof PilotSeatBlock) && !CabinSeatBlock.isBack(state);
    }

    private static void cheer(ServerLevel level, Vec3 at, SoundEvent sound) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1.8, at.z, 6, 0.3, 0.3, 0.3, 0.0);
    }
}
