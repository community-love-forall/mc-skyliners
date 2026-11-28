package dev.skyliners.block;

import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class DeckClampBlockEntity extends BlockEntity {
    public static final TagKey<Fluid> FUEL = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "carrier_fuel"));
    private static final Loaded<DeckClampBlockEntity> LOADED = new Loaded<>(DeckClampBlockEntity.class);
    private static final Map<UUID, DeckClampBlockEntity> HOLDING = new HashMap<>();
    private static final int LOOK_TICKS = 10;
    private static final int SETTLED_LOOKS = 2;
    private static final double ACROSS = 12;
    private static final double REACH = 4;
    private static final double STILL = 0.5;
    private static final double HEAVIEST = 0.1;
    private static final int REFUEL_TICKS = 40;
    private static final int MOST_PARTS = 512;
    private static final int RELOCK_LOOKS = 20;
    private static final float REFUSED_PITCH = 0.5F;
    private static final float CLAMP_VOLUME = 1.2F;
    private static final int HEARD_FILLING = 250;

    @Nullable
    private UUID plane;
    private boolean holder;
    @Nullable
    private SableFlight.Lock lock;
    private boolean released;
    @Nullable
    private UUID resting;
    private int settled;
    @Nullable
    private UUID refused;
    private int waited;
    private final List<BlockPos> tanks = new ArrayList<>();

    public DeckClampBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.DECK_CLAMP_ENTITY.get(), pos, state);
    }

    public static List<DeckClampBlockEntity> loaded(ServerLevel level) {
        return LOADED.in(level);
    }

    void released(ServerLevel level, boolean down) {
        released = down;
        setChanged();
        if (down) {
            open(level);
        }
    }

    void tick(ServerLevel level) {
        if (!SkylinersConfig.FLYING_CARRIER.get() || released) {
            open(level);
            return;
        }
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), LOOK_TICKS) != 0) {
            return;
        }
        if (plane == null) {
            look(level);
        } else if (holder) {
            hold(level);
        } else if (HOLDING.get(plane) == null) {
            open(level);
        }
    }

    private void look(ServerLevel level) {
        UUID over = SableFlight.restingOver(this, ACROSS, REACH, STILL);
        settled = over != null && over.equals(resting) ? settled + 1 : 0;
        resting = over;
        if (over == null || settled < SETTLED_LOOKS) {
            return;
        }
        if (HOLDING.containsKey(over)) {
            close(level, over, false);
            return;
        }
        if (SableFlight.massOf(level, over) > HEAVIEST * SableFlight.mass(this)) {
            if (!over.equals(refused)) {
                refused = over;
                level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 1.0F, REFUSED_PITCH);
            }
            return;
        }
        lock = SableFlight.lock(this, over);
        if (lock != null) {
            close(level, over, true);
        }
    }

    private void close(ServerLevel level, UUID onto, boolean holding) {
        plane = onto;
        holder = holding;
        if (holding) {
            HOLDING.put(onto, this);
            findTanks(level);
        }
        level.setBlock(worldPosition, getBlockState().setValue(DeckClampBlock.CLOSED, true), Block.UPDATE_ALL);
        if (holding) {
            level.playSound(null, worldPosition, SkylinersRegistry.CLAMP_LOCK.get(), SoundSource.BLOCKS, CLAMP_VOLUME, 1.0F);
        }
        setChanged();
    }

    private void hold(ServerLevel level) {
        if (lock == null) {
            relock(level);
            return;
        }
        if (!lock.held()) {
            open(level);
            return;
        }
        if (level.getGameTime() % REFUEL_TICKS < LOOK_TICKS) {
            refuel(level);
        }
    }

    private void relock(ServerLevel level) {
        lock = SableFlight.lock(this, plane);
        if (lock != null) {
            HOLDING.put(plane, this);
            findTanks(level);
        } else if (++waited > RELOCK_LOOKS) {
            open(level);
        }
    }

    private void findTanks(ServerLevel level) {
        tanks.clear();
        for (BlockEntity part : SableFlight.blockEntitiesOf(level, plane, MOST_PARTS)) {
            BlockPos at = part.getBlockPos();
            if (level.getCapability(Capabilities.FluidHandler.BLOCK, at, null) != null || level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null) != null) {
                tanks.add(at.immutable());
            }
        }
    }

    private void refuel(ServerLevel level) {
        int filled = 0;
        for (BlockPos at : tanks) {
            filled += topUp(level.getCapability(Capabilities.FluidHandler.BLOCK, at, null));
            IEnergyStorage battery = level.getCapability(Capabilities.EnergyStorage.BLOCK, at, null);
            filled += battery != null && battery.receiveEnergy(Integer.MAX_VALUE, false) > 0 ? HEARD_FILLING : 0;
        }
        if (filled >= HEARD_FILLING) {
            level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.4F, 0.8F);
        }
    }

    private static int topUp(@Nullable IFluidHandler handler) {
        int filled = 0;
        for (int tank = 0; handler != null && tank < handler.getTanks(); tank++) {
            FluidStack in = handler.getFluidInTank(tank);
            int room = handler.getTankCapacity(tank) - in.getAmount();
            if (!in.isEmpty() && room > 0 && in.is(FUEL)) {
                filled += handler.fill(in.copyWithAmount(room), IFluidHandler.FluidAction.EXECUTE);
            }
        }
        return filled;
    }

    private void open(ServerLevel level) {
        if (plane == null && !getBlockState().getValue(DeckClampBlock.CLOSED)) {
            return;
        }
        if (holder) {
            level.playSound(null, worldPosition, SkylinersRegistry.CLAMP_RELEASE.get(), SoundSource.BLOCKS, CLAMP_VOLUME, 1.0F);
        }
        letGo();
        plane = null;
        settled = 0;
        waited = 0;
        level.setBlock(worldPosition, getBlockState().setValue(DeckClampBlock.CLOSED, false), Block.UPDATE_ALL);
        setChanged();
    }

    private void letGo() {
        if (holder && plane != null && HOLDING.get(plane) == this) {
            HOLDING.remove(plane);
        }
        if (lock != null) {
            lock.release();
        }
        lock = null;
        holder = false;
        tanks.clear();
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
        letGo();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
        if (plane != null && HOLDING.get(plane) == this) {
            HOLDING.remove(plane);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (plane != null && holder) {
            tag.putUUID("Plane", plane);
        }
        tag.putBoolean("Released", released);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        plane = tag.hasUUID("Plane") ? tag.getUUID("Plane") : null;
        holder = plane != null;
        released = tag.getBoolean("Released");
    }
}
