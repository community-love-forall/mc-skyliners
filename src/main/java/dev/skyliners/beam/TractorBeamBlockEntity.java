package dev.skyliners.beam;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.Loaded;
import dev.skyliners.block.Mount;
import dev.skyliners.compat.SableFlight;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

public class TractorBeamBlockEntity extends BlockEntity {
    private static final Loaded<TractorBeamBlockEntity> LOADED = new Loaded<>(TractorBeamBlockEntity.class, true);
    public static final double RADIUS = 1.3;
    private static final double HOLD_RADIUS = 2.5;
    public static final double DOWN_REACH = 64;
    public static final double UP_REACH = 12;
    private static final double ARRIVE_GAP = 0.3;
    private static final double TOP_SLACK = 1;
    private static final double LANDED_WITHIN = 1;
    public static final double PAD_REACH = 16;
    private static final double ON_PAD = 0.55;
    private static final double PAD_HEADROOM = 0.6;
    private static final double RISE_SPEED = 0.3;
    private static final double SINK_SPEED = 0.15;
    private static final double CENTRE_PULL = 0.12;
    private static final int RISE_LEVITATION = 5;
    private static final int FLOAT_LEVITATION = 0;
    private static final int EFFECT_TICKS = 10;
    private static final int EFFECT_RENEWED_BELOW = 4;
    private static final int SAFE_FALL_TICKS = 200;
    private static final int LOOK_EVERY = 10;
    private static final int IDLE_LOOK_EVERY = 4;
    private static final double GROUND_STEP = 0.5;
    private static final int MOST_CARRIED = 16;
    private static final float SWITCH_VOLUME = 1.0F;
    private static final float RIDE_VOLUME = 0.9F;
    private static final int SPARKLES = 24;
    public static Consumer<TractorBeamBlockEntity> clientTicker = beam -> { };

    private enum Ride {
        RISING,
        HOLDING,
        SINKING,
        LANDED,
        ON_PAD
    }

    private record Shape(Vec3 foot, Vec3 top, Vec3 up, double length) {
    }

    private final Map<UUID, Ride> rides = new HashMap<>();
    @Nullable
    private BlockPos pad;
    private double length = -1;
    private boolean safeFoot;

