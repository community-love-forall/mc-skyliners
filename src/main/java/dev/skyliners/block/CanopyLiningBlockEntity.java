package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CanopyLiningBlockEntity extends BlockEntity {
    private static final double NONE = 0;
    public static final double NO_RING = -1;
    private static final double FIRST_SKIN = 0.6;

    private Vec3 base = Vec3.ZERO;
    private double length = NONE;
    private double baseRadius;
    private double tipRadius;
    private double ringAlong = NO_RING;
    private int ribs;
    private double skin = FIRST_SKIN;
    private boolean rounded;
    @Nullable
    private BlockPos glass;

    public CanopyLiningBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.CANOPY_LINING_ENTITY.get(), pos, state);
    }

    public record Cone(Vec3 base, double length, double baseRadius, double tipRadius, double ringAlong, int ribs, double skin,
                       boolean rounded) {
        Cone turned(Rotation turn) {
            Vec3 turned = switch (turn) {
                case NONE -> base;
                case CLOCKWISE_90 -> new Vec3(-base.z, base.y, base.x);
                case CLOCKWISE_180 -> new Vec3(-base.x, base.y, -base.z);
                case COUNTERCLOCKWISE_90 -> new Vec3(base.z, base.y, -base.x);
            };
            return new Cone(turned, length, baseRadius, tipRadius, ringAlong, ribs, skin, rounded);
        }

        public boolean ringed() {
            return ringAlong > 0 && ringAlong < 1;
        }
    }

    public void shape(Cone cone, @Nullable BlockPos glass, Rotation rotation) {
        keep(cone.turned(rotation));
        this.glass = glass == null ? null : glass.rotate(rotation);
        setChanged();
    }

    private void keep(Cone cone) {
        base = cone.base();
        length = cone.length();
        baseRadius = cone.baseRadius();
        tipRadius = cone.tipRadius();
        ringAlong = cone.ringAlong();
        ribs = cone.ribs();
        skin = cone.skin();
        rounded = cone.rounded();
    }

    @Nullable
    public Cone cone() {
        return length <= NONE ? null : new Cone(base, length, baseRadius, tipRadius, ringAlong, ribs, skin, rounded);
    }

    public Direction nose() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.NORTH;
    }

    public int darkness() {
        if (level == null || glass == null) {
            return 0;
        }
        BlockState pane = level.getBlockState(worldPosition.offset(glass));
        return pane.hasProperty(OvalWindowPieceBlock.DIM) ? pane.getValue(OvalWindowPieceBlock.DIM) : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShape(tag);
    }

    private void saveShape(CompoundTag tag) {
        tag.putDouble("BaseX", base.x);
        tag.putDouble("BaseY", base.y);
        tag.putDouble("BaseZ", base.z);
        tag.putDouble("Length", length);
        tag.putDouble("BaseRadius", baseRadius);
        tag.putDouble("TipRadius", tipRadius);
        tag.putDouble("RingAlong", ringAlong);
        tag.putInt("Ribs", ribs);
        tag.putDouble("Skin", skin);
        tag.putBoolean("Rounded", rounded);
        if (glass != null) {
            tag.putLong("Glass", glass.asLong());
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        Rotation turn = Turning.since(tag, getBlockState());
        double savedSkin = tag.contains("Skin") ? tag.getDouble("Skin") : FIRST_SKIN;
        keep(new Cone(new Vec3(tag.getDouble("BaseX"), tag.getDouble("BaseY"), tag.getDouble("BaseZ")), tag.getDouble("Length"),
            tag.getDouble("BaseRadius"), tag.getDouble("TipRadius"), tag.getDouble("RingAlong"), tag.getInt("Ribs"), savedSkin,
            tag.getBoolean("Rounded")).turned(turn));
        glass = tag.contains("Glass") ? Turning.turn(BlockPos.of(tag.getLong("Glass")), turn) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShape(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
