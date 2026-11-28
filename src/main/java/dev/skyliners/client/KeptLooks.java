package dev.skyliners.client;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BulkheadSignBlock;
import dev.skyliners.block.GirderDecorBlock;
import dev.skyliners.block.HabitatFloorBlock;
import dev.skyliners.block.LabInstrumentBlock;
import dev.skyliners.block.LabPartitionBlock;
import dev.skyliners.block.NeonSignBlock;
import dev.skyliners.block.OverheadWcSignBlock;
import dev.skyliners.block.PalletRackBlock;
import dev.skyliners.block.PlanterBlock;
import dev.skyliners.block.ShelfUnitBlock;
import java.util.List;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

public final class KeptLooks {
    private KeptLooks() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(KeptLooks::onClientSetup);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(KeptLooks::registerLooks);
    }

    private static void registerLooks() {
        look(SkylinersRegistry.NEON_SIGN_ITEM.get(), NeonSignBlock.DESIGN);
        look(SkylinersRegistry.PLANTER_ITEM.get(), PlanterBlock.PLANT);
        look(SkylinersRegistry.GIRDER_DECOR_ITEM.get(), GirderDecorBlock.KIND);
        look(SkylinersRegistry.GIRDER_DECOR_ITEM.get(), GirderDecorBlock.PART);
        look(SkylinersRegistry.BULKHEAD_SIGN_ITEM.get(), BulkheadSignBlock.PICTURE);
        look(SkylinersRegistry.OVERHEAD_WC_SIGN_ITEM.get(), OverheadWcSignBlock.ARROW);
        look(SkylinersRegistry.SHELF_UNIT_ITEM.get(), ShelfUnitBlock.KIND);
        look(SkylinersRegistry.PALLET_RACK_ITEM.get(), PalletRackBlock.LOAD);
        look(SkylinersRegistry.LAB_INSTRUMENT_ITEM.get(), LabInstrumentBlock.KIND);
        look(SkylinersRegistry.LAB_PARTITION_ITEM.get(), LabPartitionBlock.ROW);
        look(SkylinersRegistry.HABITAT_FLOOR_ITEM.get(), HabitatFloorBlock.KIND);
    }

    private static <T extends Comparable<T>> void look(BlockItem item, Property<T> property) {
        List<T> values = List.copyOf(property.getPossibleValues());
        T plain = item.getBlock().defaultBlockState().getValue(property);
        ResourceLocation name = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, property.getName());
        ItemProperties.register(item, name, (stack, level, entity, seed) -> share(stack, property, values, plain));
    }

    private static <T extends Comparable<T>> float share(ItemStack stack, Property<T> property, List<T> values, T plain) {
        T kept = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(property);
        return (values.indexOf(kept == null ? plain : kept) + 0.5F) / values.size();
    }
}