    public TractorBeamBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.TRACTOR_BEAM_ENTITY.get(), pos, state);
    }

    public static List<TractorBeamBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    @Nullable
    public static TractorBeamBlockEntity nearest(Level level, BlockPos from) {
        return loaded(level).stream().filter(beam -> beam.getBlockPos().closerThan(from, PAD_REACH))
            .min(Comparator.comparingDouble(beam -> beam.getBlockPos().distSqr(from))).orElse(null);
    }

    public boolean lit() {
        return getBlockState().getValue(TractorBeamBlock.LIT);
    }

    public boolean shinesDown() {
        return getBlockState().getValue(TractorBeamBlock.MOUNT) == Mount.CEILING;
    }

    public Vec3 lens() {
        double out = shinesDown() ? -TractorBeamBlock.LENS_OUT : TractorBeamBlock.LENS_OUT;
        return Vec3.atCenterOf(worldPosition).add(0, out, 0);
    }

    public Vec3 way() {
        return new Vec3(0, shinesDown() ? -1 : 1, 0);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, TractorBeamBlockEntity beam) {
        if (level instanceof ServerLevel server && beam.lit()) {
            beam.carry(server);
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, TractorBeamBlockEntity beam) {
        clientTicker.accept(beam);
    }

    public void light(ServerLevel level, boolean on, @Nullable BlockPos padUsed) {
        if (on && !SkylinersConfig.FREIGHTER_TRACTOR_BEAM.get()) {
            refuse(level, worldPosition);
            return;
        }
        if (lit() == on) {
            return;
        }
        level.setBlock(worldPosition, getBlockState().setValue(TractorBeamBlock.LIT, on), Block.UPDATE_ALL);
        SoundEvent sound = on ? SkylinersRegistry.TRACTOR_BEAM_ON.get() : SkylinersRegistry.TRACTOR_BEAM_OFF.get();
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, SWITCH_VOLUME, 1.0F);
        if (on) {
            usePad(level, padUsed != null ? padUsed : nearestPad(level));
            length = -1;
        } else {
            letGoOfAll(level);
            usePad(level, null);
        }
    }

    private static void refuse(ServerLevel level, BlockPos at) {
        level.playSound(null, at, SkylinersRegistry.TRACTOR_BEAM_REFUSED.get(), SoundSource.BLOCKS, SWITCH_VOLUME, 1.0F);
    }

    private void usePad(ServerLevel level, @Nullable BlockPos next) {
        if (pad != null && !pad.equals(next) && !usedByAnother(level, pad)) {
            BeamPadBlock.show(level, pad, false);
        }
        pad = next;
        if (pad != null) {
            BeamPadBlock.show(level, pad, true);
        }
    }

    private boolean usedByAnother(Level level, BlockPos at) {
        return loaded(level).stream().anyMatch(beam -> beam != this && beam.lit() && at.equals(beam.pad));
    }

    @Nullable
    private BlockPos nearestPad(Level level) {
        return BeamPadBlockEntity.loaded(level).stream().map(BlockEntity::getBlockPos)
            .filter(at -> at.closerThan(worldPosition, PAD_REACH)).min(Comparator.comparingDouble(at -> at.distSqr(worldPosition)))
            .orElse(null);
    }

    private void carry(ServerLevel level) {
        if (!SkylinersConfig.FREIGHTER_TRACTOR_BEAM.get()) {
            light(level, false, null);
            return;
        }
        long now = level.getGameTime();
        if (length < 0 || now % LOOK_EVERY == 0) {
            look(level);
        }
        if (rides.isEmpty() && now % IDLE_LOOK_EVERY != 0) {
            return;
        }
        Shape beam = shape(level);
        Set<UUID> seen = new HashSet<>();
        for (Entity entity : riders(level, beam)) {
            seen.add(entity.getUUID());
            ride(level, entity, beam);
        }
        Vec3 padTop = padTop(level);
        if (padTop != null) {
            for (Entity entity : onPad(level, padTop)) {
                seen.add(entity.getUUID());
                stepOntoPad(level, entity, beam, padTop);
            }
        }
        forgetAllBut(level, seen);
    }

    private void look(ServerLevel level) {
        if (pad != null && !(level.getBlockEntity(pad) instanceof BeamPadBlockEntity)) {
            pad = null;
        }
        if (pad == null) {
            usePad(level, nearestPad(level));
        }
        if (shinesDown()) {
            measureDown(level);
        } else {
            length = UP_REACH;
            safeFoot = true;
        }
    }

    private void measureDown(ServerLevel level) {
        Vec3 from = SableFlight.toWorld(level, lens());
        Vec3 down = SableFlight.toWorld(level, lens().add(way())).subtract(from).normalize();
        for (double along = GROUND_STEP; along < DOWN_REACH; along += GROUND_STEP) {
            BlockPos at = BlockPos.containing(from.add(down.scale(along)));
            boolean loaded = level.isLoaded(at);
            FluidState fluid = level.getFluidState(at);
            if (!loaded || !fluid.isEmpty() || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                length = along - GROUND_STEP / 2;
                safeFoot = loaded && !fluid.is(FluidTags.LAVA);
                return;
            }
        }
        length = DOWN_REACH;
        safeFoot = false;
    }

    private Shape shape(ServerLevel level) {
        Vec3 from = SableFlight.toWorld(level, lens());
        Vec3 out = SableFlight.toWorld(level, lens().add(way())).subtract(from).normalize();
        Vec3 end = from.add(out.scale(length));
        return shinesDown() ? new Shape(end, from, out.reverse(), length) : new Shape(from, end, out, length);
    }

    private List<Entity> riders(ServerLevel level, Shape beam) {
        AABB round = new AABB(beam.foot(), beam.top()).inflate(HOLD_RADIUS, TOP_SLACK, HOLD_RADIUS);
        Comparator<Entity> order = Comparator.comparing((Entity entity) -> !rides.containsKey(entity.getUUID()))
            .thenComparingDouble(entity -> offMiddle(beam, entity.position()).lengthSqr());
        return level.getEntities((Entity) null, round, entity -> carries(entity) && standsIn(beam, entity)).stream()
            .sorted(order).limit(MOST_CARRIED).toList();
    }

    private boolean standsIn(Shape beam, Entity entity) {
        Vec3 feet = entity.position();
        double along = alongBeam(beam, feet);
        double reach = rides.containsKey(entity.getUUID()) ? HOLD_RADIUS : RADIUS;
        boolean alongIt = along >= -TOP_SLACK && along <= beam.length() + TOP_SLACK;
        return alongIt && offMiddle(beam, feet).lengthSqr() <= reach * reach;
    }

    private static double alongBeam(Shape beam, Vec3 at) {
        return at.subtract(beam.foot()).dot(beam.up());
    }

    private static Vec3 offMiddle(Shape beam, Vec3 at) {
        Vec3 from = at.subtract(beam.foot());
        return from.subtract(beam.up().scale(from.dot(beam.up())));
    }

    static boolean carries(Entity entity) {
        boolean free = entity.isAlive() && !entity.isPassenger() && !entity.isVehicle() && !entity.isSpectator();
        if (!free || SableFlight.inPlot(entity)) {
            return false;
        }
        if (entity instanceof ItemEntity || entity instanceof ExperienceOrb) {
            return true;
        }
        if (entity instanceof Player player) {
            return !player.getAbilities().flying && !player.isFallFlying();
        }
        return entity instanceof Mob mob && friendly(mob);
    }

    private static boolean friendly(Mob mob) {
        boolean harmed = mob instanceof Enemy || mob instanceof WaterAnimal || mob instanceof Axolotl
            || mob.getType().is(EntityTypeTags.AQUATIC);
        boolean kind = mob instanceof Animal || mob instanceof AbstractVillager || mob instanceof AbstractGolem || mob instanceof Allay;
        return kind && !harmed && !mob.getType().is(Tags.EntityTypes.BOSSES);
    }

    private void ride(ServerLevel level, Entity entity, Shape beam) {
        Ride ride = rides.get(entity.getUUID());
        if (ride == Ride.ON_PAD || ride == Ride.LANDED) {
            return;
        }
        if (ride == null) {
            ride = Ride.RISING;
            rides.put(entity.getUUID(), ride);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SkylinersRegistry.TRACTOR_BEAM_LIFT.get(),
                SoundSource.NEUTRAL, RIDE_VOLUME, pitchFor(entity));
        }
        double along = alongBeam(beam, entity.position());
        Vec3 off = offMiddle(beam, entity.position());
        entity.resetFallDistance();
        switch (ride) {
            case RISING -> rise(level, entity, along, off, beam);
            case HOLDING -> hold(entity, along, off, beam);
            case SINKING -> sink(entity, along, off);
            default -> { }
        }
    }

    private static float pitchFor(Entity entity) {
        return (float) Math.max(0.7, Math.min(1.4, 1.3 - 0.25 * entity.getBbHeight()));
    }

    private void rise(ServerLevel level, Entity entity, double along, Vec3 off, Shape beam) {
        if (along + entity.getBbHeight() < beam.length() - ARRIVE_GAP) {
            carryAt(entity, off, RISE_SPEED, RISE_LEVITATION);
            return;
        }
        Vec3 padTop = padTop(level);
        if (padTop != null && roomOnPad(level)) {
            arrive(level, entity, padTop);
        } else {
            rides.put(entity.getUUID(), Ride.HOLDING);
            hold(entity, along, off, beam);
        }
    }

    private static void hold(Entity entity, double along, Vec3 off, Shape beam) {
        if (!(entity instanceof Player player)) {
            carryAt(entity, off, 0, FLOAT_LEVITATION);
        } else if (along + entity.getBbHeight() < beam.length() - ARRIVE_GAP) {
            renew(player, MobEffects.LEVITATION, FLOAT_LEVITATION);
        } else {
            player.removeEffect(MobEffects.LEVITATION);
            renew(player, MobEffects.SLOW_FALLING, 0);
        }
    }

    private void sink(Entity entity, double along, Vec3 off) {
        if (entity.onGround() && along < LANDED_WITHIN) {
            rides.put(entity.getUUID(), Ride.LANDED);
            return;
        }
        if (entity instanceof Player player) {
            renew(player, MobEffects.SLOW_FALLING, 0);
            return;
        }
        carryAt(entity, off, -SINK_SPEED, 0);
    }

    private static void carryAt(Entity entity, Vec3 off, double speed, int levitation) {
        if (entity instanceof Player player) {
            renew(player, MobEffects.LEVITATION, levitation);
            return;
        }
        double fall = entity instanceof LivingEntity ? 0 : entity.getGravity();
        entity.setDeltaMovement(-off.x * CENTRE_PULL, speed + fall, -off.z * CENTRE_PULL);
        entity.hurtMarked = true;
    }

    private static void renew(Player player, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance had = player.getEffect(effect);
        if (had == null || had.getAmplifier() != amplifier || had.getDuration() < EFFECT_RENEWED_BELOW) {
            player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, amplifier, true, false, false));
        }
    }

    @Nullable
    private Vec3 padTop(ServerLevel level) {
        return pad == null ? null : SableFlight.toWorld(level, Vec3.atBottomCenterOf(pad.above()));
    }

    private boolean roomOnPad(ServerLevel level) {
        return pad != null && level.getBlockState(pad.above()).getCollisionShape(level, pad.above()).isEmpty()
            && level.getBlockState(pad.above(2)).getCollisionShape(level, pad.above(2)).isEmpty();
    }

    private void arrive(ServerLevel level, Entity entity, Vec3 padTop) {
        rides.put(entity.getUUID(), Ride.ON_PAD);
        moveTo(entity, padTop);
        level.playSound(null, pad, SkylinersRegistry.TRACTOR_BEAM_ARRIVE.get(), SoundSource.NEUTRAL, RIDE_VOLUME, pitchFor(entity));
        sparkle(level, padTop, entity.getBbHeight());
    }

    private List<Entity> onPad(ServerLevel level, Vec3 padTop) {
        AABB over = new AABB(padTop, padTop).inflate(ON_PAD, 0, ON_PAD).expandTowards(0, PAD_HEADROOM, 0).move(0, -0.2, 0);
        return level.getEntities((Entity) null, over,
            entity -> carries(entity) && entity.position().subtract(padTop).horizontalDistance() <= ON_PAD);
    }

    private void stepOntoPad(ServerLevel level, Entity entity, Shape beam, Vec3 padTop) {
        if (rides.containsKey(entity.getUUID())) {
            return;
        }
        if (!safeFoot) {
            rides.put(entity.getUUID(), Ride.ON_PAD);
            refuse(level, pad);
            return;
        }
        double from = Math.max(0, beam.length() - ARRIVE_GAP - entity.getBbHeight());
        rides.put(entity.getUUID(), Ride.SINKING);
        level.playSound(null, pad, SkylinersRegistry.TRACTOR_BEAM_DROP.get(), SoundSource.NEUTRAL, RIDE_VOLUME, pitchFor(entity));
        sparkle(level, padTop, entity.getBbHeight());
        moveTo(entity, beam.foot().add(beam.up().scale(from)));
        if (entity instanceof LivingEntity living) {
            SableFlight.letGo(living);
        }
    }

    private static void moveTo(Entity entity, Vec3 at) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
        if (entity instanceof Player player) {
            player.removeEffect(MobEffects.LEVITATION);
        }
        entity.teleportTo(at.x, at.y, at.z);
        entity.hurtMarked = true;
    }

    private static void sparkle(ServerLevel level, Vec3 at, double tall) {
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + tall / 2, at.z, SPARKLES, 0.35, tall / 2, 0.35, 0.02);
    }

    private void forgetAllBut(ServerLevel level, Set<UUID> seen) {
        List<UUID> gone = rides.keySet().stream().filter(id -> !seen.contains(id)).toList();
        for (UUID id : gone) {
            letGo(level, id, rides.remove(id));
        }
    }

    private static void letGo(ServerLevel level, UUID id, Ride ride) {
        boolean carried = ride == Ride.RISING || ride == Ride.HOLDING || ride == Ride.SINKING;
        if (carried && level.getEntity(id) instanceof LivingEntity living) {
            living.removeEffect(MobEffects.LEVITATION);
            living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SAFE_FALL_TICKS, 0, true, false, true));
            living.resetFallDistance();
        }
    }

    private void letGoOfAll(ServerLevel level) {
        rides.forEach((id, ride) -> letGo(level, id, ride));
        rides.clear();
    }

    void goneWhileLit(ServerLevel level) {
        letGoOfAll(level);
        usePad(level, null);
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
}
