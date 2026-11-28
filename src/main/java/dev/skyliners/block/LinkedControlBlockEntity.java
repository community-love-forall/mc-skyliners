package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class LinkedControlBlockEntity extends BlockEntity implements Control {
    public interface Driver {
        int signal(BlockState state, String group);
    }

    private Map<String, List<BlockPos>> groups = Map.of();
    private boolean linksChecked;

    public LinkedControlBlockEntity(BlockPos pos, BlockState state) {
        this(SkylinersRegistry.LINKED_CONTROL_ENTITY.get(), pos, state);
    }

    protected LinkedControlBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void configure(Map<String, List<BlockPos>> groups) {
        this.groups = Map.copyOf(groups);
        linksChecked = true;
        setChanged();
        resync();
    }

    @Override
    public void resync() {
        if (level == null || !(getBlockState().getBlock() instanceof Driver driver)) {
            return;
        }
        mendLinks();
        groups.forEach((group, offsets) -> Relays.drive(level, worldPosition, offsets, driver.signal(getBlockState(), group)));
    }

    private void mendLinks() {
        if (!linksChecked && level != null) {
            linksChecked = true;
            List<BlockPos> links = links().stream().filter(link -> !RetractableLegBlockEntity.stows(level, worldPosition.offset(link))).toList();
            Turning.mend(level, worldPosition, links, this::leadsTo, this::turnLinks);
        }
    }

    public boolean wired() {
        return !links().isEmpty();
    }

    protected List<BlockPos> links() {
        return groups.values().stream().flatMap(List::stream).toList();
    }

    protected boolean leadsTo(BlockState state) {
        return Relays.isLink(state);
    }

    protected void turnLinks(Rotation turn) {
        Map<String, List<BlockPos>> turned = new HashMap<>();
        groups.forEach((group, offsets) -> turned.put(group, Turning.turn(offsets, turn)));
        groups = Map.copyOf(turned);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag saved = new CompoundTag();
        groups.forEach((group, offsets) -> saved.put(group, Relays.write(offsets)));
        tag.put("Groups", saved);
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        CompoundTag saved = tag.getCompound("Groups");
        Rotation turn = Turning.since(tag, getBlockState());
        Map<String, List<BlockPos>> loaded = new HashMap<>();
        for (String group : saved.getAllKeys()) {
            loaded.put(group, Turning.turn(Relays.read(saved.getList(group, Tag.TAG_INT_ARRAY)), turn));
        }
        groups = Map.copyOf(loaded);
    }
}
