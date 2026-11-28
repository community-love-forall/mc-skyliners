package dev.skyliners.stickers;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

public enum Sticker {
    PLAINS("#c:is_plains"),
    FLOWERS("#c:is_floral"),
    FOREST("#minecraft:is_forest", "#c:is_forest"),
    TAIGA("#minecraft:is_taiga", "#c:is_taiga"),
    DARK_FOREST("minecraft:dark_forest"),
    CHERRY_GROVE("minecraft:cherry_grove"),
    DESERT("#c:is_desert"),
    SAVANNA("#minecraft:is_savanna", "#c:is_savanna"),
    BADLANDS("#minecraft:is_badlands", "#c:is_badlands"),
    JUNGLE("#minecraft:is_jungle", "#c:is_jungle"),
    BAMBOO("minecraft:bamboo_jungle"),
    SWAMP("#c:is_swamp"),
    SNOWY("#c:is_snowy", "minecraft:frozen_river", "minecraft:frozen_ocean", "minecraft:deep_frozen_ocean"),
    ICE_SPIKES("minecraft:ice_spikes"),
    PEAKS("#c:is_mountain", "#minecraft:is_hill", "#c:is_windswept"),
    SEASIDE("#minecraft:is_ocean", "#minecraft:is_beach", "#minecraft:is_river", "#c:is_stony_shores"),
    MUSHROOM("#c:is_mushroom"),
    SPACE;

    public static final int ROW = 6;
    public static final int ROWS = 3;
    private static final List<Sticker> MATCHED_IN_ORDER = List.of(MUSHROOM, CHERRY_GROVE, ICE_SPIKES, BAMBOO, FLOWERS, DARK_FOREST, BADLANDS,
        DESERT, SAVANNA, JUNGLE, SWAMP, PEAKS, SNOWY, SEASIDE, TAIGA, FOREST, PLAINS);

    private final List<ResourceKey<Biome>> biomes;
    private final List<TagKey<Biome>> tags;

    Sticker(String... names) {
        biomes = Arrays.stream(names).filter(name -> !name.startsWith("#"))
            .map(name -> ResourceKey.create(Registries.BIOME, ResourceLocation.parse(name))).toList();
        tags = Arrays.stream(names).filter(name -> name.startsWith("#"))
            .map(name -> TagKey.create(Registries.BIOME, ResourceLocation.parse(name.substring(1)))).toList();
    }

    @Nullable
    public static Sticker of(Holder<Biome> biome) {
        for (Sticker sticker : MATCHED_IN_ORDER) {
            if (sticker.matches(biome)) {
                return sticker;
            }
        }
        return null;
    }

    private boolean matches(Holder<Biome> biome) {
        return biomes.stream().anyMatch(biome::is) || tags.stream().anyMatch(biome::is);
    }

    public int row() {
        return ordinal() / ROW;
    }

    public int column() {
        return ordinal() % ROW;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static Sticker byKey(String key) {
        for (Sticker sticker : values()) {
            if (sticker.key().equals(key)) {
                return sticker;
            }
        }
        return null;
    }
}
