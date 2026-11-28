package dev.skyliners.entity;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.cabin.TurbulencePayload;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class Tardigrade extends PathfinderMob {
    private static final int MAX_HEAD_YAW = 50;
    private static final int MAX_HEAD_PITCH = 20;
    private static final double WALK_SPEED = 0.035;
    private static final double BACK_SPEED = 0.02;
    private static final int EASE = 12;
    private static final double THERE = 0.05;
    private static final float TURN_RATE = 2.0F;
    private static final int REST_FROM = 80;
    private static final int REST_TO = 260;
    private static final float TURN_CHANCE = 0.35F;
    private static final double VOICE_RISE = 0.3;
    private static final double VOICE_FALL = 0.5;
    private static final int AT_HATCH = 100;
    public static final int MUNCH_TICKS = 60;
    private static final int BITE_EVERY = 15;
    private static final int CRUMBS_EVERY = 4;
    private static final int CRUMBS = 3;
    private static final double CRUMB_SPREAD = 0.12;
    public static final int WIGGLE_TICKS = 30;
    public static final int CURL_TICKS = 40;
    private static final int UNKEPT = 200;
    private static final int PURR_EVERY = 400;
    private static final float VOLUME = 0.7F;
    private static final double MOUTH_AHEAD = 2.9;
    private static final double MOUTH_UP = 1.3;
    private static final double AT_REACH = 1.6;
    private static final float LOOK_RANGE = 10.0F;
    private static final byte MUNCHING = 80;
    private static final byte WIGGLING = 81;
    private static final int NIGHT_FROM = 13000;
    private static final int NIGHT_TO = 23000;
    private static final int DAY = 24000;
    private static final int ROUSED_TICKS = 600;
    public static final int SETTLE_TICKS = 40;
    private static final int SNORE_EVERY = 90;
    private static final float SNORE_VOLUME = 0.35F;
    private static final float DROWSY_PITCH = 0.6F;
    private static final int Z_EVERY = 35;
    private static final double Z_UP = 2.6;
    private static final double Z_RISE = 0.025;
    private static final double MEAL_RANGE = 24;
    private static final double MEAL_UP = 12;
    private static final int MEAL_LOOK_EVERY = 10;
    private static final double SUCK_REACH = 3.5;
    private static final double SUCK_SPEED = 0.2;
    private static final double SWALLOWED = 0.5;
    private static final int SUCK_LONGEST = 60;
    private static final double LOOKED_OVER = 0.25;
    private static final int BURP_AFTER = 10;
    private static final float JUMP_CHANCE = 1 / 4800F;
    private static final int CHARGE_TICKS = 22;
    private static final int AWAY_FROM = 60;
    private static final int AWAY_TO = 120;
    private static final int RETURN_HEARD = 10;
    private static final int FLED_FROM = 1200;
    private static final int FLED_TO = 2400;
    private static final float YELP_PITCH = 1.7F;
    private static final int SWIRL = 3;
    private static final double SWIRL_FROM = 3.5;
    private static final double SWIRL_IN = 0.08;
    private static final double SWIRL_ROUND = 0.06;
    private static final int BURST = 40;
    private static final double BURST_SPEED = 0.25;
    private static final double BURST_OUT = 8;
    private static final double UNDER_MIDDLE = 0.3;
    private static final int BURP_PUFFS = 6;
    private static final double BURP_SPEED = 0.06;
    private static final byte BURPED = 82;
    private static final byte JUMPED = 83;
    private static final int SWELL_TICKS = 30;
    private static final int STRETCH_AFTER = 30;
    private static final int STRETCH_TICKS = CHARGE_TICKS;
    private static final float BIG_BURP_VOLUME = 4.0F;
    private static final float BIG_BURP_PITCH = 0.5F;
    private static final float BIG_BURP_SECOND_PITCH = 0.62F;
    private static final float RUMBLE_VOLUME = 1.5F;
    private static final float RUMBLE_PITCH = 0.5F;
    private static final int BIG_BURP_PUFFS = 70;
    private static final double BIG_BURP_SPEED = 0.3;
    private static final int BIG_BURP_BITS = 14;
    private static final double SHAKE_REACH = 128;
    private static final float SHAKE_STRENGTH = 2.0F;
    private static final int SHAKE_TICKS = 40;
    private static final int STREAKS = 60;
    private static final double STREAK_SPEED = 1.5;
    private static final byte GULPED = 84;
    private static final byte BIG_BURPED = 85;
    private static final byte STREAKED = 86;

    private static final EntityDataAccessor<Boolean> CURLED = SynchedEntityData.defineId(Tardigrade.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(Tardigrade.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> EATEN = SynchedEntityData.defineId(Tardigrade.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> JUMP = SynchedEntityData.defineId(Tardigrade.class, EntityDataSerializers.INT);

    public enum Jump {
        HERE, CHARGING, AWAY, STRETCHING
    }

    @Nullable
    private Vec3 from;
    @Nullable
    private Vec3 to;
    @Nullable
    private Vec3 turnAt;
    @Nullable
    private Vec3 hatch;
    private boolean kept;
    private long keptAt;
    @Nullable
    private Boolean called;
    @Nullable
    private Boolean coming;
    private ItemStack calledWith = new ItemStack(Items.MOSS_CARPET);
    private boolean burpOnReturn;
    private boolean fleeing;
    private int munching;
    private float turning;
    private int walked;
    private int roused;
    @Nullable
    private ItemEntity meal;
    private int sucked;
    private boolean atMeal;
    private int burpIn;
    private int jumpTicks;
    private int bigBurpIn;
    private int stretchIn;
    private float curl;
    private float curlBefore;
    private int munchShown;
    private int wiggleShown;
    private float sleep;
    private float sleepBefore;
    private float charge;
    private float chargeBefore;
    private float stretch;
    private float stretchBefore;
    private int swellShown;

    public Tardigrade(EntityType<? extends Tardigrade> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, WALK_SPEED).add(Attributes.KNOCKBACK_RESISTANCE, 1)
            .add(Attributes.FOLLOW_RANGE, LOOK_RANGE);
    }

    public void setSize(double size) {
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(size);
        }
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        super.playSound(sound, softer(volume), higher(pitch));
    }

    private float softer(float volume) {
        return (float) (volume * Math.pow(getScale(), VOICE_FALL));
    }

    private float higher(float pitch) {
        return (float) (pitch * Math.pow(getScale(), -VOICE_RISE));
    }

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(SkylinersRegistry.TARDIGRADE.get(), createAttributes().build());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CURLED, false);
        builder.define(ASLEEP, false);
        builder.define(EATEN, ItemStack.EMPTY);
        builder.define(JUMP, Jump.HERE.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new TankLife(this));
        goalSelector.addGoal(2, new WatchVisitors(this, LOOK_RANGE, () -> !isCurled() && !isAsleep() && jump() == Jump.HERE));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                setYBodyRot(getYRot());
                yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, MAX_HEAD_YAW);
            }
        };
    }

    @Override
    public int getMaxHeadYRot() {
        return MAX_HEAD_YAW;
    }

    @Override
    public int getMaxHeadXRot() {
        return MAX_HEAD_PITCH;
    }

    public void keep(long tick, Vec3 lineFrom, Vec3 lineTo, @Nullable Vec3 turnPoint, Vec3 hatchInside) {
        from = lineFrom;
        to = lineTo;
        turnAt = turnPoint;
        hatch = hatchInside;
        kept = true;
        keptAt = tick;
        restrictTo(BlockPos.containing(lineFrom.add(lineTo).scale(0.5)), (int) Math.ceil(lineFrom.distanceTo(lineTo) / 2 + mouthAhead()));
        if (turnAt == null && turning == 0) {
            setYRot(lineYaw(true));
        }
    }

    public boolean atHatch() {
        return hatch != null && mouth().distanceTo(hatch) < AT_REACH * getScale();
    }

    public boolean call(boolean feed) {
        if (isCurled() || jump() != Jump.HERE) {
            return false;
        }
        boolean woke = rouse();
        if (!feed && atHatch()) {
            if (!woke) {
                wiggle();
            }
            return true;
        }
        called = feed;
        return true;
    }

    public boolean feed(ItemStack food) {
        boolean heeded = call(true);
        if (heeded) {
            calledWith = food.copyWithCount(1);
        }
        return heeded;
    }

    public Jump jump() {
        return Jump.values()[Math.floorMod(entityData.get(JUMP), Jump.values().length)];
    }

    private void setJump(Jump jump) {
        entityData.set(JUMP, jump.ordinal());
    }

    public float charge(float partialTick) {
        return Mth.lerp(partialTick, chargeBefore, charge);
    }

    public float stretch(float partialTick) {
        return Mth.lerp(partialTick, stretchBefore, stretch);
    }

    public float swell(float partialTick) {
        return swellShown == 0 ? 0 : 1 - Math.max(0, swellShown - partialTick) / SWELL_TICKS;
    }

    public boolean isAsleep() {
        return entityData.get(ASLEEP);
    }

    public float sleep(float partialTick) {
        return Mth.lerp(partialTick, sleepBefore, sleep);
    }

    private boolean rouse() {
        roused = ROUSED_TICKS;
        if (!isAsleep()) {
            return false;
        }
        wake();
        return true;
    }

    private void wake() {
        entityData.set(ASLEEP, false);
        wiggle();
    }

    private void sleepOrWake() {
        roused = Math.max(0, roused - 1);
        boolean drowsy = night() && roused == 0 && munching == 0 && called == null && coming == null && meal == null && !isCurled()
            && jump() == Jump.HERE;
        if (drowsy && !isAsleep()) {
            entityData.set(ASLEEP, true);
            playSound(SkylinersRegistry.TARDIGRADE_MRRP.get(), VOLUME, DROWSY_PITCH);
        } else if (!drowsy && isAsleep()) {
            wake();
        } else if (drowsy && tickCount % SNORE_EVERY == 0) {
            playSound(SkylinersRegistry.TARDIGRADE_SNORE.get(), SNORE_VOLUME, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    private boolean night() {
        if (level().dimensionType().hasFixedTime()) {
            return false;
        }
        long time = level().getDayTime() % DAY;
        return time >= NIGHT_FROM && time < NIGHT_TO;
    }

    public boolean isCurled() {
        return entityData.get(CURLED);
    }

    public void setCurled(boolean curled) {
        if (curled == isCurled()) {
            return;
        }
        entityData.set(CURLED, curled);
        entityData.set(ASLEEP, false);
        SoundEvent sound = curled ? SkylinersRegistry.TARDIGRADE_BLOOP.get() : SkylinersRegistry.TARDIGRADE_MRRP.get();
        playSound(sound, VOLUME, curled ? 1.0F : 0.85F);
        munching = 0;
        burpIn = 0;
        settleIceCream();
        called = null;
        coming = null;
        forgetMeal();
    }

    public float curl(float partialTick) {
        return Mth.lerp(partialTick, curlBefore, curl);
    }

    public float munchShown(float partialTick) {
        return Math.max(0, munchShown - partialTick) / MUNCH_TICKS;
    }

    public float wiggleShown(float partialTick) {
        return Math.max(0, wiggleShown - partialTick) / WIGGLE_TICKS;
    }

    private double mouthAhead() {
        return MOUTH_AHEAD * getScale();
    }

    private double mouthUp() {
        return MOUTH_UP * getScale();
    }

    public Vec3 mouth() {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(mouthAhead())).add(0, mouthUp(), 0);
    }

    private Vec3 seen(Vec3 point) {
        return WatchVisitors.seen(this, point);
    }

    public static boolean eats(ItemStack stack) {
        return stack.is(Items.MOSS_BLOCK) || stack.is(Items.MOSS_CARPET) || stack.is(SkylinersRegistry.BABYCINO.get())
            || stack.is(SkylinersRegistry.ICE_CREAM.get());
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean empty = held.isEmpty() && hand == InteractionHand.MAIN_HAND;
        if (isCurled() || jump() != Jump.HERE || !eats(held) && !empty) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            boolean woke = rouse();
            if (!empty) {
                chew(held.copyWithCount(1));
                held.consume(1, player);
            } else if (!woke) {
                wiggle();
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void chew(ItemStack eaten) {
        entityData.set(EATEN, eaten);
        if (eaten.is(SkylinersRegistry.BABYCINO.get())) {
            gulpAndJump();
            return;
        }
        if (eaten.is(SkylinersRegistry.ICE_CREAM.get())) {
            gulpAndSwell();
            return;
        }
        munching = MUNCH_TICKS;
        burpIn = MUNCH_TICKS + BURP_AFTER;
        level().broadcastEntityEvent(this, MUNCHING);
    }

    private void gulpAndJump() {
        munching = 0;
        burpIn = 0;
        burpOnReturn = true;
        settleIceCream();
        playSound(SoundEvents.GENERIC_DRINK, VOLUME, 0.8F);
        chargeUp();
    }

    private void gulpAndSwell() {
        munching = 0;
        burpIn = 0;
        burpOnReturn = false;
        stretchIn = 0;
        bigBurpIn = SWELL_TICKS;
        playSound(SoundEvents.GENERIC_EAT, VOLUME, 0.8F);
        level().broadcastEntityEvent(this, GULPED);
    }

    private boolean iceCreamGoingDown() {
        return bigBurpIn > 0 || stretchIn > 0;
    }

    private void settleIceCream() {
        bigBurpIn = 0;
        stretchIn = 0;
    }

    private void iceCreamDown() {
        if (bigBurpIn > 0 && --bigBurpIn == 0) {
            bigBurp();
            stretchIn = STRETCH_AFTER;
        } else if (stretchIn > 0 && --stretchIn == 0) {
            stretchOut();
        }
    }

    private void bigBurp() {
        playSound(SkylinersRegistry.TARDIGRADE_BURP.get(), BIG_BURP_VOLUME, BIG_BURP_PITCH);
        playSound(SkylinersRegistry.TARDIGRADE_BURP.get(), BIG_BURP_VOLUME, BIG_BURP_SECOND_PITCH);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), RUMBLE_VOLUME, RUMBLE_PITCH);
        level().broadcastEntityEvent(this, BIG_BURPED);
        shakeShip();
    }

    private void shakeShip() {
        Vec3 here = SableFlight.toWorld(level(), position());
        float size = getScale();
        for (Player player : level().players()) {
            if (player instanceof ServerPlayer near && near.position().distanceTo(here) < SHAKE_REACH * size) {
                PacketDistributor.sendToPlayer(near, new TurbulencePayload(SHAKE_STRENGTH * size, SHAKE_TICKS));
            }
        }
    }

    private void stretchOut() {
        munching = 0;
        burpIn = 0;
        setJump(Jump.STRETCHING);
        jumpTicks = STRETCH_TICKS;
        playSound(SkylinersRegistry.TARDIGRADE_JUMP.get(), VOLUME, 1.0F);
    }

    private void burp() {
        playSound(SkylinersRegistry.TARDIGRADE_BURP.get(), VOLUME, 0.9F + random.nextFloat() * 0.2F);
        level().broadcastEntityEvent(this, BURPED);
    }

    private void wiggle() {
        level().broadcastEntityEvent(this, WIGGLING);
        playSound(SkylinersRegistry.TARDIGRADE_MRRP.get(), VOLUME, 1.2F);
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case MUNCHING -> munchShown = MUNCH_TICKS;
            case WIGGLING -> wiggleShown = WIGGLE_TICKS;
            case BURPED -> burpPuff();
            case JUMPED -> sporeBurst();
            case GULPED -> swellShown = SWELL_TICKS;
            case BIG_BURPED -> bigBurpCloud();
            case STREAKED -> hyperspaceStreaks();
            default -> super.handleEntityEvent(id);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            animate();
            return;
        }
        if (kept && level().getGameTime() - keptAt > UNKEPT) {
            discard();
            return;
        }
        sleepOrWake();
        sporeDrive();
        lookForMeal();
        suckIn();
        if (burpIn > 0 && --burpIn == 0) {
            burp();
        }
        iceCreamDown();
        if (munching > 0) {
            if (munching % BITE_EVERY == 0) {
                Vec3 mouth = mouth();
                level().playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.SNIFFER_EAT, SoundSource.NEUTRAL, softer(VOLUME),
                    higher(0.75F + random.nextFloat() * 0.15F));
            }
            munching--;
        }
    }

    private void animate() {
        curlBefore = curl;
        curl = Mth.approach(curl, isCurled() ? 1 : 0, 1.0F / CURL_TICKS);
        sleepBefore = sleep;
        sleep = Mth.approach(sleep, isAsleep() ? 1 : 0, 1.0F / SETTLE_TICKS);
        if (isAsleep() && tickCount % Z_EVERY == 0) {
            Vec3 head = overHead(Z_UP * getScale());
            ShipParticles.give(this, SkylinersRegistry.SLEEP_Z.get(), head, new Vec3(0, Z_RISE, 0));
        }
        chargeBefore = charge;
        charge = Mth.approach(charge, jump() == Jump.CHARGING ? 1 : 0, 1.0F / CHARGE_TICKS);
        if (jump() == Jump.CHARGING) {
            sporeSwirl();
        }
        stretchBefore = stretch;
        stretch = Mth.approach(stretch, jump() == Jump.STRETCHING ? 1 : 0, 1.0F / STRETCH_TICKS);
        swellShown = Math.max(0, swellShown - 1);
        wiggleShown = Math.max(0, wiggleShown - 1);
        if (munchShown > 0) {
            munchShown--;
            if (munchShown % CRUMBS_EVERY == 0) {
                crumbs();
            }
        }
    }

    private void crumbs() {
        Vec3 mouth = mouth();
        ItemStack eaten = entityData.get(EATEN);
        ItemParticleOption moss = new ItemParticleOption(ParticleTypes.ITEM, eaten.isEmpty() ? new ItemStack(Items.MOSS_BLOCK) : eaten);
        for (int bit = 0; bit < CRUMBS; bit++) {
            ShipParticles.give(this, moss, mouth, new Vec3((random.nextDouble() - 0.5) * CRUMB_SPREAD, CRUMB_SPREAD / 2 + random.nextDouble() * CRUMB_SPREAD,
                (random.nextDouble() - 0.5) * CRUMB_SPREAD));
        }
    }

    private void burpPuff() {
        Vec3 mouth = mouth();
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        double speed = BURP_SPEED * getScale();
        for (int puff = 0; puff < BURP_PUFFS; puff++) {
            ShipParticles.give(this, ParticleTypes.POOF, mouth, new Vec3(ahead.x * speed + (random.nextDouble() - 0.5) * speed,
                (random.nextDouble() - 0.3) * speed, ahead.z * speed + (random.nextDouble() - 0.5) * speed));
        }
        wiggleShown = WIGGLE_TICKS / 2;
    }

    private void bigBurpCloud() {
        swellShown = 0;
        wiggleShown = WIGGLE_TICKS;
        Vec3 mouth = mouth();
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        double speed = BIG_BURP_SPEED * getScale();
        for (int puff = 0; puff < BIG_BURP_PUFFS; puff++) {
            ShipParticles.give(this, ParticleTypes.POOF, mouth, new Vec3(ahead.x * speed + (random.nextDouble() - 0.5) * speed,
                (random.nextDouble() - 0.3) * speed, ahead.z * speed + (random.nextDouble() - 0.5) * speed));
        }
        ItemParticleOption eaten = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(SkylinersRegistry.ICE_CREAM.get()));
        for (int bit = 0; bit < BIG_BURP_BITS; bit++) {
            ShipParticles.give(this, eaten, mouth, new Vec3(ahead.x * speed + (random.nextDouble() - 0.5) * speed,
                random.nextDouble() * speed, ahead.z * speed + (random.nextDouble() - 0.5) * speed));
        }
    }

    private void hyperspaceStreaks() {
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot);
        double reach = mouthAhead();
        for (int streak = 0; streak < STREAKS; streak++) {
            Vec3 at = position().add(ahead.scale((random.nextDouble() - 0.5) * reach * 2))
                .add((random.nextDouble() - 0.5) * reach, random.nextDouble() * reach, (random.nextDouble() - 0.5) * reach);
            ShipParticles.give(this, ParticleTypes.END_ROD, at, new Vec3(ahead.x * STREAK_SPEED, ahead.y * STREAK_SPEED, ahead.z * STREAK_SPEED));
        }
    }

    private void sporeSwirl() {
        double size = getScale();
        Vec3 middle = position().add(0, mouthUp(), 0);
        double from = SWIRL_FROM * size;
        for (int spore = 0; spore < SWIRL; spore++) {
            double round = random.nextDouble() * Mth.TWO_PI;
            Vec3 start = middle.add(Math.cos(round) * from, (random.nextDouble() - UNDER_MIDDLE) * from, Math.sin(round) * from);
            Vec3 in = middle.subtract(start).scale(SWIRL_IN).add(-Math.sin(round) * SWIRL_ROUND * size, 0, Math.cos(round) * SWIRL_ROUND * size);
            ShipParticles.give(this, SkylinersRegistry.SPORE.get(), start, in);
        }
    }

    private void sporeBurst() {
        double size = getScale();
        for (int spore = 0; spore < BURST; spore++) {
            Vec3 out = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - UNDER_MIDDLE, random.nextDouble() - 0.5).normalize()
                .scale(BURST_SPEED * size * random.nextDouble());
            Vec3 at = position().add(out.scale(BURST_OUT)).add(0, mouthUp(), 0);
            ShipParticles.give(this, SkylinersRegistry.SPORE.get(), at, out);
        }
    }

    private void sporeDrive() {
        switch (jump()) {
            case HERE -> {
                if (mayJump() && random.nextFloat() < JUMP_CHANCE) {
                    chargeUp();
                }
            }
            case CHARGING -> {
                if (--jumpTicks <= 0) {
                    goAway(JUMPED);
                }
            }
            case STRETCHING -> {
                if (--jumpTicks <= 0) {
                    goAway(STREAKED);
                }
            }
            case AWAY -> {
                if (--jumpTicks == RETURN_HEARD) {
                    playSound(SkylinersRegistry.TARDIGRADE_RETURN.get(), VOLUME, 1.0F);
                }
                if (jumpTicks <= 0) {
                    back();
                }
            }
        }
    }

    private void goAway(byte shown) {
        setJump(Jump.AWAY);
        jumpTicks = fleeing ? FLED_FROM + random.nextInt(FLED_TO - FLED_FROM) : AWAY_FROM + random.nextInt(AWAY_TO - AWAY_FROM);
        fleeing = false;
        setInvisible(true);
        level().broadcastEntityEvent(this, shown);
    }

    private void flee() {
        if (level().isClientSide || isCurled() || jump() == Jump.AWAY) {
            return;
        }
        rouse();
        fleeing = true;
        if (jump() == Jump.HERE) {
            munching = 0;
            burpIn = 0;
            settleIceCream();
            playSound(SkylinersRegistry.TARDIGRADE_MRRP.get(), VOLUME, YELP_PITCH);
            chargeUp();
        }
    }

    private void chargeUp() {
        setJump(Jump.CHARGING);
        jumpTicks = CHARGE_TICKS;
        playSound(SkylinersRegistry.TARDIGRADE_JUMP.get(), VOLUME, 1.0F);
    }

    private void back() {
        setJump(Jump.HERE);
        setInvisible(false);
        level().broadcastEntityEvent(this, JUMPED);
        if (burpOnReturn) {
            burpOnReturn = false;
            burpIn = BURP_AFTER;
        }
    }

    private boolean mayJump() {
        return from != null && !isCurled() && !isAsleep() && munching == 0 && burpIn == 0 && !iceCreamGoingDown() && meal == null && called == null
            && coming == null && turning == 0 && walked == 0;
    }

    private void lookForMeal() {
        if (meal != null && (!meal.isAlive() || jump() != Jump.HERE || !inTank(itemPoint(meal)))) {
            forgetMeal();
        }
        if (meal != null || from == null || isCurled() || jump() != Jump.HERE || tickCount % MEAL_LOOK_EVERY != 0) {
            return;
        }
        ItemEntity nearest = null;
        double nearestDistance = MEAL_RANGE;
        for (ItemEntity item : itemsNear()) {
            Vec3 at = itemPoint(item);
            double distance = at.distanceTo(position());
            if (item.isAlive() && distance < nearestDistance && inTank(at)) {
                nearest = item;
                nearestDistance = distance;
            }
        }
        if (nearest != null) {
            meal = nearest;
            rouse();
        }
    }

    private void forgetMeal() {
        if (meal != null && meal.isAlive()) {
            meal.setNoGravity(false);
        }
        meal = null;
        sucked = 0;
        atMeal = false;
    }

    private List<ItemEntity> itemsNear() {
        Set<ItemEntity> near = new HashSet<>(level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(MEAL_RANGE, MEAL_UP, MEAL_RANGE)));
        Vec3 world = SableFlight.toWorld(level(), position());
        if (!world.equals(position())) {
            near.addAll(level().getEntitiesOfClass(ItemEntity.class, new AABB(world, world).inflate(MEAL_RANGE, MEAL_UP, MEAL_RANGE)));
        }
        return List.copyOf(near);
    }

    private Vec3 itemPoint(ItemEntity item) {
        return SableFlight.inPlot(item) ? item.position() : seen(item.position());
    }

    private boolean inTank(Vec3 at) {
        ClipContext look = new ClipContext(overHead(mouthUp()), at.add(0, LOOKED_OVER, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this);
        return level().clip(look).getType() == HitResult.Type.MISS;
    }

    private Vec3 overHead(double up) {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(mouthAhead() / 2)).add(0, up, 0);
    }

    private void goToMeal() {
        Vec3 at = itemPoint(meal);
        getLookControl().setLookAt(at);
        Vec3 line = to.subtract(from);
        double length = line.length();
        if (length == 0) {
            atMeal = true;
            return;
        }
        Vec3 along = line.scale(1 / length);
        double mouthAhead = Vec3.directionFromRotation(0, getYRot()).dot(along) > 0 ? mouthAhead() : -mouthAhead();
        double stand = Mth.clamp(at.subtract(from).dot(along) - mouthAhead, 0, length);
        atMeal = walkTo(from.add(along.scale(stand)));
    }

    private void suckIn() {
        if (meal == null || munching > 0) {
            return;
        }
        Vec3 at = itemPoint(meal);
        Vec3 mouth = mouth();
        double distance = at.distanceTo(mouth);
        if (sucked == 0 && distance > SUCK_REACH * getScale() && !atMeal) {
            return;
        }
        if (sucked++ == 0) {
            playSound(SkylinersRegistry.TARDIGRADE_SLURP.get(), VOLUME, 0.9F + random.nextFloat() * 0.2F);
        }
        if (distance < SWALLOWED * getScale() || sucked > SUCK_LONGEST) {
            swallow();
            return;
        }
        Vec3 target = SableFlight.inPlot(meal) ? mouth : SableFlight.toWorld(level(), mouth);
        Vec3 pull = target.subtract(meal.position());
        meal.setNoGravity(true);
        meal.setPickUpDelay(SUCK_LONGEST);
        meal.setDeltaMovement(pull.normalize().scale(Math.min(SUCK_SPEED, pull.length())));
        meal.hasImpulse = true;
    }

    private void swallow() {
        ItemStack eaten = meal.getItem().copyWithCount(1);
        meal.discard();
        meal = null;
        sucked = 0;
        atMeal = false;
        chew(eaten);
    }

    private float lineYaw(boolean towardHatch) {
        if (from == null || to == null) {
            return getYRot();
        }
        Vec3 along = towardHatch ? to.subtract(from) : from.subtract(to);
        return (float) (Mth.atan2(along.z, along.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    private boolean facesHatch() {
        return Math.abs(Mth.wrapDegrees(getYRot() - lineYaw(true))) < 90;
    }

    private void halt() {
        walked = 0;
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    private boolean walkTo(Vec3 point) {
        Vec3 off = point.subtract(position()).multiply(1, 0, 1);
        double distance = off.length();
        if (distance < THERE) {
            halt();
            return true;
        }
        boolean ahead = off.dot(Vec3.directionFromRotation(0, getYRot())) >= 0;
        walked++;
        double speed = (ahead ? WALK_SPEED : BACK_SPEED) * Math.sqrt(getScale()) * Math.min(1, walked / (double) EASE);
        Vec3 step = off.scale(Math.min(speed, distance) / distance);
        setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        return false;
    }

    private boolean turnRound() {
        if (turning == 0) {
            turning = 180;
        }
        float step = Math.min(TURN_RATE, turning);
        setYRot(getYRot() + step);
        turning -= step;
        if (turning > 0) {
            return false;
        }
        setYRot(lineYaw(facesHatch()));
        return true;
    }

    private void arrive(boolean fed) {
        if (fed) {
            chew(calledWith);
        } else {
            wiggle();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (source.getEntity() instanceof Player) {
            flee();
        }
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return jump() != Jump.AWAY && super.isPickable();
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return isCurled() || isAsleep() || jump() != Jump.HERE ? null : SkylinersRegistry.TARDIGRADE_MRRP.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return PURR_EVERY;
    }

    @Override
    protected float getSoundVolume() {
        return VOLUME;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(mouthAhead(), 0, mouthAhead());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Curled", isCurled());
        tag.putBoolean("Asleep", isAsleep());
        tag.putBoolean("Kept", kept);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CURLED, tag.getBoolean("Curled"));
        entityData.set(ASLEEP, tag.getBoolean("Asleep"));
        kept = tag.getBoolean("Kept");
        keptAt = level().getGameTime();
        setInvisible(false);
    }

    @Override
    public void remove(RemovalReason reason) {
        forgetMeal();
        super.remove(reason);
    }

    private static final class TankLife extends Goal {
        private record Step(@Nullable Vec3 to) {
        }

        private static final int STEP_LONGEST = 600;

        private final Tardigrade creature;
        private final Deque<Step> steps = new ArrayDeque<>();
        private int resting;
        private int stepTicks;

        TankLife(Tardigrade creature) {
            this.creature = creature;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return creature.from != null && !creature.isCurled() && !creature.isAsleep() && creature.jump() == Jump.HERE;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            putOff();
            if (creature.turning > 0) {
                creature.turning = 0;
                creature.setYRot(creature.lineYaw(creature.facesHatch()));
            }
            creature.halt();
        }

        @Override
        public void tick() {
            if (creature.munching > 0 || creature.iceCreamGoingDown()) {
                creature.halt();
                lookAtHatch();
                return;
            }
            if (creature.meal != null) {
                putOff();
                creature.goToMeal();
                return;
            }
            if (creature.called != null && creature.turning == 0) {
                comeToHatch(creature.called);
                creature.called = null;
            }
            if (steps.isEmpty()) {
                rest();
                return;
            }
            Step step = steps.peek();
            boolean done = step.to() != null ? creature.walkTo(step.to()) : creature.turnRound();
            if (done || ++stepTicks > STEP_LONGEST) {
                steps.poll();
                stepTicks = 0;
                arrived();
            }
        }

        private void rest() {
            creature.halt();
            if (resting > 0) {
                resting--;
            } else {
                wander();
            }
        }

        private void putOff() {
            steps.clear();
            stepTicks = 0;
            if (creature.coming != null) {
                creature.called = creature.coming;
                creature.coming = null;
            }
        }

        private void arrived() {
            if (!steps.isEmpty()) {
                return;
            }
            if (creature.coming != null) {
                creature.arrive(creature.coming);
                creature.coming = null;
                resting = AT_HATCH;
                return;
            }
            resting = REST_FROM + creature.random.nextInt(REST_TO - REST_FROM);
        }

        private void lookAtHatch() {
            if (creature.munching > 0 && creature.hatch != null) {
                creature.getLookControl().setLookAt(creature.hatch);
            }
        }

        private void comeToHatch(boolean feed) {
            steps.clear();
            stepTicks = 0;
            creature.turning = 0;
            if (!creature.facesHatch() && creature.turnAt != null) {
                steps.add(new Step(creature.turnAt));
                steps.add(new Step(null));
            }
            steps.add(new Step(creature.to));
            creature.coming = feed;
        }

        private void wander() {
            if (creature.turnAt != null && creature.random.nextFloat() < TURN_CHANCE) {
                steps.add(new Step(creature.turnAt));
                steps.add(new Step(null));
                return;
            }
            steps.add(new Step(creature.from.lerp(creature.to, creature.random.nextDouble())));
        }
    }
}
