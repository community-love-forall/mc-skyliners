package dev.skyliners.compat;

import dev.skyliners.Aboard;
import dev.skyliners.Skyliners;
import dev.skyliners.block.AirstairStepBlock;
import dev.skyliners.block.Nearby;
import dev.skyliners.block.RampDeckBlock;
import dev.skyliners.block.RampPlateBlock;
import dev.skyliners.block.RoverPlatformBlock;
import dev.skyliners.block.SlideStepBlock;
import dev.skyliners.block.SpaceRockBlock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.SableConfig;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.block.BlockSubLevelLiftProvider;
import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.api.sublevel.ticket.SubLevelLoadingTicketType;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.neoforge.event.ForgeSableSubLevelContainerReadyEvent;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Unit;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class SableFlight {
    private static final boolean SABLE = ModList.get().isLoaded("sable");
    private static final double DEFAULT_GRAVITY = 11;
    private static final double LET_GO_MARGIN = 4;

    private SableFlight() {
    }

    public record State(Vec3 position, Vec3 nose, Vec3 right, Vec3 up, Vec3 velocity, double gravity, double air) {
        public double pitch() {
            return Math.toDegrees(Math.asin(Math.clamp(nose.y, -1, 1)));
        }

        public double roll() {
            return Math.toDegrees(Math.atan2(-right.y, up.y));
        }

        public double heading() {
            return Math.toDegrees(Math.atan2(-nose.x, nose.z));
        }

        public double flightPath() {
            double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
            return horizontal < 1e-3 && Math.abs(velocity.y) < 1e-3 ? 0 : Math.toDegrees(Math.atan2(velocity.y, horizontal));
        }

        public double airspeed() {
            return velocity.dot(nose);
        }

        public double apex() {
            double climb = Math.max(velocity.y, 0);
            return gravity > 0 ? position.y + climb * climb / (2 * gravity) : position.y;
        }
    }

    @Nullable
    public static State read(BlockEntity blockEntity, Direction nose) {
        if (!SABLE || blockEntity.getLevel() == null) {
            return null;
        }
        return Access.read(blockEntity, nose);
    }

    @Nullable
    public static Boolean rides(Entity entity, BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() != null ? Access.rides(entity, blockEntity) : null;
    }

    public static boolean withinHull(BlockEntity blockEntity, Vec3 point) {
        return SABLE && blockEntity.getLevel() != null && Access.withinHull(blockEntity, point);
    }

    public static boolean ridesAny(Entity entity) {
        return SABLE && Access.ridesAny(entity);
    }

    public static Vec3 ridingVelocity(Entity entity) {
        return SABLE ? Access.ridingVelocity(entity) : Vec3.ZERO;
    }

    public static Vec3 toRidden(Entity entity, Vec3 point) {
        return SABLE ? Access.toRidden(entity, point) : point;
    }

    public static boolean sameAirliner(BlockEntity one, BlockEntity other) {
        return SABLE && one.getLevel() != null && one.getLevel() == other.getLevel() && Access.sameAirliner(one, other);
    }

    public interface RockMaking {
        UUID id();

        int lay(int most);

        boolean laid();

        @Nullable
        UUID release(Vec3 at, Quaterniond turned, Vec3 velocity, Vec3 spin);
    }

    @Nullable
    public static RockMaking makeRock(ServerLevel level, Vec3 at, Map<BlockPos, BlockState> blocks) {
        return SABLE ? Access.makeRock(level, at, blocks) : null;
    }

    public static boolean holdUpRock(ServerLevel level, UUID rock) {
        return SABLE && Access.holdUpRock(level, rock);
    }

    public static double bodiesShownWithin() {
        return SABLE ? Access.bodiesShownWithin() : 0;
    }

    public static void showBodiesWithin(double range) {
        if (SABLE) {
            Access.showBodiesWithin(range);
        }
    }

    @Nullable
    public static Vec3 rockCentre(ServerLevel level, UUID rock) {
        return SABLE ? Access.rockCentre(level, rock) : null;
    }

    public static Vec3 rockVelocity(ServerLevel level, UUID rock) {
        return SABLE ? Access.rockVelocity(level, rock) : Vec3.ZERO;
    }

    public static void setRockVelocity(ServerLevel level, UUID rock, Vec3 velocity) {
        if (SABLE) {
            Access.setRockVelocity(level, rock, velocity);
        }
    }

    @Nullable
    public static Quaterniond rockTurned(ServerLevel level, UUID rock) {
        return SABLE ? Access.rockTurned(level, rock) : null;
    }

    public static Vec3 rockSpin(ServerLevel level, UUID rock) {
        return SABLE ? Access.rockSpin(level, rock) : Vec3.ZERO;
    }

    public static Vec3 toRock(ServerLevel level, UUID rock, Vec3 point) {
        return SABLE ? Access.toRock(level, rock, point) : point;
    }

    @Nullable
    public static Halves rockHalves(ServerLevel level, UUID rock, Vec3 through, Vec3 across, double wide) {
        return SABLE ? Access.rockHalves(level, rock, through, across, wide) : null;
    }

    public record Halves(Map<BlockPos, BlockState> kept, BlockPos keptMiddle, Map<BlockPos, BlockState> broken, BlockPos brokenMiddle, int side,
                         double keptSize, double brokenSize) {
    }

    public static void removeRock(ServerLevel level, UUID rock) {
        if (SABLE) {
            Access.removeRock(level, rock);
        }
    }

    public static List<UUID> rockPieces(ServerLevel level, Set<UUID> known, Set<UUID> notRock) {
        return SABLE ? Access.rockPieces(level, known, notRock) : List.of();
    }

    public static void markRock(ServerLevel level, UUID rock) {
        if (SABLE) {
            Access.markRock(level, rock);
        }
    }

    public static void sweepRocks(ServerLevel level, Set<UUID> flown) {
        if (SABLE) {
            Access.sweepRocks(level, flown);
        }
    }

    public static boolean remove(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel && Access.remove(blockEntity);
    }

    public static Vec3 toWorld(Level level, Vec3 point) {
        return SABLE ? Access.toWorld(level, point) : point;
    }

    public static boolean installed() {
        return SABLE;
    }

    public static double mass(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel ? Access.mass(blockEntity) : Double.NaN;
    }

    @Nullable
    public static Vec3 centreOfMass(BlockEntity blockEntity) {
        if (!SABLE || !(blockEntity.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        Vec3 inPlot = Access.centreOfMass(blockEntity);
        return inPlot == null ? null : toWorld(level, inPlot);
    }

    public interface Lock {
        boolean held();

        void release();
    }

    @Nullable
    public static UUID restingOver(BlockEntity blockEntity, double across, double up, double still) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel ? Access.restingOver(blockEntity, across, up, still) : null;
    }

    @Nullable
    public static UUID bodyAt(Level level, BlockPos pos) {
        return SABLE ? Access.bodyAt(level, pos) : null;
    }

    public static double massOf(Level level, UUID body) {
        return SABLE && level instanceof ServerLevel server ? Access.massOf(server, body) : Double.NaN;
    }

    @Nullable
    public static Lock lock(BlockEntity blockEntity, UUID body) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel ? Access.lock(blockEntity, body) : null;
    }

    public static List<BlockEntity> blockEntitiesOf(Level level, UUID body, int most) {
        return SABLE && level instanceof ServerLevel server ? Access.blockEntitiesOf(server, body, most) : List.of();
    }

    public static boolean assemble(ServerLevel level, BlockPos anchor, List<BlockPos> blocks, BoundingBox box) {
        return SABLE && !blocks.isEmpty() && Access.assemble(level, anchor, blocks, box);
    }

    public record Footprint(UUID ship, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        public double distanceTo(double x, double z) {
            double acrossX = Math.max(0, Math.max(minChunkX * 16 - x, x - (maxChunkX + 1) * 16));
            double acrossZ = Math.max(0, Math.max(minChunkZ * 16 - z, z - (maxChunkZ + 1) * 16));
            return Math.hypot(acrossX, acrossZ);
        }
    }

    @Nullable
    public static Footprint footprint(BlockEntity blockEntity) {
        return SABLE ? Access.footprint(blockEntity) : null;
    }

    public static boolean keepLoaded(BlockEntity blockEntity, boolean kept) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel && Access.keepLoaded(blockEntity, kept);
    }

    public static boolean jump(BlockEntity blockEntity, Vec3 by) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel && Access.jump(blockEntity, by);
    }

    public static void jolt(BlockEntity blockEntity, Vec3 change) {
        if (SABLE && blockEntity.getLevel() instanceof ServerLevel) {
            Access.jolt(blockEntity, change);
        }
    }

    public static boolean strike(Level level, BlockPos block, Vec3 at, Vec3 speedChange, double mostTurn) {
        return SABLE && level instanceof ServerLevel && Access.strike(level, block, at, speedChange, mostTurn);
    }

    public static boolean spin(Level level, BlockPos block, Vec3 turn) {
        return SABLE && level instanceof ServerLevel && Access.spin(level, block, turn);
    }

    @Nullable
    public static UUID ridden(Entity entity) {
        return SABLE ? Access.ridden(entity) : null;
    }

    public static boolean aboard(Level level, Vec3 point) {
        return SABLE && Access.aboard(level, point);
    }

    public static Vec3 velocity(Level level, Vec3 point) {
        return SABLE ? Access.velocity(level, point) : Vec3.ZERO;
    }

    public record Body(Vec3 centre, Vec3 velocity, AABB bounds) {
    }

    @Nullable
    public static Body body(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() instanceof ServerLevel ? Access.body(blockEntity) : null;
    }

    public static boolean lifts(BlockState state) {
        return SABLE && Access.lifts(state);
    }

    public static double underside(Level level, Vec3 point) {
        return SABLE ? Access.underside(level, point) : Double.NaN;
    }

    @Nullable
    public static BoundingBox blocks(Level level, Vec3 point) {
        return SABLE ? Access.blocks(level, point) : null;
    }

    public static boolean inPlot(Entity entity) {
        return SABLE && Access.inPlot(entity);
    }

    public static boolean inPlotGrid(Level level, BlockPos pos) {
        return SABLE && Access.inPlotGrid(level, pos);
    }

    public static boolean fitsAboard(Player player, AABB box) {
        return SABLE && Access.fitsAboard(player, box);
    }

    public static Vec3 toPlot(Level level, BlockPos plot, Vec3 point, boolean lastTick) {
        return SABLE ? Access.toPlot(level, plot, point, lastTick) : point;
    }

    public static Vec3 turnToPlot(Level level, BlockPos plot, Vec3 direction) {
        return SABLE ? Access.turnToPlot(level, plot, direction) : direction;
    }

    public static void keepWithCabin(Entity entity) {
        if (SABLE) {
            Access.keepWithCabin(entity);
        }
    }

    public static boolean takeAboard(Entity entity) {
        return SABLE && Access.takeAboard(entity);
    }

    public static boolean sendOut(Entity entity) {
        return SABLE && Access.sendOut(entity);
    }

    public static void letGo(LivingEntity entity) {
        if (SABLE) {
            Access.letGo(entity);
        }
    }

    public static void letGoAboard(BlockEntity blockEntity) {
        if (SABLE && blockEntity.getLevel() instanceof ServerLevel) {
            Access.letGoAboard(blockEntity);
        }
    }

    @Nullable
    public static BlockPos find(Level level, Vec3 point, Predicate<BlockState> test) {
        BlockPos inWorld = BlockPos.containing(point);
        if (test.test(level.getBlockState(inWorld))) {
            return inWorld;
        }
        return SABLE ? Access.findAboard(level, point, test) : null;
    }

    @Nullable
    public static BlockPos movedAboard(Level level, BlockPos pos, Predicate<BlockState> test) {
        return SABLE ? Access.findAboard(level, Access.toWorld(level, Vec3.atCenterOf(pos)), test) : null;
    }

    public static void watch(Consumer<ServerLevel> assembled, BiConsumer<ServerLevel, Predicate<BlockPos>> gone) {
        if (SABLE) {
            Access.watch(assembled, gone);
        }
    }

    @Nullable
    public static BlockPos nearest(Entity entity, int across, int upDown, Predicate<BlockState> candidate, Predicate<BlockPos> test) {
        return SABLE ? Access.nearest(entity, across, upDown, candidate, test) : closest(entity.level(), entity.position(), across, upDown, candidate, test);
    }

    @Nullable
    private static BlockPos closest(Level level, Vec3 point, int across, int upDown, Predicate<BlockState> candidate, Predicate<BlockPos> test) {
        return Nearby.blocks(level, BlockPos.containing(point), across, upDown, candidate).stream()
            .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(point)))
            .filter(test)
            .findFirst()
            .orElse(null);
    }

    public static AirstairStepBlock airstairStep(BlockBehaviour.Properties properties) {
        return SABLE ? Access.airstairStep(properties) : new AirstairStepBlock(properties);
    }

    public static SlideStepBlock slideStep(BlockBehaviour.Properties properties) {
        return SABLE ? Access.slideStep(properties) : new SlideStepBlock(properties);
    }

    public static RoverPlatformBlock roverPlatform(BlockBehaviour.Properties properties) {
        return SABLE ? Access.roverPlatform(properties) : new RoverPlatformBlock(properties);
    }

    public static RampDeckBlock rampDeck(BlockBehaviour.Properties properties) {
        return SABLE ? Access.rampDeck(properties) : new RampDeckBlock(properties);
    }

    public static RampPlateBlock rampPlate(BlockBehaviour.Properties properties) {
        return SABLE ? Access.rampPlate(properties) : new RampPlateBlock(properties);
    }

    public static double gravity(Level level, Vec3 at) {
        return SABLE ? Access.gravity(level, at) : DEFAULT_GRAVITY;
    }

    private static final class Access {
        static double gravity(Level level, Vec3 at) {
            return DimensionPhysicsData.getGravity(level, new Vector3d(at.x, at.y, at.z)).length();
        }

        private static final BlockSubLevelCollisionCallback PASS_THROUGH =
            (pos, other, contact, impactVelocity) -> new BlockSubLevelCollisionCallback.CollisionResult(new Vector3d(), true);

        static AirstairStepBlock airstairStep(BlockBehaviour.Properties properties) {
            return new PassingAirstairStep(properties);
        }

        static SlideStepBlock slideStep(BlockBehaviour.Properties properties) {
            return new PassingSlideStep(properties);
        }

        static RoverPlatformBlock roverPlatform(BlockBehaviour.Properties properties) {
            return new PassingRoverPlatform(properties);
        }

        static RampDeckBlock rampDeck(BlockBehaviour.Properties properties) {
            return new PassingRampDeck(properties);
        }

        static RampPlateBlock rampPlate(BlockBehaviour.Properties properties) {
            return new PassingRampPlate(properties);
        }

        private static final class PassingRampPlate extends RampPlateBlock implements BlockWithSubLevelCollisionCallback {
            PassingRampPlate(BlockBehaviour.Properties properties) {
                super(properties);
            }

            @Override
            public BlockSubLevelCollisionCallback sable$getCallback() {
                return PASS_THROUGH;
            }
        }

        private static final class PassingRampDeck extends RampDeckBlock implements BlockWithSubLevelCollisionCallback {
            PassingRampDeck(BlockBehaviour.Properties properties) {
                super(properties);
            }

            @Override
            public BlockSubLevelCollisionCallback sable$getCallback() {
                return PASS_THROUGH;
            }
        }

        private static final class PassingAirstairStep extends AirstairStepBlock implements BlockWithSubLevelCollisionCallback {
            PassingAirstairStep(BlockBehaviour.Properties properties) {
                super(properties);
            }

            @Override
            public BlockSubLevelCollisionCallback sable$getCallback() {
                return PASS_THROUGH;
            }
        }

        private static final class PassingSlideStep extends SlideStepBlock implements BlockWithSubLevelCollisionCallback {
            PassingSlideStep(BlockBehaviour.Properties properties) {
                super(properties);
            }

            @Override
            public BlockSubLevelCollisionCallback sable$getCallback() {
                return PASS_THROUGH;
            }
        }

        private static final class PassingRoverPlatform extends RoverPlatformBlock implements BlockWithSubLevelCollisionCallback {
            PassingRoverPlatform(BlockBehaviour.Properties properties) {
                super(properties);
            }

            @Override
            public BlockSubLevelCollisionCallback sable$getCallback() {
                return PASS_THROUGH;
            }
        }

        @Nullable
        static Boolean rides(Entity entity, BlockEntity blockEntity) {
            SubLevel airliner = Sable.HELPER.getContaining(blockEntity);
            if (airliner == null) {
                return null;
            }
            return airliner == Sable.HELPER.getTrackingOrVehicleSubLevel(entity) || airliner == Sable.HELPER.getContaining(entity);
        }

        static boolean withinHull(BlockEntity blockEntity, Vec3 point) {
            SubLevel airliner = Sable.HELPER.getContaining(blockEntity);
            return airliner != null && hullAround(blockEntity.getLevel(), point) == airliner;
        }

        static boolean ridesAny(Entity entity) {
            return Sable.HELPER.getTrackingOrVehicleSubLevel(entity) != null;
        }

        static Vec3 ridingVelocity(Entity entity) {
            SubLevel airliner = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            return airliner == null || airliner.isRemoved() ? Vec3.ZERO
                : Sable.HELPER.getVelocity(entity.level(), airliner, airliner.logicalPose().transformPositionInverse(entity.position()));
        }

        static Vec3 toRidden(Entity entity, Vec3 point) {
            SubLevel airliner = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            if (airliner == null || airliner.isRemoved() || Sable.HELPER.getContaining(entity.level(), point) != null) {
                return point;
            }
            return airliner.logicalPose().transformPositionInverse(point);
        }

        static boolean sameAirliner(BlockEntity one, BlockEntity other) {
            SubLevel airliner = Sable.HELPER.getContaining(one);
            return airliner != null && airliner == Sable.HELPER.getContaining(other);
        }

        private static final String ROCK_MARK = "skyliners_rock";

        static RockMaking makeRock(ServerLevel level, Vec3 at, Map<BlockPos, BlockState> blocks) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            if (bodies == null) {
                return null;
            }
            Pose3d pose = new Pose3d();
            pose.position().set(at.x, at.y, at.z);
            ServerSubLevel rock = (ServerSubLevel) bodies.allocateNewSubLevel(pose);
            markRock(level, rock.getUniqueId());
            return new Laying(level, bodies, rock, new ArrayList<>(blocks.entrySet()));
        }

        private static final class Laying implements RockMaking {
            private final ServerLevel level;
            private final ServerSubLevelContainer bodies;
            private final ServerSubLevel rock;
            private final List<Map.Entry<BlockPos, BlockState>> blocks;
            private final BlockPos middle;
            private int laid;

            Laying(ServerLevel level, ServerSubLevelContainer bodies, ServerSubLevel rock, List<Map.Entry<BlockPos, BlockState>> blocks) {
                this.level = level;
                this.bodies = bodies;
                this.rock = rock;
                this.blocks = blocks;
                this.middle = rock.getPlot().getCenterBlock();
                makeRoom();
            }

            private void makeRoom() {
                ServerLevelPlot plot = rock.getPlot();
                plot.newEmptyChunk(plot.getCenterChunk());
                for (Map.Entry<BlockPos, BlockState> block : blocks) {
                    ChunkPos chunk = new ChunkPos(middle.offset(block.getKey()));
                    if (plot.getChunkHolder(plot.toLocal(chunk)) == null) {
                        plot.newEmptyChunk(chunk);
                    }
                }
            }

            @Override
            public UUID id() {
                return rock.getUniqueId();
            }

            @Override
            public int lay(int most) {
                int from = laid;
                int until = Math.min(blocks.size(), laid + most);
                for (; laid < until; laid++) {
                    Map.Entry<BlockPos, BlockState> block = blocks.get(laid);
                    level.setBlock(middle.offset(block.getKey()), block.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                return laid - from;
            }

            @Override
            public boolean laid() {
                return laid >= blocks.size();
            }

            @Override
            public UUID release(Vec3 at, Quaterniond turned, Vec3 velocity, Vec3 spin) {
                if (rock.isRemoved()) {
                    return null;
                }
                rock.getPlot().updateBoundingBox();
                if (rock.getMassTracker().isInvalid()) {
                    bodies.removeSubLevel(rock, SubLevelRemovalReason.REMOVED);
                    return null;
                }
                Vector3dc mass = rock.getMassTracker().getCenterOfMass();
                Vector3d off = turned.transform(new Vector3d(mass.x() - middle.getX(), mass.y() - middle.getY(), mass.z() - middle.getZ()));
                Pose3d pose = rock.logicalPose();
                pose.orientation().set(turned);
                pose.rotationPoint().set(mass.x(), mass.y(), mass.z());
                pose.position().set(at.x + off.x, at.y + off.y, at.z + off.z);
                bodies.physicsSystem().getPipeline().teleport(rock, pose.position(), pose.orientation());
                rock.updateLastPose();
                RigidBodyHandle handle = RigidBodyHandle.of(rock);
                Vector3d moving = new Vector3d(velocity.x, velocity.y, velocity.z).sub(handle.getLinearVelocity(new Vector3d()));
                Vector3d turning = new Vector3d(spin.x, spin.y, spin.z).sub(handle.getAngularVelocity(new Vector3d()));
                handle.addLinearAndAngularVelocity(moving, turning);
                return rock.getUniqueId();
            }
        }

        @Nullable
        private static ServerSubLevel rock(ServerLevel level, UUID id) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            return bodies != null && bodies.getSubLevel(id) instanceof ServerSubLevel rock && !rock.isRemoved() ? rock : null;
        }

        static double bodiesShownWithin() {
            return SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble();
        }

        static void showBodiesWithin(double range) {
            if (SableConfig.SUB_LEVEL_TRACKING_RANGE.getAsDouble() < range) {
                SableConfig.SUB_LEVEL_TRACKING_RANGE.set(range);
            }
        }

        static boolean holdUpRock(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock == null) {
                return false;
            }
            Vector3dc at = rock.logicalPose().position();
            double lift = gravity(level, new Vec3(at.x(), at.y(), at.z())) / 20;
            RigidBodyHandle.of(rock).addLinearAndAngularVelocity(new Vector3d(0, lift, 0), new Vector3d());
            return true;
        }

        @Nullable
        static Vec3 rockCentre(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock == null) {
                return null;
            }
            Vector3dc at = rock.logicalPose().position();
            return new Vec3(at.x(), at.y(), at.z());
        }

        static Vec3 rockVelocity(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock == null) {
                return Vec3.ZERO;
            }
            Vector3d speed = RigidBodyHandle.of(rock).getLinearVelocity(new Vector3d());
            return new Vec3(speed.x, speed.y, speed.z);
        }

        static void setRockVelocity(ServerLevel level, UUID id, Vec3 velocity) {
            ServerSubLevel rock = rock(level, id);
            if (rock != null) {
                RigidBodyHandle handle = RigidBodyHandle.of(rock);
                Vector3d change = new Vector3d(velocity.x, velocity.y, velocity.z).sub(handle.getLinearVelocity(new Vector3d()));
                handle.addLinearAndAngularVelocity(change, new Vector3d());
            }
        }

        @Nullable
        static Quaterniond rockTurned(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            return rock == null ? null : new Quaterniond(rock.logicalPose().orientation());
        }

        static Vec3 rockSpin(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock == null) {
                return Vec3.ZERO;
            }
            Vector3d spin = RigidBodyHandle.of(rock).getAngularVelocity(new Vector3d());
            return new Vec3(spin.x, spin.y, spin.z);
        }

        static Vec3 toRock(ServerLevel level, UUID id, Vec3 point) {
            ServerSubLevel rock = rock(level, id);
            return rock == null ? point : rock.logicalPose().transformPositionInverse(point);
        }

        @Nullable
        static Halves rockHalves(ServerLevel level, UUID id, Vec3 through, Vec3 across, double wide) {
            ServerSubLevel rock = rock(level, id);
            BoundingBox3ic box = rock == null ? BoundingBox3i.EMPTY : rock.getPlot().getBoundingBox();
            if (box == BoundingBox3i.EMPTY) {
                return null;
            }
            Pose3d pose = rock.logicalPose();
            Vec3 point = pose.transformPositionInverse(through);
            Vec3 normal = pose.transformPositionInverse(through.add(across)).subtract(point);
            List<BlockPos> beyond = new ArrayList<>();
            List<BlockPos> within = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                double off = at.getCenter().subtract(point).dot(normal);
                if (Math.abs(off) >= wide / 2 && level.getBlockState(at).getBlock() instanceof SpaceRockBlock) {
                    (off > 0 ? beyond : within).add(at.immutable());
                }
            }
            if (beyond.isEmpty() || within.isEmpty()) {
                return null;
            }
            boolean beyondBreaks = beyond.size() <= within.size();
            List<BlockPos> broken = beyondBreaks ? beyond : within;
            List<BlockPos> kept = beyondBreaks ? within : beyond;
            BlockPos keptMiddle = middleOf(kept);
            BlockPos brokenMiddle = middleOf(broken);
            return new Halves(round(level, kept, keptMiddle), keptMiddle, round(level, broken, brokenMiddle), brokenMiddle, beyondBreaks ? 1 : -1,
                widest(kept), widest(broken));
        }

        private static BlockPos middleOf(List<BlockPos> blocks) {
            long x = 0;
            long y = 0;
            long z = 0;
            for (BlockPos block : blocks) {
                x += block.getX();
                y += block.getY();
                z += block.getZ();
            }
            double count = blocks.size();
            return new BlockPos((int) Math.round(x / count), (int) Math.round(y / count), (int) Math.round(z / count));
        }

        private static Map<BlockPos, BlockState> round(ServerLevel level, List<BlockPos> blocks, BlockPos middle) {
            Map<BlockPos, BlockState> round = new HashMap<>();
            for (BlockPos block : blocks) {
                round.put(block.subtract(middle), level.getBlockState(block));
            }
            return round;
        }

        private static double widest(List<BlockPos> blocks) {
            BoundingBox3i box = BoundingBox3i.from(blocks);
            return box == null ? 0 : Math.max(box.maxX() - box.minX(), Math.max(box.maxY() - box.minY(), box.maxZ() - box.minZ())) + 1;
        }

        static void removeRock(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock != null) {
                SubLevelContainer.getContainer(level).removeSubLevel(rock, SubLevelRemovalReason.REMOVED);
            }
        }

        static List<UUID> rockPieces(ServerLevel level, Set<UUID> known, Set<UUID> notRock) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            List<UUID> pieces = new ArrayList<>();
            if (bodies == null) {
                return pieces;
            }
            for (ServerSubLevel body : bodies.getAllSubLevels()) {
                UUID id = body.getUniqueId();
                if (!known.contains(id) && !notRock.contains(id) && !marked(body)) {
                    sortOut(level, body, pieces, notRock);
                }
            }
            return pieces;
        }

        private static void sortOut(ServerLevel level, ServerSubLevel body, List<UUID> pieces, Set<UUID> notRock) {
            Boolean rock = madeOfRock(level, body);
            if (Boolean.TRUE.equals(rock)) {
                pieces.add(body.getUniqueId());
            } else if (rock != null) {
                notRock.add(body.getUniqueId());
            }
        }

        private static boolean marked(ServerSubLevel body) {
            CompoundTag mark = body.getUserDataTag();
            return mark != null && mark.getBoolean(ROCK_MARK);
        }

        @Nullable
        private static Boolean madeOfRock(ServerLevel level, ServerSubLevel body) {
            BoundingBox3ic box = body.getPlot().getBoundingBox();
            if (box == BoundingBox3i.EMPTY) {
                return null;
            }
            for (BlockPos at : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                BlockState state = level.getBlockState(at);
                if (!state.isAir()) {
                    return state.getBlock() instanceof SpaceRockBlock;
                }
            }
            return null;
        }

        static void markRock(ServerLevel level, UUID id) {
            ServerSubLevel rock = rock(level, id);
            if (rock == null) {
                return;
            }
            CompoundTag mark = new CompoundTag();
            mark.putBoolean(ROCK_MARK, true);
            rock.setUserDataTag(mark);
            SubLevelContainer.getContainer(level).addForceLoadTicket(rock, KEPT, Unit.INSTANCE);
        }

        static void sweepRocks(ServerLevel level, Set<UUID> flown) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            if (bodies == null) {
                return;
            }
            for (ServerSubLevel body : List.copyOf(bodies.getAllSubLevels())) {
                if (!flown.contains(body.getUniqueId()) && (marked(body) || Boolean.TRUE.equals(madeOfRock(level, body)))) {
                    bodies.removeSubLevel(body, SubLevelRemovalReason.REMOVED);
                }
            }
        }

        static boolean remove(BlockEntity blockEntity) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airliner) || airliner.isRemoved()
                || !(blockEntity.getLevel() instanceof ServerLevel level)) {
                return false;
            }
            ServerSubLevelContainer airliners = SubLevelContainer.getContainer(level);
            if (airliners == null) {
                return false;
            }
            airliners.removeSubLevel(airliner, SubLevelRemovalReason.REMOVED);
            return true;
        }

        static Vec3 toWorld(Level level, Vec3 point) {
            return Sable.HELPER.projectOutOfSubLevel(level, point);
        }

        static boolean aboard(Level level, Vec3 point) {
            return Sable.HELPER.getContaining(level, point) != null;
        }

        private static final SubLevelLoadingTicketType<Unit> KEPT =
            SubLevelLoadingTicketType.create(ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "kept_aloft"), Unit.CODEC);

        @Nullable
        static Footprint footprint(BlockEntity blockEntity) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe)) {
                return null;
            }
            var bounds = airframe.boundingBox();
            return new Footprint(airframe.getUniqueId(), Mth.floor(bounds.minX() - 1) >> 4, Mth.floor(bounds.minZ() - 1) >> 4,
                Mth.floor(bounds.maxX() + 1) >> 4, Mth.floor(bounds.maxZ() + 1) >> 4);
        }

        static boolean keepLoaded(BlockEntity blockEntity, boolean kept) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe) || !(blockEntity.getLevel() instanceof ServerLevel level)) {
                return false;
            }
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container == null) {
                return false;
            }
            if (kept) {
                container.addForceLoadTicket(airframe, KEPT, Unit.INSTANCE);
            } else {
                container.removeForceLoadTicket(airframe, KEPT, Unit.INSTANCE);
            }
            return kept;
        }

        static boolean jump(BlockEntity blockEntity, Vec3 by) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe) || airframe.isRemoved()) {
                return false;
            }
            SubLevelPhysicsSystem physics = SubLevelPhysicsSystem.get(blockEntity.getLevel());
            if (physics == null) {
                return false;
            }
            PhysicsPipeline pipeline = physics.getPipeline();
            Pose3dc pose = airframe.logicalPose();
            pipeline.resetVelocity(airframe);
            pipeline.teleport(airframe, new Vector3d(pose.position()).add(by.x, by.y, by.z), pose.orientation());
            return true;
        }

        static double mass(BlockEntity blockEntity) {
            return Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe ? airframe.getMassTracker().getMass() : Double.NaN;
        }

        @Nullable
        static Vec3 centreOfMass(BlockEntity blockEntity) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe)) {
                return null;
            }
            Vector3dc centre = airframe.getMassTracker().getCenterOfMass();
            return centre == null ? null : new Vec3(centre.x(), centre.y(), centre.z());
        }

        @Nullable
        static UUID restingOver(BlockEntity blockEntity, double across, double up, double still) {
            Level level = blockEntity.getLevel();
            SubLevel own = Sable.HELPER.getContaining(blockEntity);
            if (own == null) {
                return null;
            }
            Vec3 top = Vec3.atCenterOf(blockEntity.getBlockPos()).add(0, 0.5, 0);
            Vec3 low = own.logicalPose().transformPosition(top.add(-across, 0, -across));
            Vec3 high = own.logicalPose().transformPosition(top.add(across, up, across));
            SubLevel heaviest = null;
            for (SubLevel other : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(low, high))) {
                if (other != own && restingOn(level, own, other, top.y, still) && (heaviest == null || mass(other) > mass(heaviest))) {
                    heaviest = other;
                }
            }
            return heaviest == null ? null : heaviest.getUniqueId();
        }

        private static double mass(SubLevel body) {
            return body instanceof ServerSubLevel server ? server.getMassTracker().getMass() : 0;
        }

        private static boolean restingOn(Level level, SubLevel own, SubLevel other, double over, double still) {
            Vector3dc middle = other.logicalPose().position();
            Vec3 inOwn = own.logicalPose().transformPositionInverse(new Vec3(middle.x(), middle.y(), middle.z()));
            Vector3dc itsOwn = other.logicalPose().rotationPoint();
            Vec3 moving = Sable.HELPER.getVelocity(level, other, new Vec3(itsOwn.x(), itsOwn.y(), itsOwn.z()));
            return inOwn.y > over && moving.distanceTo(Sable.HELPER.getVelocity(level, own, inOwn)) <= still;
        }

        @Nullable
        static UUID bodyAt(Level level, BlockPos pos) {
            SubLevel body = Sable.HELPER.getContaining(level, pos);
            return body == null ? null : body.getUniqueId();
        }

        static double massOf(ServerLevel level, UUID body) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            return bodies != null && bodies.getSubLevel(body) instanceof ServerSubLevel found ? found.getMassTracker().getMass() : Double.NaN;
        }

        @Nullable
        static Lock lock(BlockEntity blockEntity, UUID body) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer((ServerLevel) blockEntity.getLevel());
            if (bodies == null || !(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel own)
                || !(bodies.getSubLevel(body) instanceof ServerSubLevel other) || other == own) {
                return null;
            }
            Vec3 joint = Vec3.atCenterOf(blockEntity.getBlockPos()).add(0, 0.5, 0);
            Vec3 inOther = other.logicalPose().transformPositionInverse(own.logicalPose().transformPosition(joint));
            Quaterniond turned = new Quaterniond(own.logicalPose().orientation()).conjugate().mul(other.logicalPose().orientation());
            try {
                FixedConstraintHandle handle = bodies.physicsSystem().getPipeline().addConstraint(own, other,
                    new FixedConstraintConfiguration(new Vector3d(joint.x, joint.y, joint.z), new Vector3d(inOther.x, inOther.y, inOther.z), turned));
                return handle == null ? null : new HeldLock(handle);
            } catch (IllegalArgumentException refused) {
                return null;
            }
        }

        private record HeldLock(FixedConstraintHandle handle) implements Lock {
            @Override
            public boolean held() {
                return handle.isValid();
            }

            @Override
            public void release() {
                if (handle.isValid()) {
                    handle.remove();
                }
            }
        }

        static List<BlockEntity> blockEntitiesOf(ServerLevel level, UUID body, int most) {
            ServerSubLevelContainer bodies = SubLevelContainer.getContainer(level);
            if (bodies == null || !(bodies.getSubLevel(body) instanceof ServerSubLevel found)) {
                return List.of();
            }
            List<BlockEntity> all = new ArrayList<>();
            for (PlotChunkHolder holder : found.getPlot().getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                if (chunk != null) {
                    chunk.getBlockEntities().values().stream().limit(most - all.size()).forEach(all::add);
                }
                if (all.size() >= most) {
                    break;
                }
            }
            return all;
        }

        static boolean assemble(ServerLevel level, BlockPos anchor, List<BlockPos> blocks, BoundingBox box) {
            BoundingBox3i bounds = new BoundingBox3i(box.minX() - 1, box.minY() - 1, box.minZ() - 1, box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
            return !SubLevelAssemblyHelper.assembleBlocks(level, anchor, blocks, bounds).getMassTracker().isInvalid();
        }

        static void jolt(BlockEntity blockEntity, Vec3 change) {
            if (Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airliner) {
                RigidBodyHandle.of(airliner).addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), new Vector3d());
            }
        }

        static boolean strike(Level level, BlockPos block, Vec3 at, Vec3 speedChange, double mostTurn) {
            if (!(Sable.HELPER.getContaining(level, block) instanceof ServerSubLevel ship) || ship.isRemoved()) {
                return false;
            }
            MassData weight = ship.getMassTracker();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (weight.isInvalid() || handle == null || !handle.isValid()) {
                return false;
            }
            Pose3dc pose = ship.logicalPose();
            Vec3 point = Sable.HELPER.getContaining(level, at) == ship ? at : pose.transformPositionInverse(at);
            Vector3d push = pose.transformNormalInverse(new Vector3d(speedChange.x, speedChange.y, speedChange.z)).mul(weight.getMass());
            Vector3d arm = new Vector3d(point.x, point.y, point.z).sub(weight.getCenterOfMass());
            Vector3d turn = weight.getInverseInertiaTensor().transform(arm.cross(push), new Vector3d());
            if (turn.length() > mostTurn) {
                turn.mul(mostTurn / turn.length());
            }
            handle.addLinearAndAngularVelocity(new Vector3d(speedChange.x, speedChange.y, speedChange.z), pose.transformNormal(turn));
            return true;
        }

        static boolean spin(Level level, BlockPos block, Vec3 turn) {
            if (!(Sable.HELPER.getContaining(level, block) instanceof ServerSubLevel ship) || ship.isRemoved()) {
                return false;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            if (handle == null || !handle.isValid()) {
                return false;
            }
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(turn.x, turn.y, turn.z));
            return true;
        }

        @Nullable
        static UUID ridden(Entity entity) {
            SubLevel ridden = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            return ridden == null || ridden.isRemoved() ? null : ridden.getUniqueId();
        }

        static Vec3 velocity(Level level, Vec3 point) {
            return Sable.HELPER.getContaining(level, point) == null ? Vec3.ZERO : Sable.HELPER.getVelocity(level, point);
        }

        @Nullable
        static Body body(BlockEntity blockEntity) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe) || airframe.isRemoved()) {
                return null;
            }
            RigidBodyHandle handle = RigidBodyHandle.of(airframe);
            if (handle == null || !handle.isValid()) {
                return null;
            }
            Vector3dc velocity = handle.getLinearVelocity(new Vector3d());
            Vector3dc centre = airframe.logicalPose().position();
            BoundingBox3dc bounds = airframe.boundingBox();
            return new Body(new Vec3(centre.x(), centre.y(), centre.z()), new Vec3(velocity.x(), velocity.y(), velocity.z()),
                new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()));
        }

        static boolean lifts(BlockState state) {
            return state.getBlock() instanceof BlockSubLevelLiftProvider;
        }

        static double underside(Level level, Vec3 point) {
            SubLevel airliner = Sable.HELPER.getContaining(level, point);
            if (airliner == null) {
                return Double.NaN;
            }
            BoundingBox3ic blocks = airliner.getPlot().getBoundingBox();
            return blocks == BoundingBox3i.EMPTY ? Double.NaN : blocks.minY();
        }

        @Nullable
        static BoundingBox blocks(Level level, Vec3 point) {
            SubLevel airliner = Sable.HELPER.getContaining(level, point);
            if (airliner == null) {
                return null;
            }
            BoundingBox3ic box = airliner.getPlot().getBoundingBox();
            return box == BoundingBox3i.EMPTY ? null : new BoundingBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
        }

        static boolean inPlot(Entity entity) {
            return Sable.HELPER.getContaining(entity) != null;
        }

        static boolean inPlotGrid(Level level, BlockPos pos) {
            return Sable.HELPER.isInPlotGrid(level, pos.getX() >> 4, pos.getZ() >> 4);
        }

        static boolean fitsAboard(Player player, AABB box) {
            SubLevel airliner = Sable.HELPER.getTrackingSubLevel(player);
            if (airliner == null) {
                return false;
            }
            Vec3 middle = box.getCenter();
            Vec3 inPlot = airliner.logicalPose().transformPositionInverse(middle);
            if (!Aboard.insideHull(player.level(), BlockPos.containing(inPlot))) {
                return false;
            }
            Vec3 lastTick = airliner.lastPose().transformPosition(inPlot);
            return CanFallAtleastHelper.canFallAtleastWithSubLevels(player.level(), box.move(lastTick.subtract(middle))) == null;
        }

        @Nullable
        private static SubLevel hullAround(Level level, Vec3 point) {
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(point, point))) {
                if (Aboard.insideHull(level, BlockPos.containing(airliner.logicalPose().transformPositionInverse(point)))) {
                    return airliner;
                }
            }
            return null;
        }

        static Vec3 toPlot(Level level, BlockPos plot, Vec3 point, boolean lastTick) {
            SubLevel airliner = Sable.HELPER.getContaining(level, plot);
            if (airliner == null || Sable.HELPER.getContaining(level, point) == airliner) {
                return point;
            }
            return (lastTick ? airliner.lastPose() : airliner.logicalPose()).transformPositionInverse(point);
        }

        static Vec3 turnToPlot(Level level, BlockPos plot, Vec3 direction) {
            SubLevel airliner = Sable.HELPER.getContaining(level, plot);
            return airliner == null ? direction : airliner.logicalPose().transformNormalInverse(direction);
        }

        static void keepWithCabin(Entity entity) {
            Level level = entity.level();
            Vec3 middle = entity.getBoundingBox().getCenter();
            if (Sable.HELPER.getContaining(entity) != null) {
                if (!Aboard.insideHull(level, BlockPos.containing(middle))) {
                    sendOut(entity);
                }
                return;
            }
            SubLevel airliner = hullAround(level, middle);
            if (airliner != null) {
                Vec3 carried = Sable.HELPER.getVelocity(level, airliner, airliner.logicalPose().transformPositionInverse(entity.position()));
                board(airliner, entity, entity.getDeltaMovement().subtract(carried.scale(1.0 / SharedConstants.TICKS_PER_SECOND)));
            }
        }

        static boolean takeAboard(Entity entity) {
            SubLevel airliner = hullAround(entity.level(), entity.getBoundingBox().getCenter());
            if (airliner == null) {
                return false;
            }
            board(airliner, entity, entity.getDeltaMovement());
            return true;
        }

        private static void board(SubLevel airliner, Entity entity, Vec3 relative) {
            Pose3dc pose = airliner.logicalPose();
            Vec3 look = pose.transformNormalInverse(entity.getLookAngle());
            Vec3 at = pose.transformPositionInverse(entity.position());
            entity.moveTo(at);
            entity.setDeltaMovement(pose.transformNormalInverse(relative));
            entity.lookAt(EntityAnchorArgument.Anchor.FEET, at.add(look));
            moved(entity);
        }

        static boolean sendOut(Entity entity) {
            SubLevel airliner = Sable.HELPER.getContaining(entity);
            if (airliner == null) {
                return false;
            }
            Vec3 carried = Sable.HELPER.getVelocity(entity.level(), airliner, entity.position()).scale(1.0 / SharedConstants.TICKS_PER_SECOND);
            EntitySubLevelUtil.kickEntity(airliner, entity);
            entity.setDeltaMovement(entity.getDeltaMovement().add(carried));
            moved(entity);
            return true;
        }

        static void letGo(LivingEntity entity) {
            ((LivingEntityMovementExtension) entity).sable$getInheritedVelocity().zero();
        }

        static void letGoAboard(BlockEntity blockEntity) {
            if (!(Sable.HELPER.getContaining(blockEntity) instanceof ServerSubLevel airframe)) {
                return;
            }
            var bounds = airframe.boundingBox();
            AABB round = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()).inflate(LET_GO_MARGIN);
            blockEntity.getLevel().getEntitiesOfClass(LivingEntity.class, round).forEach(Access::letGo);
        }

        private static void moved(Entity entity) {
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }

        @Nullable
        static BlockPos findAboard(Level level, Vec3 point, Predicate<BlockState> test) {
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(point, point))) {
                BlockPos inPlot = BlockPos.containing(airliner.logicalPose().transformPositionInverse(point));
                if (test.test(level.getBlockState(inPlot))) {
                    return inPlot;
                }
            }
            return null;
        }

        static void watch(Consumer<ServerLevel> assembled, BiConsumer<ServerLevel, Predicate<BlockPos>> gone) {
            NeoForge.EVENT_BUS.addListener(ForgeSableSubLevelContainerReadyEvent.class, event -> {
                if (event.getLevel() instanceof ServerLevel level) {
                    event.getContainer().addObserver(new Watch(level, assembled, gone));
                }
            });
        }

        private static final class Watch implements SubLevelObserver {
            private final ServerLevel level;
            private final Consumer<ServerLevel> assembled;
            private final BiConsumer<ServerLevel, Predicate<BlockPos>> gone;
            private boolean added;

            Watch(ServerLevel level, Consumer<ServerLevel> assembled, BiConsumer<ServerLevel, Predicate<BlockPos>> gone) {
                this.level = level;
                this.assembled = assembled;
                this.gone = gone;
            }

            @Override
            public void onSubLevelAdded(SubLevel airliner) {
                added = true;
            }

            @Override
            public void onSubLevelRemoved(SubLevel airliner, SubLevelRemovalReason reason) {
                if (reason == SubLevelRemovalReason.REMOVED) {
                    LevelPlot plot = airliner.getPlot();
                    gone.accept(level, pos -> plot.contains(pos.getX() + 0.5, pos.getZ() + 0.5));
                }
            }

            @Override
            public void tick(SubLevelContainer airliners) {
                if (added) {
                    added = false;
                    assembled.accept(level);
                }
            }
        }

        @Nullable
        static BlockPos nearest(Entity entity, int across, int upDown, Predicate<BlockState> candidate, Predicate<BlockPos> test) {
            Level level = entity.level();
            Vec3 point = entity.position();
            SubLevel ridden = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            if (ridden != null) {
                BlockPos aboard = closest(level, ridden.logicalPose().transformPositionInverse(point), across, upDown, candidate, test);
                if (aboard != null) {
                    return aboard;
                }
            }
            BlockPos nearest = closest(level, point, across, upDown, candidate, test);
            double distance = nearest == null ? Double.MAX_VALUE : nearest.distToCenterSqr(point);
            BoundingBox3d around = new BoundingBox3d(point.x - across, point.y - upDown, point.z - across, point.x + across, point.y + upDown, point.z + across);
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, around)) {
                if (airliner == ridden) {
                    continue;
                }
                Vec3 inPlot = airliner.logicalPose().transformPositionInverse(point);
                BlockPos found = closest(level, inPlot, across, upDown, candidate, test);
                if (found != null && found.distToCenterSqr(inPlot) < distance) {
                    nearest = found;
                    distance = found.distToCenterSqr(inPlot);
                }
            }
            return nearest;
        }

        @Nullable
        static State read(BlockEntity blockEntity, Direction nose) {
            Level level = blockEntity.getLevel();
            if (Sable.HELPER.getContaining(blockEntity) == null) {
                return null;
            }
            Vec3 centre = Vec3.atCenterOf(blockEntity.getBlockPos());
            Vec3 position = Sable.HELPER.projectOutOfSubLevel(level, centre);
            Vec3 forward = direction(level, centre, position, nose);
            Vec3 right = direction(level, centre, position, nose.getClockWise());
            Vec3 up = direction(level, centre, position, Direction.UP);
            Vec3 velocity = Sable.HELPER.getVelocity(level, centre);
            Vector3d at = new Vector3d(position.x, position.y, position.z);
            double gravity = gravity(level, position);
            return new State(position, forward, right, up, velocity, gravity, DimensionPhysicsData.getAirPressure(level, at));
        }

        private static Vec3 direction(Level level, Vec3 centre, Vec3 position, Direction direction) {
            Vec3 tip = Sable.HELPER.projectOutOfSubLevel(level, centre.add(Vec3.atLowerCornerOf(direction.getNormal())));
            return tip.subtract(position).normalize();
        }
    }
}
