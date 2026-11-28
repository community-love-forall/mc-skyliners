package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.radar.MarkerColour;
import dev.skyliners.radar.MarkerIcon;
import dev.skyliners.radar.Transponders;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class TransponderBlockEntity extends BlockEntity {
    private MarkerIcon icon = MarkerIcon.FLAG;
    private MarkerColour colour = MarkerColour.RED;

    public TransponderBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.TRANSPONDER_ENTITY.get(), pos, state);
    }

    public MarkerIcon icon() {
        return icon;
    }

    public MarkerColour colour() {
        return colour;
    }

    public void show(MarkerIcon icon, MarkerColour colour) {
        this.icon = icon;
        this.colour = colour;
        setChanged();
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            Transponders.keep(server, this);
        }
    }

    public boolean airborne() {
        return level != null && SableFlight.aboard(level, Vec3.atCenterOf(worldPosition));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        Transponders.LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Transponders.LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        Transponders.LOADED.remove(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Icon", icon.name());
        tag.putString("Colour", colour.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        icon = MarkerIcon.named(tag.getString("Icon"), MarkerIcon.FLAG);
        colour = MarkerColour.named(tag.getString("Colour"), MarkerColour.RED);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
