package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public class LaserTurretBlockEntity extends BlockEntity {
    public static final int DEPLOY_TICKS = 20;
    private static final double MIN_SPEED = 2;
    private static final int MOB_LOOK_TICKS = 10;
    private static final double MOBS_ROUND = 32;
    private static final int HOLD_LOOK_TICKS = 10;
    private static final float DAMAGE = 9;
    private static final int BITE = 1;
    private static final double BOLTS_SEEN = 160;
    private static final float HISS_VOLUME = 2.0F;
    private static final double HOLD_BELOW = 15;
    private static final double CLEAR_ABOVE = 25;
    private static final double ABOVE_WHEELS = 0.5;
    private static final int WHEELS_ACROSS = 16;
    private static final double TIRES_BELOW = 1;
    private static final int GROUND_ABOVE = 2;
    private static final int GROUND_BELOW = 8;
    private static final double MUZZLE_DROP = 0.6;
    private static final double MUZZLE_FORWARD = 0.5;

    private boolean armed;
    private boolean holding = true;
    private int deployed;
    private final LaserAim aim = new LaserAim();
    private final LaserRing ring = new LaserRing();
    private boolean low = true;
    private boolean outlined;
    private List<Tire> tires = List.of();
    @Nullable
    private LivingEntity quarry;

    public LaserTurretBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LASER_TURRET_ENTITY.get(), pos, state);
    }

    public void arm(ServerLevel level, boolean on) {
        if (armed == on) {
            return;
        }
        armed = on;
        outlined = false;
        quarry = null;
        aim.forget();
        ring.forget();
        level.playSound(null, worldPosition, SkylinersRegistry.LASER_CHARGE.get(), SoundSource.BLOCKS, HISS_VOLUME, on ? 1.0F : 0.7F);
        changed();
    }

    public boolean armed() {
        return armed;
    }

    public boolean holding() {
        return holding;
    }

    public float deployed(float partialTick) {
        boolean moving = armed ? deployed < DEPLOY_TICKS : deployed > 0;
        float between = moving ? (armed ? partialTick : -partialTick) : 0;
        return Math.clamp((deployed + between) / DEPLOY_TICKS, 0, 1);
    }

    private void deploy() {
        deployed = Math.clamp(deployed + (armed ? 1 : -1), 0, DEPLOY_TICKS);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, LaserTurretBlockEntity turret) {
        turret.deploy();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LaserTurretBlockEntity turret) {
        turret.deploy();
        if (level instanceof ServerLevel serverLevel && turret.armed && turret.deployed == DEPLOY_TICKS && SkylinersConfig.LASER_PATH_CLEARER.get()) {
            turret.fly(serverLevel);
        }
    }

    private void fly(ServerLevel level) {
        SableFlight.State state = SableFlight.read(this, nose());
        boolean justArmed = !outlined;
        if (state == null || !outline(level)) {
            return;
        }
        Vec3 muzzle = muzzle(level);
        if (justArmed || onBeat(level, HOLD_LOOK_TICKS)) {
            watchHold(level, muzzle);
        }
        Vec3 path = state.velocity().length() > MIN_SPEED ? state.velocity().normalize() : state.nose();
        LaserLook.Lookout look = new LaserLook.Lookout(muzzle, path, state.right(), state.up(), SkylinersConfig.LASER_RANGE.get());
        if (clearing(level)) {
            (low && level.getGameTime() % 2 == 0 ? ring : aim).sweep(level, look);
        }
        if (onBeat(level, MOB_LOOK_TICKS)) {
            quarry = quarry(level, look);
        }
        if (onBeat(level, 20 / SkylinersConfig.LASER_BOLTS_PER_SECOND.get())) {
            fire(level, look);
        }
    }

    private boolean onBeat(Level level, int every) {
        return Math.floorMod(level.getGameTime() + worldPosition.hashCode(), every) == 0;
    }

    private boolean clearing(ServerLevel level) {
        return !holding && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private void watchHold(ServerLevel level, Vec3 muzzle) {
        BlockPos under = BlockPos.containing(muzzle);
        double ground = level.hasChunkAt(under) ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, under.getX(), under.getZ()) : muzzle.y;
        low = muzzle.y - ground < (holding ? CLEAR_ABOVE : HOLD_BELOW);
        if (!low) {
            ring.forget();
        }
        boolean hold = low && !enginesRunning();
        if (hold != holding) {
            holding = hold;
            aim.forget();
            ring.forget();
            changed();
        }
    }

    private boolean enginesRunning() {
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.shipOf(this);
        return autopilot != null && autopilot.enginesRunning();
    }

    private boolean outline(ServerLevel level) {
        if (!outlined) {
            BoundingBox blocks = SableFlight.blocks(level, Vec3.atCenterOf(worldPosition));
            if (blocks == null) {
                return false;
            }
            aim.outline(blocks, worldPosition, nose(), worldPosition.getY() - MUZZLE_DROP);
            ring.outline(blocks, worldPosition, nose(), worldPosition.getY() - MUZZLE_DROP);
            tires = tires(level, blocks);
            outlined = true;
        }
        return true;
    }

    private record Tire(double ahead, double right, double up) {
    }

    private List<Tire> tires(ServerLevel level, BoundingBox blocks) {
        Direction nose = nose();
        Direction across = nose.getClockWise();
        double up = blocks.minY() - TIRES_BELOW - (worldPosition.getY() - MUZZLE_DROP);
        int middleX = (blocks.minX() + blocks.maxX()) / 2;
        int middleZ = (blocks.minZ() + blocks.maxZ()) / 2;
        int outX = across.getAxis() == Direction.Axis.X ? WHEELS_ACROSS : blocks.maxX() - middleX + 1;
        int outZ = across.getAxis() == Direction.Axis.Z ? WHEELS_ACROSS : blocks.maxZ() - middleZ + 1;
        List<Tire> found = new ArrayList<>();
        for (BlockPos at : BlockPos.betweenClosed(middleX - outX, blocks.minY(), middleZ - outZ, middleX + outX, blocks.minY(), middleZ + outZ)) {
            if (!level.getBlockState(at).isAir()) {
                int x = at.getX() - worldPosition.getX();
                int z = at.getZ() - worldPosition.getZ();
                found.add(new Tire(x * nose.getStepX() + z * nose.getStepZ() - MUZZLE_FORWARD, x * across.getStepX() + z * across.getStepZ(), up));
            }
        }
        return found.isEmpty() ? List.of(new Tire(0, 0, up)) : List.copyOf(found);
    }

    private double ground(ServerLevel level, LaserLook.Lookout look) {
        Vec3 nose = look.up().cross(look.right());
        Vec3 lowest = tires.stream()
            .map(tire -> look.muzzle().add(nose.scale(tire.ahead())).add(look.right().scale(tire.right())).add(look.up().scale(tire.up())))
            .min(Comparator.comparingDouble(Vec3::y))
            .orElse(look.muzzle());
        BlockPos under = BlockPos.containing(lowest);
        if (!level.hasChunkAt(under)) {
            return lowest.y;
        }
        for (BlockPos at = under.above(GROUND_ABOVE); at.getY() >= under.getY() - GROUND_BELOW; at = at.below()) {
            VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
            if (!shape.isEmpty()) {
                return at.getY() + shape.max(Direction.Axis.Y);
            }
        }
        return lowest.y;
    }

    private void fire(ServerLevel level, LaserLook.Lookout look) {
        if (quarry != null && quarry.isAlive() && inWay(quarry, look)) {
            Vec3 struck = quarry.getBoundingBox().getCenter();
            quarry.hurt(laser(level), DAMAGE);
            bolt(level, look.muzzle(), struck);
            return;
        }
        if (!clearing(level)) {
            return;
        }
        double floor = ground(level, look) + ABOVE_WHEELS;
        if (!cut(level, aim, look, floor) && low) {
            cut(level, ring, look, floor);
        }
    }

    private boolean cut(ServerLevel level, LaserLook way, LaserLook.Lookout look, double floor) {
        for (BlockPos obstacle = way.next(level); obstacle != null; obstacle = way.next(level)) {
            if (vaporise(level, obstacle, floor)) {
                way.spread(level, obstacle, look, floor);
                bolt(level, look.muzzle(), Vec3.atCenterOf(obstacle));
                return true;
            }
        }
        return false;
    }

    private void bolt(ServerLevel level, Vec3 muzzle, Vec3 struck) {
        PacketDistributor.sendToPlayersNear(level, null, muzzle.x, muzzle.y, muzzle.z, BOLTS_SEEN, new LaserBolt(muzzle, struck, LaserBolt.RED));
        level.playSound(null, worldPosition, SkylinersRegistry.LASER_HISS.get(), SoundSource.BLOCKS, HISS_VOLUME, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }

    private static boolean vaporise(ServerLevel level, BlockPos struck, double floor) {
        if (!mayVaporise(level, struck, floor)) {
            return false;
        }
        level.destroyBlock(struck, false);
        for (BlockPos around : BlockPos.betweenClosed(struck.offset(-BITE, -BITE, -BITE), struck.offset(BITE, BITE, BITE))) {
            if (!around.equals(struck) && mayVaporise(level, around, floor)) {
                level.removeBlock(around, false);
            }
        }
        return true;
    }

    private static boolean mayVaporise(ServerLevel level, BlockPos pos, double floor) {
        BlockState state = level.getBlockState(pos);
        boolean solid = !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0;
        if (pos.getY() + 1 <= floor || !solid || state.hasBlockEntity()) {
            return false;
        }
        if (SableFlight.aboard(level, Vec3.atCenterOf(pos))) {
            return false;
        }
        return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, FakePlayerFactory.getMinecraft(level))).isCanceled();
    }

    @Nullable
    private LivingEntity quarry(ServerLevel level, LaserLook.Lookout look) {
        AABB around = low
            ? new AABB(look.muzzle(), look.muzzle()).inflate(MOBS_ROUND, aim.reach(), MOBS_ROUND)
            : new AABB(look.muzzle(), look.muzzle().add(look.path().scale(look.range()))).inflate(aim.reach());
        return level.getEntitiesOfClass(LivingEntity.class, around, entity -> hostile(entity) && inWay(entity, look))
            .stream()
            .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(look.muzzle())))
            .orElse(null);
    }

    private boolean inWay(LivingEntity entity, LaserLook.Lookout look) {
        Vec3 feet = entity.position();
        Vec3 head = feet.add(0, entity.getBbHeight(), 0);
        boolean ahead = aim.inWay(look, feet) || aim.inWay(look, head);
        return ahead || low && (ring.inWay(look, feet) || ring.inWay(look, head));
    }

    private boolean hostile(LivingEntity entity) {
        return entity instanceof Enemy && entity.isAlive() && !Aboard.isAboard(entity, this) && SableFlight.ridden(entity) == null
            && !SableFlight.inPlot(entity);
    }

    private static DamageSource laser(ServerLevel level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SkylinersRegistry.LASER_DAMAGE));
    }

    private Vec3 muzzle(Level level) {
        return SableFlight.toWorld(level, muzzle(worldPosition, nose()));
    }

    public static Vec3 muzzle(BlockPos turret, Direction nose) {
        return Vec3.atCenterOf(turret).add(nose.getStepX() * MUZZLE_FORWARD, -MUZZLE_DROP - 0.5, nose.getStepZ() * MUZZLE_FORWARD);
    }

    private Direction nose() {
        return getBlockState().getValue(LaserTurretBlock.FACING);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Armed", armed);
        tag.putBoolean("Holding", holding);
        tag.putInt("Deployed", deployed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        armed = tag.getBoolean("Armed");
        holding = !tag.contains("Holding") || tag.getBoolean("Holding");
        deployed = tag.getInt("Deployed");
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
