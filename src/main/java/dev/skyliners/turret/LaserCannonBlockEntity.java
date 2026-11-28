package dev.skyliners.turret;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LaserBolt;
import dev.skyliners.block.Loaded;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.ShipHits;
import dev.skyliners.item.LaserFire;
import dev.skyliners.spaceweather.SpaceRocks;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LaserCannonBlockEntity extends BlockEntity {
    private static final Loaded<LaserCannonBlockEntity> LOADED = new Loaded<>(LaserCannonBlockEntity.class, true);
    public static final double GUNNER_REACH = 4;
    public static final float LOWEST = 15;
    private static final float HIGHEST = 88;
    public static final double PIVOT_UP = 1.19;
    public static final double BARREL = 1.9;
    public static final double BARRELS_APART = 0.28;
    public static final int REACH_BLOCKS = 2;
    private static final double SIGHT_UP = 1.1;
    private static final double SIGHT_BACK = 0.3;
    private static final int BOLT_EVERY = 5;
    private static final int TRIGGER_LAPSES = 10;
    public static final int MOST_HEAT = 20;
    private static final int COOLS_AFTER = 10;
    private static final double COOL_STEP = 2;
    private static final int RESTED_TOLD = 1000;
    public static final double RANGE = 64;
    public static final double ROCK_REACH = 256;
    public static final int ROCK_LOCK_HOLDS = 30;
    private static final float DAMAGE = 6;
    private static final double BOLTS_SEEN = 160;
    private static final int AIM_SENT_EVERY = 4;
    private static final float AIM_SENT_FROM = 1;
    private static final float SWING_FASTEST = 20;
    private static final float SWING_GATHER = 3;
    private static final float SHOT_VOLUME = 1.4F;
    private static final float OVERHEAT_VOLUME = 0.8F;
    private static final float VOICE_VOLUME = 0.8F;
    public static final int ROCKETS = 4;
    public static final double POD_OUT = 0.64;
    public static final double TUBE_UP = 0.09;
    public static final double POD_MOUTH = 0.55;
    private static final double LAUNCHED_AHEAD = 0.3;
    private static final double CONVERGE_FROM = 4;
    private static final int LAUNCH_EVERY = 6;
    private static final int LOADS_AFTER = 20;
    private static final int LOAD_EVERY = 35;
    private static final float LAUNCH_VOLUME = 2.0F;
    private static final float LOAD_VOLUME = 0.7F;
    private static final double TICKS_A_SECOND = 20;

    private float yaw;
    private float pitch;
    private float toldYaw;
    private float toldPitch;
    private boolean toldHeld;
    private long toldAt;
    private boolean owed;
    @Nullable
    private Player gunner;
    private boolean triggerHeld;
    private long heardAt;
    private long lastBolt;
    private boolean leftBarrel;
    private boolean rocketTriggerHeld;
    private boolean rocketPressed;
    @Nullable
    private Vec3 sighted;
    @Nullable
    private Entity lockedOn;
    @Nullable
    private SpaceRocks.Target lockedRock;
    private long lockedRockAt;
    private int rockets = ROCKETS;
    private long lastLaunch;
    private long lastLoad;
    private boolean pods;
    private int loadingFor;
    private double heat;
    private boolean overheated;
    private boolean held;
    private int rested = RESTED_TOLD;
    private int sinceTold;
    private final HeavyTurn shownYaw = new HeavyTurn(SWING_FASTEST, SWING_GATHER, true);
    private final HeavyTurn shownPitch = new HeavyTurn(SWING_FASTEST, SWING_GATHER, false);
    private boolean drawn;
    @Nullable
    private Collision collision;

    public static Consumer<LaserCannonBlockEntity> clientTicker = cannon -> { };
    public static Supplier<Sighting> clientSighting = () -> null;

    public record Sighting(Vec3 eye, Vec3 look, boolean lockedOn, int rockets, float loading) {
    }

    public LaserCannonBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LASER_CANNON_ENTITY.get(), pos, state);
        yaw = bowYaw(state);
        toldYaw = yaw;
    }

    public static List<LaserCannonBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public static boolean reaches(Level level, BlockPos low, BlockPos high) {
        return LOADED.anyNear(level, low, high, REACH_BLOCKS);
    }

    static void trigger(ServerPlayer player, boolean held, boolean rockets) {
        for (LaserCannonBlockEntity cannon : LOADED.in(player.serverLevel())) {
            if (cannon.gunner == player) {
                cannon.triggerHeld = held;
                cannon.rocketPressed |= rockets && !cannon.rocketTriggerHeld;
                cannon.rocketTriggerHeld = rockets;
                cannon.heardAt = player.serverLevel().getGameTime();
            }
        }
    }

    private static float bowYaw(BlockState state) {
        return state.hasProperty(LaserCannonBlock.FACING) ? state.getValue(LaserCannonBlock.FACING).toYRot() : 0;
    }

    public float bowYaw() {
        return bowYaw(getBlockState());
    }

    void serverTick(ServerLevel level) {
        Player seated = seatedAt(level);
        if (seated != null && seated != gunner) {
            level.playSound(null, worldPosition, SkylinersRegistry.FREIGHTER_COMPUTER_TURRET_READY.get(), SoundSource.BLOCKS, VOICE_VOLUME, 1.0F);
        }
        gunner = seated;
        load(level);
        if (gunner == null) {
            letGo();
        } else {
            aimAt(level, gunner);
            fire(level);
            launch(level);
        }
        tell(level);
    }

    private void letGo() {
        triggerHeld = false;
        rocketTriggerHeld = false;
        rocketPressed = false;
        sighted = null;
        lockedOn = null;
        lockedRock = null;
    }

    @Nullable
    private Player seatedAt(ServerLevel level) {
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        for (Player player : level.players()) {
            boolean near = middle.distanceTo(SableFlight.toPlot(level, worldPosition, player.getEyePosition(), false)) <= GUNNER_REACH;
            if (near && player.isPassenger() && !player.isSpectator()) {
                return player;
            }
        }
        return null;
    }

    private void aimAt(ServerLevel level, Player gunner) {
        Vec3 look = gunner.getLookAngle();
        Vec3 sight = SableFlight.toWorld(level, sight(gunner.getYRot(), gunner.getXRot()));
        HitResult seen = LaserFire.trace(level, gunner, sight, look, RANGE, notAboard());
        SpaceRocks.Hit rock = SpaceRocks.along(level, sight, look, rockReach(seen, sight));
        Vec3 target = rock != null ? rock.at() : seen.getType() == HitResult.Type.MISS ? sight.add(look.scale(ROCK_REACH)) : seen.getLocation();
        sighted = target;
        lockedOn = rock == null && seen instanceof EntityHitResult hit && hit.getEntity() instanceof Enemy && hit.getEntity().isAlive() ? hit.getEntity()
            : null;
        lockRock(level, rock);
        Vec3 pivot = SableFlight.toWorld(level, pivot());
        Vec3 way = SableFlight.turnToPlot(level, worldPosition, target.subtract(pivot)).normalize();
        yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float wanted = (float) Math.toDegrees(Math.asin(Mth.clamp(way.y, -1, 1)));
        pitch = Mth.clamp(wanted, -LOWEST, HIGHEST);
        held = wanted < -LOWEST || intoHer(level, gunner);
    }

    private void lockRock(ServerLevel level, @Nullable SpaceRocks.Hit rock) {
        long now = level.getGameTime();
        if (rock != null) {
            lockedRock = rock.target();
            lockedRockAt = now;
        } else if (lockedRock != null && (now - lockedRockAt > ROCK_LOCK_HOLDS || lockedRock.centre(level) == null)) {
            lockedRock = null;
        }
    }

    private static double rockReach(HitResult met, Vec3 from) {
        return met.getType() == HitResult.Type.MISS ? ROCK_REACH : met.getLocation().distanceTo(from);
    }

    private Predicate<Entity> notAboard() {
        return entity -> !Aboard.isAboard(entity, this);
    }

    private boolean intoHer(ServerLevel level, Player gunner) {
        UUID her = SableFlight.bodyAt(level, worldPosition);
        if (her == null) {
            return false;
        }
        Vec3 muzzles = pivot().add(way(yaw, pitch).scale(BARREL));
        Vec3 from = SableFlight.toWorld(level, muzzles);
        Vec3 far = SableFlight.toWorld(level, muzzles.add(way(yaw, pitch).scale(RANGE)));
        BlockHitResult met = level.clip(new ClipContext(from, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, gunner));
        return met.getType() == HitResult.Type.BLOCK && her.equals(SableFlight.bodyAt(level, met.getBlockPos()));
    }

    private Vec3 pivot() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, PIVOT_UP, 0);
    }

    public Vec3 sight(float yRot, float xRot) {
        return pivot().add(sightUp(yRot, xRot).scale(SIGHT_UP)).subtract(Vec3.directionFromRotation(xRot, yRot).scale(SIGHT_BACK));
    }

    public static Vec3 sightUp(float yRot, float xRot) {
        double turn = Math.toRadians(yRot);
        double up = Math.toRadians(-xRot);
        return new Vec3(Math.sin(turn) * Math.sin(up), Math.cos(up), -Math.cos(turn) * Math.sin(up));
    }

    private void fire(ServerLevel level) {
        long now = level.getGameTime();
        if (overheated && heatAfter(heat, now - lastBolt) <= 0) {
            overheated = false;
        }
        boolean pulled = triggerHeld && now - heardAt <= TRIGGER_LAPSES && SkylinersConfig.FREIGHTER_TURRETS.get();
        if (!pulled || overheated || held || now - lastBolt < BOLT_EVERY) {
            return;
        }
        heat = heatAfter(heat, now - lastBolt) + 1;
        lastBolt = now;
        owed = true;
        bolt(level);
        if (heat >= MOST_HEAT) {
            overheated = true;
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, OVERHEAT_VOLUME, 0.8F);
        }
    }

    private static double heatAfter(double heat, double rested) {
        return Math.max(0, heat - Math.max(0, rested - COOLS_AFTER) / COOL_STEP);
    }

    private void bolt(ServerLevel level) {
        Vec3 way = way(yaw, pitch);
        Vec3 across = way.cross(new Vec3(0, 1, 0)).normalize().scale(leftBarrel ? -BARRELS_APART : BARRELS_APART);
        leftBarrel = !leftBarrel;
        Vec3 muzzle = pivot().add(way.scale(BARREL)).add(across);
        Vec3 from = SableFlight.toWorld(level, muzzle);
        Vec3 along = SableFlight.toWorld(level, muzzle.add(way)).subtract(from);
        HitResult hit = LaserFire.trace(level, gunner, from, along, SpaceRocks.flying(level) ? ROCK_REACH : RANGE, notAboard());
        LaserFire.strike(level, gunner, from, hit, DAMAGE, LaserBolt.RED, BOLTS_SEEN);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            ShipHits.struck(level, block.getBlockPos(), hit.getLocation(), along, ShipHits.Shot.BOLT, SableFlight.bodyAt(level, worldPosition));
            SpaceRocks.breakBlock(level, block.getBlockPos(), hit.getLocation(), along);
        }
        TurretBlast.throwStruck(level, gunner, hit, along, notAboard(), DAMAGE);
        if (SkylinersConfig.FREIGHTER_TURRET_BLASTS.get()) {
            TurretBlast.at(level, gunner, from, hit, notAboard());
        }
        shotHeard(level, from);
    }

    private static void shotHeard(ServerLevel level, Vec3 from) {
        level.playSound(null, from.x, from.y, from.z, SkylinersRegistry.BALL_TURRET_SHOT.get(), SoundSource.BLOCKS, SHOT_VOLUME,
            0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    public static Vec3 way(float yaw, float pitch) {
        double turn = Math.toRadians(yaw);
        double tilt = Math.toRadians(pitch);
        return new Vec3(-Math.sin(turn) * Math.cos(tilt), Math.sin(tilt), Math.cos(turn) * Math.cos(tilt));
    }

    private void launch(ServerLevel level) {
        long now = level.getGameTime();
        boolean pulled = rocketPressed || rocketTriggerHeld && now - heardAt <= TRIGGER_LAPSES;
        if (!pulled || !SkylinersConfig.FREIGHTER_ROCKETS.get() || held || rockets == 0) {
            rocketPressed = false;
            return;
        }
        if (now - lastLaunch < LAUNCH_EVERY) {
            return;
        }
        rocketPressed = false;
        int tube = ROCKETS - rockets;
        Vec3 mouth = pivot().add(tilted(yaw, pitch, tubeAcross(tube), tubeUp(tube), POD_MOUTH + LAUNCHED_AHEAD));
        Vec3 from = SableFlight.toWorld(level, mouth);
        Vec3 along = SableFlight.toWorld(level, mouth.add(way(yaw, pitch))).subtract(from);
        Vec3 flight = sighted != null && sighted.distanceTo(from) > CONVERGE_FROM ? sighted.subtract(from) : along;
        Vec3 drift = SableFlight.velocity(level, mouth).scale(1 / TICKS_A_SECOND);
        CannonRocket.launch(level, this, gunner, from, flight, drift, lockedOn, lockedRock);
        rockets--;
        lastLaunch = now;
        owed = true;
        level.playSound(null, from.x, from.y, from.z, SkylinersRegistry.CANNON_ROCKET_LAUNCH.get(), SoundSource.BLOCKS, LAUNCH_VOLUME,
            0.95F + level.getRandom().nextFloat() * 0.1F);
    }

    private void load(ServerLevel level) {
        if (rockets >= ROCKETS || level.getGameTime() < loadingSince() + LOAD_EVERY) {
            return;
        }
        rockets++;
        lastLoad = level.getGameTime();
        owed = true;
        level.playSound(null, worldPosition, SkylinersRegistry.CANNON_ROCKET_LOAD.get(), SoundSource.BLOCKS, LOAD_VOLUME, 1.0F);
    }

    private long loadingSince() {
        return Math.max(lastLaunch + LOADS_AFTER, lastLoad);
    }

    public static double tubeAcross(int tube) {
        return tube % 2 == 0 ? -POD_OUT : POD_OUT;
    }

    public static double tubeUp(int tube) {
        return tube < 2 ? TUBE_UP : -TUBE_UP;
    }

    public static Vec3 tilted(float yaw, float pitch, double across, double up, double along) {
        double turn = Math.toRadians(yaw);
        double tilt = Math.toRadians(pitch);
        double y = up * Math.cos(tilt) + along * Math.sin(tilt);
        double ahead = along * Math.cos(tilt) - up * Math.sin(tilt);
        return new Vec3(across * Math.cos(turn) - ahead * Math.sin(turn), y, across * Math.sin(turn) + ahead * Math.cos(turn));
    }

    private void tell(ServerLevel level) {
        long now = level.getGameTime();
        boolean moved = Math.abs(Mth.wrapDegrees(yaw - toldYaw)) >= AIM_SENT_FROM || Math.abs(pitch - toldPitch) >= AIM_SENT_FROM;
        if (owed || (moved || held != toldHeld) && now - toldAt >= AIM_SENT_EVERY) {
            toldYaw = yaw;
            toldPitch = pitch;
            toldHeld = held;
            toldAt = now;
            owed = false;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    void clientTick() {
        if (!drawn) {
            shownYaw.snap(yaw);
            shownPitch.snap(pitch);
            drawn = true;
        }
        shownYaw.tick();
        shownPitch.tick();
        shownYaw.toward(yaw);
        shownPitch.toward(pitch);
        sinceTold++;
        clientTicker.accept(this);
    }

    public float swing() {
        return Math.abs(shownYaw.at(1) - shownYaw.at(0)) + Math.abs(shownPitch.at(1) - shownPitch.at(0));
    }

    public float shownYaw(float partialTick) {
        return shownYaw.at(partialTick);
    }

    public float shownPitch(float partialTick) {
        return shownPitch.at(partialTick);
    }

    VoxelShape collision() {
        boolean client = level != null && level.isClientSide;
        int yawNow = Math.round(client && drawn ? shownYaw.at(1) : yaw);
        int pitchNow = Math.round(client && drawn ? shownPitch.at(1) : pitch);
        boolean podsNow = client ? pods : SkylinersConfig.FREIGHTER_ROCKETS.get();
        Collision last = collision;
        if (last != null && last.yaw() == yawNow && last.pitch() == pitchNow && last.pods() == podsNow) {
            return last.shape();
        }
        VoxelShape shape = Shapes.or(LaserCannonBlock.SHAPE, SwivelShape.of(yawNow, pitchNow, podsNow));
        collision = new Collision(yawNow, pitchNow, podsNow, shape);
        return shape;
    }

    private record Collision(int yaw, int pitch, boolean pods, VoxelShape shape) {
    }

    public float heat(float partialTick) {
        return (float) (heatAfter(heat, rested + sinceTold + partialTick) / MOST_HEAT);
    }

    public float sinceBolt(float partialTick) {
        return rested + sinceTold + partialTick;
    }

    public int lastBarrel() {
        return leftBarrel ? -1 : 1;
    }

    public boolean overheated(float partialTick) {
        return overheated && heat(partialTick) > 0;
    }

    public boolean held() {
        return held;
    }

    public boolean pods() {
        return pods;
    }

    public int rockets() {
        return rockets;
    }

    public boolean tubeLoaded(int tube) {
        return tube >= ROCKETS - rockets;
    }

    public float loading(float partialTick) {
        return rockets >= ROCKETS ? 0 : Mth.clamp((loadingFor + sinceTold + partialTick) / LOAD_EVERY, 0, 1);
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
        gunner = null;
        letGo();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
        gunner = null;
        letGo();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Pitch", pitch);
        tag.putFloat("Heat", (float) heat);
        long now = level == null ? lastBolt : level.getGameTime();
        tag.putInt("Rested", (int) Mth.clamp(now - lastBolt, 0, RESTED_TOLD));
        tag.putBoolean("Overheated", overheated);
        tag.putBoolean("LeftNext", leftBarrel);
        tag.putBoolean("Held", held);
        tag.putBoolean("Pods", SkylinersConfig.FREIGHTER_ROCKETS.get());
        tag.putInt("Rockets", rockets);
        tag.putInt("Loading", (int) Mth.clamp(now - loadingSince(), -LOADS_AFTER, LOAD_EVERY));
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        yaw = tag.contains("Yaw") ? tag.getFloat("Yaw") : bowYaw();
        pitch = Mth.clamp(tag.getFloat("Pitch"), -LOWEST, HIGHEST);
        heat = Mth.clamp(tag.getFloat("Heat"), 0, MOST_HEAT);
        rested = tag.contains("Rested") ? tag.getInt("Rested") : RESTED_TOLD;
        sinceTold = 0;
        overheated = tag.getBoolean("Overheated");
        leftBarrel = tag.getBoolean("LeftNext");
        held = tag.getBoolean("Held");
        pods = tag.getBoolean("Pods");
        rockets = tag.contains("Rockets") ? Mth.clamp(tag.getInt("Rockets"), 0, ROCKETS) : ROCKETS;
        loadingFor = tag.getInt("Loading");
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
