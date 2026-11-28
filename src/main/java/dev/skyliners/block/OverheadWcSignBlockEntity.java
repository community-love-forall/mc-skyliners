package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class OverheadWcSignBlockEntity extends BlockEntity {
    private static final int LOOK_TICKS = 10;
    private static final int LINK_ACROSS = 16;
    private static final int LINK_UP_DOWN = 8;

    private List<BlockPos> wcs = List.of();

    public OverheadWcSignBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.OVERHEAD_WC_SIGN_ENTITY.get(), pos, state);
    }

    public void configure(List<BlockPos> wcs) {
        this.wcs = List.copyOf(wcs);
        setChanged();
    }

    boolean linked() {
        return !wcs.isEmpty();
    }

    void link() {
        if (level == null) {
            return;
        }
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(worldPosition.offset(-LINK_ACROSS, -LINK_UP_DOWN, -LINK_ACROSS),
            worldPosition.offset(LINK_ACROSS, LINK_UP_DOWN, LINK_ACROSS))) {
            if (level.getBlockState(at).getBlock() instanceof WcSignBlock) {
                found.add(at.subtract(worldPosition));
            }
        }
        configure(found);
    }

    void tick() {
        if (!(level instanceof ServerLevel server) || Math.floorMod(server.getGameTime() + worldPosition.hashCode(), LOOK_TICKS) != 0) {
            return;
        }
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof OverheadWcSignBlock)) {
            return;
        }
        boolean shown = false;
        boolean free = false;
        for (BlockPos offset : wcs) {
            BlockPos at = worldPosition.offset(offset);
            BlockState wc = server.isLoaded(at) ? server.getBlockState(at) : null;
            if (wc == null || !(wc.getBlock() instanceof WcSignBlock)) {
                continue;
            }
            shown = true;
            free |= !wc.getValue(WcSignBlock.OCCUPIED);
        }
        boolean occupied = shown && !free;
        if (occupied != state.getValue(OverheadWcSignBlock.OCCUPIED)) {
            server.setBlock(worldPosition, state.setValue(OverheadWcSignBlock.OCCUPIED, occupied), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Wcs", Relays.write(wcs));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        wcs = Relays.read(tag.getList("Wcs", Tag.TAG_INT_ARRAY));
    }
}
