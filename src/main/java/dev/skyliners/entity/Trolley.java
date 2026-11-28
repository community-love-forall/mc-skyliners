package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class Trolley extends Entity {
    public static final int FULL = 24;
    private static final double GRAVITY = 0.04;
    private static final double ROLLING = 0.8;
    private static final double PUSH = 0.05;
    private static final double KNOCK = 0.3;
    private static final double SQUEAK_SPEED = 0.02;
    private static final int SQUEAK_EVERY = 25;
    private static final List<Supplier<? extends Item>> MENU = List.of(
        SkylinersRegistry.CHICKEN_MEAL, SkylinersRegistry.AIRLINE_COFFEE, SkylinersRegistry.PASTA_MEAL, SkylinersRegistry.PRETZELS
    );

    private int stock = FULL;
    private int nextServing;

    public Trolley(EntityType<? extends Trolley> type, Level level) {
        super(type, level);
    }

    public static Trolley at(Level level, Vec3 position, float yaw) {
        Trolley trolley = new Trolley(SkylinersRegistry.TROLLEY.get(), level);
        trolley.setPos(position);
        trolley.setYRot(yaw);
        return trolley;
    }

    public int stock() {
        return stock;
    }

    public boolean restock() {
        if (stock >= FULL) {
            return false;
        }
        stock = FULL;
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    public static float yaw(Vec3 facing) {
        return (float) Math.toDegrees(Math.atan2(-facing.x, facing.z));
    }

    public static Vec3 across(Level level, BlockPos at, Vec3 look) {
        return SableFlight.turnToPlot(level, at, look.multiply(1, 0, 1)).multiply(1, 0, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            SableFlight.keepWithCabin(this);
        }
        Vec3 velocity = getDeltaMovement().add(0, -GRAVITY, 0);
        move(MoverType.SELF, velocity);
        setDeltaMovement(onGround() ? new Vec3(velocity.x * ROLLING, Math.max(velocity.y, 0), velocity.z * ROLLING) : velocity);
        if (!level().isClientSide && tickCount % SQUEAK_EVERY == 0 && getDeltaMovement().horizontalDistance() > SQUEAK_SPEED) {
            level().playSound(null, getX(), getY(), getZ(), SkylinersRegistry.TROLLEY_SQUEAK.get(), SoundSource.NEUTRAL, 0.6F, 0.9F + random.nextFloat() * 0.3F);
        }
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public void push(Entity by) {
        if (by.isPassengerOfSameVehicle(this)) {
            return;
        }
        Vec3 away = position().subtract(SableFlight.toPlot(level(), blockPosition(), by.position(), false)).multiply(1, 0, 1);
        if (away.lengthSqr() > 1e-4) {
            setDeltaMovement(getDeltaMovement().add(away.normalize().scale(PUSH)));
            setYRot(yaw(away));
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (stock <= 0) {
            player.displayClientMessage(Component.translatable("message.skyliners.trolley.empty"), true);
            return InteractionResult.SUCCESS;
        }
        ItemStack serving = new ItemStack(MENU.get(nextServing).get());
        nextServing = (nextServing + 1) % MENU.size();
        stock--;
        Component name = serving.getHoverName();
        player.getInventory().placeItemBackInInventory(serving);
        player.displayClientMessage(Component.translatable("message.skyliners.trolley.served", name, stock), true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.5F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || !(source.getEntity() instanceof Player player)) {
            return false;
        }
        if (player.isShiftKeyDown()) {
            if (!player.getAbilities().instabuild) {
                player.getInventory().placeItemBackInInventory(new ItemStack(SkylinersRegistry.TROLLEY_ITEM.get()));
            }
            discard();
        } else {
            setDeltaMovement(getDeltaMovement().add(across(level(), blockPosition(), player.getLookAngle()).normalize().scale(KNOCK)));
        }
        return true;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Stock", stock);
        tag.putInt("NextServing", nextServing);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        stock = tag.contains("Stock") ? tag.getInt("Stock") : FULL;
        nextServing = Math.floorMod(tag.getInt("NextServing"), MENU.size());
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(SkylinersRegistry.TROLLEY_ITEM.get());
    }
}
