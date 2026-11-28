package dev.skyliners.block;

import dev.skyliners.Skyliners;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

final class DuckHunts extends SavedData {
    private static final String NAME = Skyliners.MOD_ID + "_duck_hunts";

    private final Map<UUID, Map<UUID, Integer>> hunts = new HashMap<>();

    static DuckHunts of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(DuckHunts::new, DuckHunts::load, null), NAME);
    }

    boolean find(UUID hunt, UUID player, int duck) {
        Map<UUID, Integer> finders = hunts.computeIfAbsent(hunt, ignored -> new HashMap<>());
        int before = finders.getOrDefault(player, 0);
        int after = before | bit(duck);
        if (after == before) {
            return false;
        }
        finders.put(player, after);
        setDirty();
        return true;
    }

    int found(UUID hunt, UUID player) {
        return Integer.bitCount(hunts.getOrDefault(hunt, Map.of()).getOrDefault(player, 0));
    }

    List<UUID> finders(UUID hunt, int duck) {
        return hunts.getOrDefault(hunt, Map.of()).entrySet().stream()
            .filter(finder -> (finder.getValue() & bit(duck)) != 0)
            .map(Map.Entry::getKey)
            .toList();
    }

    private static int bit(int duck) {
        return 1 << (duck - 1);
    }

    private static DuckHunts load(CompoundTag tag, HolderLookup.Provider registries) {
        DuckHunts loaded = new DuckHunts();
        for (Tag each : tag.getList("Hunts", Tag.TAG_COMPOUND)) {
            CompoundTag hunt = (CompoundTag) each;
            Map<UUID, Integer> finders = new HashMap<>();
            for (Tag finder : hunt.getList("Finders", Tag.TAG_COMPOUND)) {
                finders.put(((CompoundTag) finder).getUUID("Player"), ((CompoundTag) finder).getInt("Ducks"));
            }
            loaded.hunts.put(hunt.getUUID("Hunt"), finders);
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        hunts.forEach((hunt, finders) -> list.add(savedHunt(hunt, finders)));
        tag.put("Hunts", list);
        return tag;
    }

    private static CompoundTag savedHunt(UUID hunt, Map<UUID, Integer> finders) {
        CompoundTag entry = new CompoundTag();
        entry.putUUID("Hunt", hunt);
        ListTag found = new ListTag();
        finders.forEach((player, ducks) -> found.add(savedFinder(player, ducks)));
        entry.put("Finders", found);
        return entry;
    }

    private static CompoundTag savedFinder(UUID player, int ducks) {
        CompoundTag finder = new CompoundTag();
        finder.putUUID("Player", player);
        finder.putInt("Ducks", ducks);
        return finder;
    }
}
