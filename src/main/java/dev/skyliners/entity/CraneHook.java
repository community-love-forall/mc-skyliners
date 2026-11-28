package dev.skyliners.entity;

import dev.skyliners.Aboard;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CraneWinchBlock;
import dev.skyliners.block.CraneWinchBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.joml.Vector3f;

public class CraneHook extends Entity {
    public static final TagKey<EntityType<?>> LOADS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "crane_loads"));
    public static final TagKey<Block> CARGO = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "crane_cargo"));

    private static final EntityDataAccessor<BlockPos> WINCH = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Vector3f> FROM_WINCH = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STRAIN = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Optional<BlockState>> CARGO_BLOCK = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.OPTIONAL_BLOCK_STATE);
    private static final EntityDataAccessor<Float> LOAD_WIDTH = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LOAD_HEIGHT = SynchedEntityData.defineId(CraneHook.class, EntityDataSerializers.FLOAT);

    private static final float HOOK_SIZE = 0.5F;
    public static final double SHORTEST = 1.5;
    public static final double LONGEST = 64;
    private static final double WINDING = 0.15;
    private static final double SLACK = 0.5;
    private static final double GRAVITY = 0.08;
    private static final double AIR = 0.96;
    private static final float STEADYING = 0.25F;
    private static final double RATED = 4;
    private static final double CARGO_EMPTY = 1;
    private static final double CARGO_FULL = 2.5;
    private static final int CHEST_SLOTS = 27;
    private static final double REACH = 1;
    private static final int CARGO_REACH = 1;
    private static final double CLEARING = 3;
    private static final double SETTING_DOWN = 0.1;
    private static final float SLACK_STRAIN = 0.05F;
    private static final int WINCH_LOST = 40;
    private static final float REFUSED_PITCH = 0.5F;
    private static final float LET_GO_PITCH = 1.25F;
    private static final float AT_WINCH = 0.6F;
    private static final int SLOW_FALL = 30 * 20;

    private static final Set<CraneHook> ON_THIS_CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    @Nullable
    private Vec3 lastTop;
    @Nullable
    private Vec3 anchor;
    private long heldAt;
    private ItemStack cargo = ItemStack.EMPTY;
    private boolean catching = true;
    private double letGoAt;
    private boolean stopWinch;

    public CraneHook(EntityType<? extends CraneHook> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public static CraneHook hungOn(Level level, BlockPos winch, Vec3 anchor) {
        CraneHook hook = new CraneHook(SkylinersRegistry.CRANE_HOOK.get(), level);
        hook.entityData.set(WINCH, winch);
        hook.entityData.set(LENGTH, (float) SHORTEST);
        hook.setPos(anchor.subtract(0, SHORTEST + HOOK_SIZE, 0));
        hook.anchor = anchor;
        hook.heldAt = level.getGameTime();
        return hook;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WINCH, BlockPos.ZERO);
        builder.define(FROM_WINCH, new Vector3f(0, (float) -SHORTEST, 0));
        builder.define(LENGTH, (float) SHORTEST);
        builder.define(STRAIN, 0F);
        builder.define(CARGO_BLOCK, Optional.empty());
        builder.define(LOAD_WIDTH, 0F);
        builder.define(LOAD_HEIGHT, 0F);
    }

    public BlockPos winch() {
        return entityData.get(WINCH);
    }

    public float length() {
        return entityData.get(LENGTH);
    }

    public float strain() {
        return entityData.get(STRAIN);
    }

    public Vec3 fromWinch() {
        return new Vec3(entityData.get(FROM_WINCH));
    }

    public Optional<BlockState> cargoBlock() {
        return entityData.get(CARGO_BLOCK);
    }

    public boolean loaded() {
        return !getPassengers().isEmpty() || !cargo.isEmpty() || cargoBlock().isPresent();
    }

    public double hookHeight() {
        return getBbHeight();
    }

    @Nullable
    public static CraneHook hanging(Level level, BlockPos winch) {
        for (CraneHook hook : ON_THIS_CLIENT) {
            if (hook.level() == level && !hook.isRemoved() && hook.winch().equals(winch)) {
                return hook;
            }
        }
        return null;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level().isClientSide) {
            ON_THIS_CLIENT.add(this);
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        ON_THIS_CLIENT.remove(this);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float width = entityData.get(LOAD_WIDTH);
        float height = entityData.get(LOAD_HEIGHT);
        return width > 0 ? EntityDimensions.scalable(width, height) : EntityDimensions.scalable(HOOK_SIZE, HOOK_SIZE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (LOAD_WIDTH.equals(accessor) || LOAD_HEIGHT.equals(accessor)) {
            refreshDimensions();
        }
    }

    public boolean hold(ServerLevel level, BlockPos winch, Vec3 anchor, int notch) {
        entityData.set(WINCH, winch);
        this.anchor = anchor;
        heldAt = level.getGameTime();
        double length = length();
        double reach = top().distanceTo(anchor);
        if (notch == CraneWinchBlock.HOIST) {
            if (carriesPlayer() || weight() > 1) {
                heard(level, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), REFUSED_PITCH);
                return true;
            }
            length = Math.max(SHORTEST, Math.min(length, reach + SLACK) - WINDING);
        } else if (notch == CraneWinchBlock.LOWER) {
            length = Math.min(Math.min(LONGEST, reach + SLACK), length + WINDING);
        }
        entityData.set(LENGTH, (float) length);
        catching |= letGoAt - length >= CLEARING;
        boolean atEnd = notch == CraneWinchBlock.HOIST ? length <= SHORTEST : notch == CraneWinchBlock.LOWER && length >= LONGEST;
        boolean stop = stopWinch || notch != CraneWinchBlock.HOLD && atEnd;
        stopWinch = false;
        return stop;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            follow();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (level.getGameTime() - heldAt > WINCH_LOST) {
            letDown(level);
            return;
        }
        if (anchor == null) {
            return;
        }
        swing(anchor);
        if (!loaded() && catching) {
            catchBelow(level);
        } else if (loaded() && resting(level)) {
            setDown(level);
        }
        for (Entity load : getPassengers()) {
            load.fallDistance = 0;
        }
        Vec3 offset = top().subtract(anchor);
        entityData.set(FROM_WINCH, new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
    }

    private void follow() {
        Vec3 out = winchOut(level(), winch());
        Vec3 top = out.add(fromWinch());
        setPos(top.x, top.y - hookHeight(), top.z);
    }

    public static Vec3 winchOut(Level level, BlockPos winch) {
        return SableFlight.toWorld(level, Vec3.atBottomCenterOf(winch).subtract(0, 1, 0));
    }

    private Vec3 top() {
        return position().add(0, hookHeight(), 0);
    }

    private void swing(Vec3 anchor) {
        Vec3 top = top();
        Vec3 last = lastTop == null ? top : lastTop;
        Vec3 next = top.add(top.subtract(last).scale(AIR)).add(0, -GRAVITY, 0);
        Vec3 hanging = next.subtract(anchor);
        double length = length();
        if (hanging.length() > length) {
            next = anchor.add(hanging.normalize().scale(length));
        }
        lastTop = top;
        Vec3 wasGoing = top.subtract(last);
        move(MoverType.SELF, next.subtract(top));
        Vec3 going = top().subtract(top);
        boolean taut = top().distanceTo(anchor) > length - SLACK / 2;
        float strain = taut ? (float) (weight() * going.subtract(wasGoing).add(0, GRAVITY, 0).length() / GRAVITY) : 0;
        entityData.set(STRAIN, Mth.lerp(STEADYING, strain(), strain));
    }

    private double weight() {
        if (!cargo.isEmpty()) {
            return Mth.lerp(fullness(cargo), CARGO_EMPTY, CARGO_FULL) / RATED;
        }
        double weight = 0;
        for (Entity load : getPassengers()) {
            weight += load.getBbWidth() * load.getBbWidth() * load.getBbHeight() / RATED;
        }
        return weight;
    }

    private static float fullness(ItemStack cargo) {
        ItemContainerContents contents = cargo.get(DataComponents.CONTAINER);
        return contents == null ? 0 : Math.min(1, contents.nonEmptyStream().count() / (float) CHEST_SLOTS);
    }

    private boolean carriesPlayer() {
        for (Entity riding : getIndirectPassengers()) {
            if (riding instanceof Player) {
                return true;
            }
        }
        return false;
    }

    private void catchBelow(ServerLevel level) {
        AABB reach = getBoundingBox().inflate(REACH, 0, REACH).expandTowards(0, -REACH, 0);
        List<Entity> under = level.getEntities(this, reach, entity -> mayLift(level, entity));
        if (!under.isEmpty()) {
            lift(level, under.getFirst());
            return;
        }
        BlockPos feet = blockPosition();
        BlockPos.betweenClosedStream(feet.offset(-CARGO_REACH, -1, -CARGO_REACH), feet.offset(CARGO_REACH, 0, CARGO_REACH))
            .filter(pos -> level.getBlockState(pos).is(CARGO))
            .map(BlockPos::immutable)
            .min(Comparator.comparingDouble(pos -> pos.distToCenterSqr(position())))
            .ifPresent(at -> net(level, at));
    }

    private boolean mayLift(ServerLevel level, Entity entity) {
        if (!entity.getType().is(LOADS) || entity.isPassenger() || entity.hasPassenger(rider -> rider instanceof Player)) {
            return false;
        }
        if (entity instanceof OwnableEntity owned && owned.getOwnerUUID() != null) {
            Player owner = level.getPlayerByUUID(owned.getOwnerUUID());
            BlockEntity winch = winchHere(level);
            return owner != null && winch != null && Aboard.isAboard(owner, winch);
        }
        return true;
    }

    private void lift(ServerLevel level, Entity load) {
        setPos(load.position());
        load.startRiding(this, true);
        resize(load.getBbWidth(), load.getBbHeight());
        lastTop = null;
        caught(level);
    }

    private void net(ServerLevel level, BlockPos at) {
        ServerPlayer operator = operator(level);
        BlockState state = level.getBlockState(at);
        if (!state.is(CARGO)) {
            return;
        }
        if (!mayWork(level, operator, at) || CommonHooks.fireBlockBreak(level, operator.gameMode.getGameModeForPlayer(), operator, at, state).isCanceled()) {
            catching = false;
            letGoAt = length();
            stopWinch = true;
            heard(level, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), REFUSED_PITCH);
            return;
        }
        ItemStack carried = new ItemStack(state.getBlock());
        BlockEntity held = level.getBlockEntity(at);
        if (held instanceof RandomizableContainer unopened) {
            unopened.unpackLootTable(operator);
        }
        if (held != null) {
            carried.applyComponents(held.collectComponents());
            Clearable.tryClear(held);
        }
        level.removeBlock(at, false);
        cargo = carried;
        entityData.set(CARGO_BLOCK, Optional.of(single(state)));
        setPos(Vec3.atBottomCenterOf(at));
        resize(1, 1);
        lastTop = null;
        caught(level);
    }

    @Nullable
    private ServerPlayer operator(ServerLevel level) {
        return winchHere(level) instanceof CraneWinchBlockEntity crane ? crane.operator(level) : null;
    }

    private static boolean mayWork(ServerLevel level, @Nullable ServerPlayer operator, BlockPos at) {
        return operator != null && level.mayInteract(operator, at);
    }

    @Nullable
    private BlockEntity winchHere(ServerLevel level) {
        return level.isLoaded(winch()) ? level.getBlockEntity(winch()) : null;
    }

    private static BlockState single(BlockState state) {
        return state.hasProperty(ChestBlock.TYPE) ? state.setValue(ChestBlock.TYPE, ChestType.SINGLE) : state;
    }

    private void caught(ServerLevel level) {
        stopWinch = true;
        heard(level, SkylinersRegistry.CRANE_LATCH.get(), 1.0F);
    }

    private void heard(ServerLevel level, SoundEvent sound, float pitch) {
        level.playSound(null, getX(), getY() + hookHeight(), getZ(), sound, SoundSource.BLOCKS, 1.0F, pitch);
        level.playSound(null, winch(), sound, SoundSource.BLOCKS, AT_WINCH, pitch);
    }

    private void resize(float width, float height) {
        entityData.set(LOAD_WIDTH, width);
        entityData.set(LOAD_HEIGHT, height);
        refreshDimensions();
    }

    private boolean resting(ServerLevel level) {
        BlockEntity winch = winchHere(level);
        boolean lowering = winch != null && winch.getBlockState().getBlock() instanceof CraneWinchBlock
            && winch.getBlockState().getValue(CraneWinchBlock.NOTCH) == CraneWinchBlock.LOWER;
        Vec3 moving = lastTop == null ? Vec3.ZERO : top().subtract(lastTop);
        return lowering && onGround() && moving.horizontalDistance() < SETTING_DOWN && strain() < SLACK_STRAIN;
    }

    private void setDown(ServerLevel level) {
        ejectPassengers();
        placeCargo(level);
        resize(0, 0);
        catching = false;
        letGoAt = length();
        stopWinch = true;
        heard(level, SkylinersRegistry.CRANE_LATCH.get(), LET_GO_PITCH);
    }

    private void placeCargo(ServerLevel level) {
        if (cargo.isEmpty()) {
            entityData.set(CARGO_BLOCK, Optional.empty());
            return;
        }
        BlockPos at = blockPosition();
        BlockState state = cargoBlock().orElse(Block.byItem(cargo.getItem()).defaultBlockState());
        if (level.getBlockState(at).canBeReplaced() && mayWork(level, operator(level), at)) {
            level.setBlock(at, state, Block.UPDATE_ALL);
            BlockEntity placed = level.getBlockEntity(at);
            if (placed != null) {
                placed.applyComponentsFromItemStack(cargo);
                placed.setChanged();
            }
        } else {
            spawnAtLocation(cargo);
        }
        cargo = ItemStack.EMPTY;
        entityData.set(CARGO_BLOCK, Optional.empty());
    }

    private void letDown(ServerLevel level) {
        for (Entity load : List.copyOf(getPassengers())) {
            load.stopRiding();
            if (load instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL));
            }
        }
        if (!cargo.isEmpty()) {
            level.addFreshEntity(FallingCrate.of(level, position(), getDeltaMovement(), cargo, null));
            cargo = ItemStack.EMPTY;
        }
        discard();
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        return position();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return position();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Winch", NbtUtils.writeBlockPos(winch()));
        tag.putFloat("Length", length());
        if (!cargo.isEmpty()) {
            tag.put("Cargo", cargo.save(registryAccess()));
            cargoBlock().ifPresent(state -> tag.put("CargoBlock", NbtUtils.writeBlockState(state)));
        }
        tag.putBoolean("Catching", catching);
        tag.putDouble("LetGoAt", letGoAt);
        tag.putFloat("LoadWidth", entityData.get(LOAD_WIDTH));
        tag.putFloat("LoadHeight", entityData.get(LOAD_HEIGHT));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        NbtUtils.readBlockPos(tag, "Winch").ifPresent(pos -> entityData.set(WINCH, pos));
        entityData.set(LENGTH, tag.contains("Length") ? tag.getFloat("Length") : (float) SHORTEST);
        cargo = ItemStack.parseOptional(registryAccess(), tag.getCompound("Cargo"));
        if (tag.contains("CargoBlock")) {
            entityData.set(CARGO_BLOCK, Optional.of(NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag.getCompound("CargoBlock"))));
        }
        catching = !tag.contains("Catching") || tag.getBoolean("Catching");
        letGoAt = tag.getDouble("LetGoAt");
        resize(tag.getFloat("LoadWidth"), tag.getFloat("LoadHeight"));
        heldAt = level().getGameTime();
    }
}
