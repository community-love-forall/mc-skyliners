package dev.skyliners.autopilot;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.compat.SableFlight;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;

public final class ParkedShips extends SavedData {
    private static final String NAME = Skyliners.MOD_ID + "_parked_ships";
    private static final double BRING_BACK_PAST = 80;
    private static final double LET_GO_PAST = 200;
    private static final int LOOK_EVERY = 20;
    private static final int KEPT = 60;
    private static final int GIVE_UP = 600;
    private static final TicketType<ChunkPos> LAND_UNDER =
        TicketType.create(Skyliners.MOD_ID + ":parked_ship", Comparator.comparingLong(ChunkPos::toLong), KEPT);

    private final Map<UUID, SableFlight.Footprint> parked = new HashMap<>();
    private final Map<UUID, Long> askedSince = new HashMap<>();

    private static ParkedShips of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ParkedShips::new, ParkedShips::load), NAME);
    }

    static boolean letGo(ServerLevel level, BlockEntity autopilot) {
        if (!SkylinersConfig.LET_PARKED_SHIPS_GO.get()) {
            return false;
        }
        SableFlight.Footprint footprint = SableFlight.footprint(autopilot);
        if (footprint == null || anyoneNear(level, footprint, letGoAt())) {
            return false;
        }
        of(level).note(footprint);
        SableFlight.keepLoaded(autopilot, false);
        return true;
    }

    static boolean nobodyNear(ServerLevel level, BlockEntity autopilot) {
        SableFlight.Footprint footprint = SableFlight.footprint(autopilot);
        return footprint != null && !anyoneNear(level, footprint, letGoAt());
    }

    private static double bringBackAt() {
        return SableFlight.bodiesShownWithin() + BRING_BACK_PAST;
    }

    private static double letGoAt() {
        return bringBackAt() + LET_GO_PAST;
    }

    static void back(ServerLevel level, BlockEntity autopilot) {
        SableFlight.Footprint footprint = SableFlight.footprint(autopilot);
        if (footprint != null) {
            of(level).forget(footprint.ship());
        }
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % LOOK_EVERY != 0) {
            return;
        }
        ParkedShips ships = of(level);
        ships.parked.values().forEach(footprint -> ships.look(level, footprint));
    }

    private void look(ServerLevel level, SableFlight.Footprint footprint) {
        if (!anyoneNear(level, footprint, bringBackAt())) {
            askedSince.remove(footprint.ship());
            return;
        }
        long now = level.getGameTime();
        if (now - askedSince.computeIfAbsent(footprint.ship(), ship -> now) <= GIVE_UP) {
            loadLandUnder(level, footprint);
        }
    }

    private static void loadLandUnder(ServerLevel level, SableFlight.Footprint footprint) {
        for (int x = footprint.minChunkX(); x <= footprint.maxChunkX(); x++) {
            for (int z = footprint.minChunkZ(); z <= footprint.maxChunkZ(); z++) {
                ChunkPos chunk = new ChunkPos(x, z);
                level.getChunkSource().addRegionTicket(LAND_UNDER, chunk, 1, chunk);
            }
        }
    }

    private static boolean anyoneNear(ServerLevel level, SableFlight.Footprint footprint, double reach) {
        return level.players().stream().anyMatch(player -> footprint.distanceTo(player.getX(), player.getZ()) <= reach);
    }

    private void note(SableFlight.Footprint footprint) {
        if (!footprint.equals(parked.put(footprint.ship(), footprint))) {
            setDirty();
        }
    }

    private void forget(UUID ship) {
        askedSince.remove(ship);
        if (parked.remove(ship) != null) {
            setDirty();
        }
    }

    private static ParkedShips load(CompoundTag tag, HolderLookup.Provider registries) {
        ParkedShips ships = new ParkedShips();
        for (Tag entry : tag.getList("Parked", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            if (saved.hasUUID("Ship")) {
                UUID ship = saved.getUUID("Ship");
                ships.parked.put(ship, new SableFlight.Footprint(ship, saved.getInt("MinX"), saved.getInt("MinZ"), saved.getInt("MaxX"), saved.getInt("MaxZ")));
            }
        }
        return ships;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        parked.values().forEach(footprint -> list.add(saved(footprint)));
        tag.put("Parked", list);
        return tag;
    }

    private static CompoundTag saved(SableFlight.Footprint footprint) {
        CompoundTag entry = new CompoundTag();
        entry.putUUID("Ship", footprint.ship());
        entry.putInt("MinX", footprint.minChunkX());
        entry.putInt("MinZ", footprint.minChunkZ());
        entry.putInt("MaxX", footprint.maxChunkX());
        entry.putInt("MaxZ", footprint.maxChunkZ());
        return entry;
    }
}
