package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class PropellerBlockEntity extends BlockEntity {
    private static final float SPIN_UP = 0.01F;
    private static final float RUN_DOWN = 0.005F;
    private static final float FULL_SPEED = 0.45F;
    private static final float FULL_TURN = (float) (2 * Math.PI);
    public static final float FULL_REACH = 6;

    private static final Loaded<PropellerBlockEntity> LOADED = new Loaded<>(PropellerBlockEntity.class, true);

    private float reach = FULL_REACH;
    private float spin;
    private float angle;
    private float lastAngle;

    public PropellerBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.PROPELLER_ENTITY.get(), pos, state);
    }

    public static Consumer<PropellerBlockEntity> clientTicker = propeller -> { };

    void clientTick() {
        clientTicker.accept(this);
        float wanted = getBlockState().getValue(ThrustRelayBlock.POWER) / 15F;
        spin = wanted > spin ? Math.min(wanted, spin + SPIN_UP) : Math.max(wanted, spin - RUN_DOWN);
        lastAngle = angle;
        angle += spin * FULL_SPEED;
        if (angle > FULL_TURN) {
            angle -= FULL_TURN;
            lastAngle -= FULL_TURN;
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

    public static List<PropellerBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public float reach() {
        return reach;
    }

    public void reachTo(float blocks) {
        reach = blocks;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public float spin() {
        return spin;
    }

    public float angle(float partialTick) {
        return Mth.lerp(partialTick, lastAngle, angle);
    }

    public AABB renderBox() {
        return new AABB(worldPosition).inflate(reach);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("Reach", reach);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        reach = tag.contains("Reach") ? tag.getFloat("Reach") : FULL_REACH;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Reach", reach);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
