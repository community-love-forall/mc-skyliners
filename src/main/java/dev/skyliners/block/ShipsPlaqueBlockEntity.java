package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ShipsPlaqueBlockEntity extends BlockEntity {
    private static final Loaded<ShipsPlaqueBlockEntity> LOADED = new Loaded<>(ShipsPlaqueBlockEntity.class, true);

    private String name = "";
    private ItemStack crest = ItemStack.EMPTY;
    private boolean christened;
    private String by = "";
    private long when;

    public ShipsPlaqueBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SHIPS_PLAQUE_ENTITY.get(), pos, state);
    }

    public static List<ShipsPlaqueBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public boolean christened() {
        return christened;
    }

    public String name() {
        return name;
    }

    public String by() {
        return by;
    }

    public long when() {
        return when;
    }

    public boolean hasCrest() {
        return !crest.isEmpty();
    }

    public DyeColor crestBase() {
        return crest.getItem() instanceof BannerItem item ? item.getColor() : DyeColor.WHITE;
    }

    public BannerPatternLayers crestPatterns() {
        return crest.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
    }

    public void christen(String name, ItemStack colours, String by) {
        this.name = name;
        crest = colours.copyWithCount(1);
        this.by = by;
        when = level == null ? 0 : level.getGameTime();
        christened = true;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Christened", christened);
        tag.putString("Name", name);
        tag.putString("By", by);
        tag.putLong("When", when);
        if (!crest.isEmpty()) {
            tag.put("Crest", crest.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        christened = tag.getBoolean("Christened");
        name = tag.getString("Name");
        by = tag.getString("By");
        when = tag.getLong("When");
        crest = tag.contains("Crest") ? ItemStack.parseOptional(registries, tag.getCompound("Crest")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
