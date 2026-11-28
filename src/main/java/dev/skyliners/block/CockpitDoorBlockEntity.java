package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class CockpitDoorBlockEntity extends BlockEntity {
    private static final int SWING_TICKS = 20;
    private static final double IN_THE_WAY = 0.4;
    private static final float DOOR_PITCH = 0.9F;
    private static final float BOLT_PITCH = 1.4F;

    private boolean open;
    private int ticks;
    private int lastTicks;
    private boolean held;
    private boolean locked;

    public CockpitDoorBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.COCKPIT_DOOR_ENTITY.get(), pos, state);
    }

    @Nullable
    public static CockpitDoorBlockEntity of(BlockGetter level, BlockPos part) {
        BlockState state = level.getBlockState(part);
        if (!CockpitDoorBlock.isDoor(state)) {
            return null;
        }
        return level.getBlockEntity(CockpitDoorBlock.controller(state, part)) instanceof CockpitDoorBlockEntity door ? door : null;
    }

    public float progress(float partialTick) {
        return Mth.lerp(partialTick, lastTicks, ticks) / SWING_TICKS;
    }

    public int rows() {
        return level == null ? 0 : CockpitDoorBlock.rows(level, worldPosition);
    }

    public boolean locked() {
        return locked;
    }

    public boolean opening() {
        return open;
    }

    public void toggleLock(Player player) {
        locked = !locked;
        sound(locked ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_TRAPDOOR_OPEN, BOLT_PITCH);
        player.displayClientMessage(Component.translatable("message.skyliners.cockpit_door." + (locked ? "locked" : "unlocked")), true);
        sync();
    }

    public void rattle(Player player) {
        sound(SoundEvents.CHEST_LOCKED, 1.0F);
        player.displayClientMessage(Component.translatable("message.skyliners.cockpit_door.locked_out"), true);
    }

    public void use() {
        if (level == null) {
            return;
        }
        open = !open;
        held = false;
        sound(open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, DOOR_PITCH);
        if (open) {
            clear(true);
        }
        sync();
    }

    private void sound(SoundEvent sound, float pitch) {
        if (level != null) {
            Vec3 middle = doorway().getCenter();
            level.playSound(null, middle.x, middle.y, middle.z, sound, SoundSource.BLOCKS, 1.0F, pitch);
        }
    }

    private void clear(boolean clear) {
        if (level == null) {
            return;
        }
        for (BlockPos part : CockpitDoorBlock.parts(level, worldPosition)) {
            BlockState state = level.getBlockState(part);
            if (state.getValue(CockpitDoorBlock.OPEN) != clear) {
                level.setBlock(part, state.setValue(CockpitDoorBlock.OPEN, clear), Block.UPDATE_ALL);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CockpitDoorBlockEntity door) {
        if (level instanceof ServerLevel server) {
            door.tick(server);
        }
    }

    private void tick(ServerLevel level) {
        lastTicks = ticks;
        if (open) {
            if (ticks < SWING_TICKS) {
                ticks++;
                setChanged();
            }
            return;
        }
        if (ticks == 0) {
            if (getBlockState().getValue(CockpitDoorBlock.OPEN)) {
                clear(false);
            }
            return;
        }
        boolean blocked = inTheWay(level);
        if (blocked != held) {
            held = blocked;
            sync();
        }
        if (held) {
            return;
        }
        ticks--;
        setChanged();
        if (ticks == 0) {
            clear(false);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CockpitDoorBlockEntity door) {
        door.lastTicks = door.ticks;
        if (!door.held) {
            door.ticks = Math.clamp(door.ticks + (door.open ? 1 : -1), 0, SWING_TICKS);
        }
    }

    private boolean inTheWay(ServerLevel level) {
        AABB doorway = doorway();
        Direction out = getBlockState().getValue(CockpitDoorBlock.FACING);
        AABB way = doorway.expandTowards(out.getStepX() * IN_THE_WAY, 0, out.getStepZ() * IN_THE_WAY);
        Vec3 middle = SableFlight.toWorld(level, way.getCenter());
        AABB around = new AABB(middle, middle).inflate(CockpitDoorBlock.MOST_ROWS);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, around, LivingEntity::isAlive)) {
            Vec3 centre = SableFlight.toPlot(level, worldPosition, entity.getBoundingBox().getCenter(), false);
            if (way.intersects(AABB.ofSize(centre, entity.getBbWidth(), entity.getBbHeight(), entity.getBbWidth()))) {
                return true;
            }
        }
        return false;
    }

    private AABB doorway() {
        BlockState state = getBlockState();
        Direction right = CockpitDoorBlock.right(state);
        BlockPos corner = worldPosition.relative(right, CockpitDoorBlock.columns(state) - 1).above(Math.max(rows(), 1) - 1);
        return AABB.encapsulatingFullBlocks(worldPosition, corner);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Open", open);
        tag.putInt("Ticks", ticks);
        tag.putBoolean("Held", held);
        tag.putBoolean("Locked", locked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        open = tag.getBoolean("Open");
        int count = ToldTicks.count(level, ticks, Math.clamp(tag.getInt("Ticks"), 0, SWING_TICKS), open);
        lastTicks = count == ticks ? lastTicks : count;
        ticks = count;
        held = tag.getBoolean("Held");
        locked = tag.getBoolean("Locked");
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
