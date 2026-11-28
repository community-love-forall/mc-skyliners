package dev.skyliners.airframe;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.BunkBlock;
import dev.skyliners.block.CargoCrateBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;

final class FreighterSmugglerDen {
    private static final ResourceKey<LootTable> STASH =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "chests/smuggler_stash"));
    private static final ResourceKey<LootTable> CONTRABAND =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "chests/smuggler_contraband"));
    private static final int WALL_ASTERN = FreighterEngineBays.HOUSING_ALONG + 1;
    private static final int PANEL_IN = 1;
    private static final int TUNNEL_REACH = 24;
    private static final int ROWS = 3;
    private static final int DEN_REACH = 12;
    private static final DyeColor BLANKET = DyeColor.BROWN;

    private final HullLayout layout;
    private final int deck;

    private FreighterSmugglerDen(HullLayout layout, int deck) {
        this.layout = layout;
        this.deck = deck;
    }

    static void build(HullLayout layout, int deck, @Nullable BlockPos jetRelay) {
        if (SkylinersConfig.FREIGHTER_SMUGGLER_HOLD.get() && jetRelay != null) {
            new FreighterSmugglerDen(layout, deck).lay(jetRelay);
        }
    }

    private void lay(BlockPos jetRelay) {
        int wallZ = jetRelay.getZ() + WALL_ASTERN;
        int panelX = jetRelay.getX() - PANEL_IN;
        int inner = tunnelEdge(wallZ);
        int denZ = jetRelay.getZ() - FreighterEngineBays.HOUSING_ALONG - 1;
        if (inner < 0 || inner > panelX || !openInside(panelX, deck + 2, wallZ)) {
            return;
        }
        wall(wallZ);
        panel(panelX, wallZ);
        rivet(panelX + 1, wallZ);
        furnish(tunnelEdge(denZ), denZ);
    }

    private void wall(int z) {
        BlockState plate = SkylinersRegistry.HULL_PLATE_RIVETED.get().defaultBlockState();
        for (int x = 0; x <= TUNNEL_REACH; x++) {
            for (int y = deck + 1; y <= deck + ROWS; y++) {
                piece(x, y, z, plate);
            }
        }
    }

    private void panel(int x, int z) {
        BlockState panel = SkylinersRegistry.SECRET_PANEL.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH)
            .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT);
        layout.set(x, deck + 1, z, panel.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        layout.set(x, deck + 2, z, panel.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    private void rivet(int x, int z) {
        if (layout.stateAt(x, deck + 2, z).is(SkylinersRegistry.HULL_PLATE_RIVETED.get()) && openInside(x, deck + 2, z + 1)) {
            layout.set(x, deck + 2, z + 1, SkylinersRegistry.LOOSE_RIVET.get().defaultBlockState()
                .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.SOUTH));
        }
    }

    private void furnish(int inner, int fromZ) {
        int tip = fromZ;
        while (tip > fromZ - DEN_REACH && openInside(inner, deck + 1, tip - 1)) {
            tip--;
        }
        int outer = inner;
        while (openInside(outer + 1, deck + 1, tip)) {
            outer++;
        }
        cot(outer, tip);
        crate(outer - 1, tip, 2);
        crate(outer - 2, tip, 1);
        chest(outer - 3, tip);
        barrel(outer - 4, tip, CONTRABAND);
        piece(outer - 4, deck + 2, tip, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        barrel(outer - 5, tip, null);
        barrel(outer - 5, tip, null);
        piece(outer, deck + 1, tip + 2, SkylinersRegistry.MAIL_SACK.get().defaultBlockState());
    }

    private void cot(int x, int z) {
        BlockState head = SkylinersRegistry.BUNK.get().defaultBlockState().setValue(BunkBlock.FACING, Direction.WEST)
            .setValue(BunkBlock.COLOR, BLANKET).setValue(BunkBlock.TIER, BunkBlock.Tier.SINGLE).setValue(BunkBlock.LIT, false);
        BlockPos foot = new BlockPos(x, deck + 1, z).relative(BunkBlock.footward(Direction.WEST));
        if (openInside(x, deck + 1, z) && openInside(foot.getX(), foot.getY(), foot.getZ())) {
            layout.set(x, deck + 1, z, head.setValue(BunkBlock.PART, BedPart.HEAD));
            layout.set(foot.getX(), foot.getY(), foot.getZ(), head.setValue(BunkBlock.PART, BedPart.FOOT));
        }
    }

    private void crate(int x, int z, int high) {
        for (int y = deck + 1; y < deck + 1 + high; y++) {
            BlockState crate = SkylinersRegistry.CARGO_CRATE.get().defaultBlockState()
                .setValue(CargoCrateBlock.FACING, y == deck + 1 ? Direction.SOUTH : Direction.EAST);
            piece(x, y, z, besideRelay(x, y, z) ? Blocks.BARREL.defaultBlockState() : crate);
        }
    }

    private void chest(int x, int z) {
        if (piece(x, deck + 1, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH))) {
            fill(new BlockPos(x, deck + 1, z), STASH);
        }
    }

    private void barrel(int x, int z, @Nullable ResourceKey<LootTable> loot) {
        int y = openInside(x, deck + 1, z) ? deck + 1 : deck + 2;
        if (piece(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP)) && loot != null) {
            fill(new BlockPos(x, y, z), loot);
        }
    }

    private void fill(BlockPos at, ResourceKey<LootTable> loot) {
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof RandomizableContainerBlockEntity container) {
                container.setLootTable(loot, 0);
            }
        });
    }

    private boolean piece(int x, int y, int z, BlockState state) {
        if (!openInside(x, y, z)) {
            return false;
        }
        layout.set(x, y, z, state);
        return true;
    }

    private boolean besideRelay(int x, int y, int z) {
        for (Direction side : Direction.values()) {
            if (layout.stateAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ()).is(SkylinersRegistry.THRUST_RELAY.get())) {
                return true;
            }
        }
        return false;
    }

    private int tunnelEdge(int z) {
        for (int x = 0; x <= TUNNEL_REACH; x++) {
            if (openInside(x, deck + 1, z)) {
                return x;
            }
        }
        return -1;
    }

    private boolean openInside(int x, int y, int z) {
        return layout.isOpen(x, y, z) && layout.surface().depth(x, y + 0.5, z) < 0;
    }
}
