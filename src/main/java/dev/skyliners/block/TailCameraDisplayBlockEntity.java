package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.CameraSpot;
import dev.skyliners.airframe.OutsideCamera;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

public class TailCameraDisplayBlockEntity extends BlockEntity implements CameraScreen {
    private CameraSpot camera = OutsideCamera.TAIL;

    public TailCameraDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.TAIL_CAMERA_DISPLAY_ENTITY.get(), pos, state);
    }

    @Override
    public CameraSpot camera() {
        return camera;
    }

    @Override
    public Vec3 faceMiddle() {
        BlockState state = getBlockState();
        Direction facing = state.getValue(TailCameraDisplayBlock.FACING);
        BlockPos last = worldPosition.relative(TailCameraDisplayBlock.right(facing), TailCameraDisplayBlock.columns(state) - 1)
            .above(TailCameraDisplayBlock.rows(state) - 1);
        return Vec3.atCenterOf(worldPosition).add(Vec3.atCenterOf(last)).scale(0.5);
    }

    @Override
    public Vec3 faceOut() {
        Vec3 out = Vec3.atLowerCornerOf(getBlockState().getValue(TailCameraDisplayBlock.FACING).getNormal());
        return getBlockState().getValue(TailCameraDisplayBlock.TILTED) ? out.add(0, -1, 0).normalize() : out;
    }

    @Override
    public double faceReach() {
        int columns = TailCameraDisplayBlock.columns(getBlockState());
        int rows = TailCameraDisplayBlock.rows(getBlockState());
        return Math.sqrt(columns * columns + rows * rows + 1) / 2;
    }

    public void look(CameraSpot camera) {
        if (camera == this.camera) {
            return;
        }
        this.camera = camera;
        setChanged();
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Camera", camera.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        camera = CameraSpot.named(tag.getString("Camera"), OutsideCamera.TAIL);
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
