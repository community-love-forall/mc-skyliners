package dev.skyliners.radar;

import dev.skyliners.Skyliners;
import dev.skyliners.block.Loaded;
import dev.skyliners.block.TransponderBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Transponders extends SavedData {
    private static final String NAME = Skyliners.MOD_ID + "_transponders";
    private static final int SEND_EVERY = 20;
    private static final double STILL = 1;
    public static final Loaded<TransponderBlockEntity> LOADED = new Loaded<>(TransponderBlockEntity.class);

    private record Ground(MarkerIcon icon, MarkerColour colour) {
    }

    private final Map<BlockPos, Ground> ground = new HashMap<>();

    private static Transponders of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Transponders::new, Transponders::load, null), NAME);
    }

    public static void keep(ServerLevel level, TransponderBlockEntity transponder) {
        Transponders transponders = of(level);
        BlockPos pos = transponder.getBlockPos().immutable();
        if (transponder.airborne()) {
            if (transponders.ground.remove(pos) != null) {
                transponders.setDirty();
            }
            return;
        }
        Ground now = new Ground(transponder.icon(), transponder.colour());
        if (!now.equals(transponders.ground.put(pos, now))) {
            transponders.setDirty();
        }
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Transponders transponders = of(level);
        if (transponders.ground.remove(pos) != null) {
            transponders.setDirty();
        }
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % SEND_EVERY != 0) {
            return;
        }
        List<TransponderBlockEntity> loaded = LOADED.in(level);
        loaded.forEach(transponder -> keep(level, transponder));
        if (level.players().isEmpty()) {
            return;
        }
        RadarContacts contacts = new RadarContacts(contacts(level, loaded), PlayerContact.in(level));
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, contacts);
        }
    }

    private static List<Contact> contacts(ServerLevel level, List<TransponderBlockEntity> loaded) {
        List<Contact> contacts = new ArrayList<>();
        of(level).ground.forEach((pos, shown) -> contacts.add(standing(pos, shown)));
        for (TransponderBlockEntity transponder : loaded) {
            if (transponder.airborne()) {
                contacts.add(aboard(level, transponder));
            }
        }
        return contacts;
    }

    private static Contact standing(BlockPos pos, Ground shown) {
        Vec3 at = Vec3.atCenterOf(pos);
        return new Contact(pos, at.x, at.y, at.z, shown.icon(), shown.colour(), false, Float.NaN, 0);
    }

    private static Contact aboard(ServerLevel level, TransponderBlockEntity transponder) {
        Vec3 plot = Vec3.atCenterOf(transponder.getBlockPos());
        Vec3 at = SableFlight.toWorld(level, plot);
        Vec3 velocity = SableFlight.velocity(level, plot);
        double speed = Math.hypot(velocity.x, velocity.z);
        float heading = speed < STILL ? Float.NaN : (float) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(velocity.x, -velocity.z))), 360L);
        return new Contact(transponder.getBlockPos(), at.x, at.y, at.z, transponder.icon(), transponder.colour(), true, heading, (float) speed);
    }

    private static Transponders load(CompoundTag tag, HolderLookup.Provider registries) {
        Transponders transponders = new Transponders();
        for (Tag each : tag.getList("Ground", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            BlockPos pos = BlockPos.of(entry.getLong("Pos"));
            MarkerIcon icon = MarkerIcon.named(entry.getString("Icon"), MarkerIcon.FLAG);
            transponders.ground.put(pos, new Ground(icon, MarkerColour.named(entry.getString("Colour"), MarkerColour.RED)));
        }
        return transponders;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        ground.forEach((pos, shown) -> list.add(savedGround(pos, shown)));
        tag.put("Ground", list);
        return tag;
    }

    private static CompoundTag savedGround(BlockPos pos, Ground shown) {
        CompoundTag entry = new CompoundTag();
        entry.putLong("Pos", pos.asLong());
        entry.putString("Icon", shown.icon().name());
        entry.putString("Colour", shown.colour().name());
        return entry;
    }
}
