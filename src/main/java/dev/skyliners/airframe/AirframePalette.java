package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public record AirframePalette(
    BlockState hull,
    BlockState livery,
    BlockState floor,
    BlockState cabinWindow,
    BlockState light,
    BlockState intake,
    BlockState gear,
    BlockState tire,
    Optional<BlockState> lift,
    Optional<BlockState> engine,
    Optional<BlockState> assembler,
    Optional<BlockState> wheelMount,
    Optional<Item> tireItem
) {
    static AirframePalette fromConfig() {
        return new AirframePalette(
            SkylinersRegistry.AIRFRAME_PANEL.get().defaultBlockState(),
            SkylinersRegistry.LIVERY_PANEL.get().defaultBlockState(),
            SkylinersRegistry.CABIN_FLOOR.get().defaultBlockState(),
            SkylinersRegistry.CABIN_WINDOW.get().defaultBlockState(),
            SkylinersRegistry.CABIN_LIGHT.get().defaultBlockState(),
            SkylinersRegistry.ENGINE_INTAKE.get().defaultBlockState(),
            SkylinersRegistry.LANDING_GEAR.get().defaultBlockState(),
            SkylinersRegistry.LANDING_GEAR_TIRE.get().defaultBlockState(),
            block(SkylinersConfig.WING_BLOCK.get()),
            block(SkylinersConfig.ENGINE_BLOCK.get()).map(state -> with(state, "facing", "north")),
            block(SkylinersConfig.ASSEMBLER_BLOCK.get()).map(state -> with(with(state, "face", "floor"), "facing", "north")),
            block(SkylinersConfig.WHEEL_MOUNT_BLOCK.get()),
            id(SkylinersConfig.TIRE_ITEM.get()).flatMap(BuiltInRegistries.ITEM::getOptional)
        );
    }

    public record Balloon(Optional<BlockState> burner, String envelope, Optional<BlockState> engine) {
        BlockState envelope(String colour) {
            return block(envelope.replace("{colour}", colour)).orElse(SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState());
        }

        public Set<Block> blocks() {
            Set<Block> blocks = new HashSet<>();
            burner.ifPresent(state -> blocks.add(state.getBlock()));
            engine.ifPresent(state -> blocks.add(state.getBlock()));
            for (DyeColor colour : DyeColor.values()) {
                block(envelope.replace("{colour}", colour.getSerializedName())).ifPresent(state -> blocks.add(state.getBlock()));
            }
            return blocks;
        }
    }

    public static Balloon balloon() {
        return new Balloon(block(SkylinersConfig.BURNER_BLOCK.get()), SkylinersConfig.ENVELOPE_BLOCK.get(), block(SkylinersConfig.ENGINE_BLOCK.get()));
    }

    BlockState lift(Direction normal, BlockState fallback) {
        return lift.map(state -> with(state, "facing", normal.getSerializedName())).orElse(fallback);
    }

    static Optional<BlockState> girder() {
        return block("create:metal_girder");
    }

    boolean isLift(BlockState state) {
        return lift.isPresent() && state.is(lift.get().getBlock());
    }

    private static Optional<BlockState> block(String id) {
        return id(id).flatMap(BuiltInRegistries.BLOCK::getOptional).map(Block::defaultBlockState);
    }

    private static Optional<ResourceLocation> id(String id) {
        return Optional.ofNullable(id.isBlank() ? null : ResourceLocation.tryParse(id));
    }

    public static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : with(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed)).orElse(state);
    }
}
