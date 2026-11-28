package dev.skyliners.client;

import dev.skyliners.Aboard;
import dev.skyliners.autopilot.ZeppelinFlight;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.airframe.CameraSpot;
import dev.skyliners.airframe.ZeppelinSize;
import dev.skyliners.autopilot.Craft;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.network.client.SubLevelSnapshotInterpolator.Snapshot;
import dev.ryanhcode.sable.render.water_occlusion.WaterOcclusionRenderer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.LevelPlot;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.render.dispatcher.VanillaSubLevelRenderDispatcher;
import dev.ryanhcode.sable.sublevel.render.vanilla.VanillaChunkedSubLevelRenderData;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.CommonHooks;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class SableClient {
    private static final boolean SABLE = ModList.get().isLoaded("sable");
    private static final double CARRIED_SPEED = 1;
    private static final double MOST_INHERITED = 32;
    private static final double FURTHEST_FLOWN = 32;
    private static final double CLIMB_SPEED = 0.2;
    private static final double SLIDE_SPEED = 0.15;
    private static final double AIR_DRAG = 0.98;

    private SableClient() {
    }

    public record Attitude(double pitch, double roll, double heading, double airspeed, double verticalSpeed, double altitude) {
    }

    static void keepAboard(LocalPlayer player) {
        if (SABLE) {
            Access.keepAboard(player);
        }
    }

    static void settleJumps(LocalPlayer player) {
        if (SABLE) {
            Access.settleJumps(player);
        }
    }

    static Vec3 toWorld(Level level, Vec3 position) {
        return SABLE ? Access.toWorld(level, position) : position;
    }

    static Vec3 toPlot(Level level, BlockPos plot, Vec3 point, boolean lastTick) {
        return SABLE ? Access.toPlot(level, plot, point, lastTick) : point;
    }

    static Vec3 toDrawnPlot(Vec3 aboard, Vec3 point, float partialTick) {
        return SABLE ? Access.toDrawnPlot(aboard, point, partialTick) : point;
    }

    static Vec3 turnToPlot(BlockPos pos, Vec3 direction) {
        return SABLE ? Access.turnToPlot(pos, direction) : direction;
    }

    static int light(Level level, BlockPos pos) {
        int light = LevelRenderer.getLightColor(level, pos);
        return SABLE ? Access.light(pos, light) : light;
    }

    static boolean isAboard(@Nullable Entity player, BlockEntity blockEntity) {
        return SABLE && player != null && Access.isAboard(player, blockEntity);
    }

    @Nullable
    static Attitude attitude(BlockEntity blockEntity, Direction nose, float partialTick) {
        return SABLE ? Access.attitude(blockEntity, nose, partialTick) : null;
    }

    public record Ride(Vector3d position, Vector3d velocity, double heightAboveGround) {
    }

    @Nullable
    static Ride ride(Entity entity) {
        return SABLE ? Access.ride(entity) : null;
    }

    @Nullable
    static Ride ride(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() != null ? Access.ride(blockEntity) : null;
    }

    @Nullable
    static AutopilotBlockEntity autopilot(Entity entity) {
        return SABLE ? Access.autopilot(entity) : null;
    }

    static boolean rides(Entity entity, Vec3 aboard) {
        return SABLE && Access.rides(entity, aboard);
    }

    public record Frame(Vec3 origin, Direction nose, Craft craft, ZeppelinSize size) {
    }

    @Nullable
    static Frame frame(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() != null ? Access.frame(blockEntity) : null;
    }

    @Nullable
    static UUID airliner(BlockEntity blockEntity) {
        return SABLE && blockEntity.getLevel() != null ? Access.airliner(blockEntity) : null;
    }

    static void letGo(LivingEntity entity) {
        if (SABLE) {
            Access.letGo(entity);
        }
    }

    static void withoutWaterOcclusion(Runnable drawing) {
        if (!SABLE || !Access.waterOcclusionReachable) {
            drawing.run();
            return;
        }
        boolean enabled;
        try {
            enabled = Access.waterOcclusion(false);
        } catch (LinkageError notThere) {
            Access.waterOcclusionReachable = false;
            drawing.run();
            return;
        }
        try {
            drawing.run();
        } finally {
            Access.waterOcclusion(enabled);
        }
    }

    public record View(Vec3 eye, Vec3 forward, Vec3 up) {
    }

    @Nullable
    static View view(Vec3 point, Vec3 forward, Vec3 up, float partialTick) {
        return SABLE ? Access.view(point, forward, up, partialTick) : null;
    }

    public record Near(UUID airliner, Vec3 point) {
    }

    static List<Near> near(Level level, Vec3 point, double reach) {
        return SABLE ? Access.near(level, point, reach) : List.of();
    }

    public record Around(Vec3 point, double bottom, double top) {
    }

    static List<Around> around(Level level, Vec3 point, float partialTick) {
        return SABLE ? Access.around(level, point, partialTick) : List.of();
    }

    interface Shelter {
        AABB bounds();

        Vec3 among(double x, double y, double z);

        Vec3 up();
    }

    static List<Shelter> shelters(Level level, AABB box, float partialTick) {
        return SABLE ? Access.shelters(level, box, partialTick) : List.of();
    }

    public record Placing(Matrix4d transform, Quaterniond turn) {
    }

    @Nullable
    static Vec3 bodyCentre(UUID body) {
        return SABLE ? Access.bodyCentre(body) : null;
    }

    @Nullable
    static Placing placing(Vec3 point, float partialTick) {
        return SABLE ? Access.placing(point, partialTick) : null;
    }

    public record Ends(Vec3 middle, Vec3 back, Vec3 front) {
    }

    @Nullable
    static Ends ends(Vec3 aboard, Vec3 way, float partialTick) {
        return SABLE ? Access.ends(aboard, way, partialTick) : null;
    }

    static boolean drawBlocks(Vec3 aboard, RenderType layer, ShaderInstance shader, Matrix4f modelView, Vec3 camera) {
        if (!SABLE || !Access.drawingReachable) {
            return false;
        }
        try {
            return Access.drawBlocks(aboard, layer, shader, modelView, camera);
        } catch (LinkageError notThere) {
            Access.drawingReachable = false;
            return false;
        }
    }

    private static final class Access {
        static boolean waterOcclusionReachable = true;
        static boolean drawingReachable = true;
        static boolean sentReachable = true;

        static Vec3 toWorld(Level level, Vec3 position) {
            return Sable.HELPER.projectOutOfSubLevel(level, position);
        }

        static Vec3 toPlot(Level level, BlockPos plot, Vec3 point, boolean lastTick) {
            SubLevel airliner = Sable.HELPER.getContaining(level, plot);
            if (airliner == null || Sable.HELPER.getContaining(level, point) == airliner) {
                return point;
            }
            return (lastTick ? airliner.lastPose() : airliner.logicalPose()).transformPositionInverse(point);
        }

        static Vec3 toDrawnPlot(Vec3 aboard, Vec3 point, float partialTick) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(aboard);
            return airliner == null ? point : airliner.renderPose(partialTick).transformPositionInverse(point);
        }

        static Vec3 turnToPlot(BlockPos pos, Vec3 direction) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(pos);
            return airliner == null ? direction : airliner.logicalPose().transformNormalInverse(direction);
        }

        static int light(BlockPos pos, int light) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(pos);
            return airliner != null ? airliner.scaleLightColor(light) : light;
        }

        static boolean isAboard(Entity player, BlockEntity blockEntity) {
            SubLevel own = Sable.HELPER.getContainingClient(blockEntity);
            return own != null && own == Sable.HELPER.getTrackingOrVehicleSubLevel(player);
        }

        static void keepAboard(LocalPlayer player) {
            Vector3d inherited = ((LivingEntityMovementExtension) player).sable$getInheritedVelocity();
            if (inherited.lengthSquared() > MOST_INHERITED * MOST_INHERITED) {
                inherited.zero();
            }
            if (player.isPassenger() || player.isSpectator() || player.isSleeping() || player.isFallFlying()) {
                return;
            }
            Level level = player.level();
            SubLevel airliner = Sable.HELPER.getTrackingSubLevel(player);
            if (airliner == null) {
                airliner = cabinAround(level, player.getBoundingBox().getCenter());
                if (airliner == null) {
                    return;
                }
                ((EntityMovementExtension) player).sable$setTrackingSubLevel(airliner);
            }
            if (!player.getAbilities().flying) {
                climb(player, airliner);
            }
        }

        static void settleJumps(LocalPlayer player) {
            ClientSubLevelContainer container = SubLevelContainer.getContainer(player.clientLevel);
            if (container == null) {
                return;
            }
            for (ClientSubLevel ship : container.getAllSubLevels()) {
                if (ship.lastPose().position().distanceSquared(ship.logicalPose().position()) > FURTHEST_FLOWN * FURTHEST_FLOWN) {
                    carryOver(player, ship);
                    ship.updateLastPose();
                }
            }
        }

        private static void carryOver(LocalPlayer player, ClientSubLevel ship) {
            Vec3 among = ship.lastPose().transformPositionInverse(player.position());
            BoundingBox3ic blocks = ship.getPlot().getBoundingBox();
            boolean aboard = Sable.HELPER.getTrackingSubLevel(player) == ship
                || blocks != null && blocks.contains(new Vector3d(among.x, among.y, among.z));
            if (!aboard || player.isPassenger()) {
                return;
            }
            player.setPos(ship.logicalPose().transformPosition(among));
            player.setOldPosAndRot();
        }

        @Nullable
        private static SubLevel cabinAround(Level level, Vec3 point) {
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(point, point))) {
                Vec3 inPlot = airliner.logicalPose().transformPositionInverse(point);
                if (Sable.HELPER.getVelocity(level, airliner, inPlot).lengthSqr() >= CARRIED_SPEED * CARRIED_SPEED
                    && Aboard.insideHull(level, BlockPos.containing(inPlot))) {
                    return airliner;
                }
            }
            return null;
        }

        private static void climb(LocalPlayer player, SubLevel airliner) {
            Level level = player.level();
            BlockPos at = BlockPos.containing(airliner.logicalPose().transformPositionInverse(player.position()));
            if (CommonHooks.isLivingOnLadder(level.getBlockState(at), level, at, player).isEmpty()) {
                return;
            }
            player.resetFallDistance();
            Vec3 motion = player.getDeltaMovement();
            double up;
            if (player.horizontalCollision || player.input.jumping) {
                up = (CLIMB_SPEED - player.getGravity()) * AIR_DRAG;
            } else if (player.isSuppressingSlidingDownLadder()) {
                up = Math.max(motion.y, 0);
            } else {
                up = Math.max(motion.y, -SLIDE_SPEED);
            }
            player.setDeltaMovement(motion.x, up, motion.z);
        }

        @Nullable
        static Attitude attitude(BlockEntity blockEntity, Direction noseWay, float partialTick) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(blockEntity);
            if (airliner == null) {
                return null;
            }
            Pose3dc pose = airliner.renderPose(partialTick);
            Quaterniond orientation = new Quaterniond(pose.orientation());
            Vector3d nose = orientation.transform(new Vector3d(noseWay.getStepX(), 0, noseWay.getStepZ()));
            Direction starboard = noseWay.getClockWise();
            Vector3d right = orientation.transform(new Vector3d(starboard.getStepX(), 0, starboard.getStepZ()));
            Vector3d velocity = velocity(airliner);
            double pitch = Math.toDegrees(Math.asin(Math.clamp(nose.y, -1, 1)));
            double roll = Math.toDegrees(Math.asin(Math.clamp(-right.y, -1, 1)));
            double heading = (Math.toDegrees(Math.atan2(nose.x, -nose.z)) + 360) % 360;
            return new Attitude(pitch, roll, heading, velocity.dot(nose), velocity.y, pose.position().y());
        }

        @Nullable
        static Ride ride(Entity entity) {
            SubLevel airliner = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            return airliner == null ? null : ride(airliner, entity.level());
        }

        @Nullable
        static Ride ride(BlockEntity blockEntity) {
            SubLevel airliner = Sable.HELPER.getContainingClient(blockEntity);
            return airliner == null ? null : ride(airliner, blockEntity.getLevel());
        }

        @Nullable
        static AutopilotBlockEntity autopilot(Entity entity) {
            SubLevel airliner = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            return airliner == null ? null : autopilot(airliner.getPlot());
        }

        static boolean rides(Entity entity, Vec3 aboard) {
            SubLevel ridden = Sable.HELPER.getTrackingOrVehicleSubLevel(entity);
            return ridden != null && ridden == Sable.HELPER.getContainingClient(aboard);
        }

        @Nullable
        static Frame frame(BlockEntity blockEntity) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(blockEntity);
            if (airliner == null) {
                return null;
            }
            LevelPlot plot = airliner.getPlot();
            AutopilotBlockEntity autopilot = autopilot(plot);
            return autopilot == null ? null : frame(autopilot, plot.getBoundingBox());
        }

        @Nullable
        private static AutopilotBlockEntity autopilot(LevelPlot plot) {
            BoundingBox3ic bounds = plot.getBoundingBox();
            for (PlotChunkHolder holder : plot.getLoadedChunks()) {
                LevelChunk chunk = holder.getChunk();
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity found : chunk.getBlockEntities().values()) {
                    BlockPos at = found.getBlockPos();
                    if (found instanceof AutopilotBlockEntity autopilot && bounds.contains(at.getX(), at.getY(), at.getZ())) {
                        return autopilot;
                    }
                }
            }
            return null;
        }

        private static Frame frame(AutopilotBlockEntity autopilot, BoundingBox3ic bounds) {
            Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
            Vec3 centreline = Vec3.atCenterOf(autopilot.getBlockPos());
            OptionalInt feet = CameraSpot.feetUnderHead(autopilot.craft());
            double ground = feet.isPresent() ? autopilot.getBlockPos().getY() - feet.getAsInt() : bounds.minY();
            double tip = switch (nose) {
                case NORTH -> bounds.minZ();
                case SOUTH -> bounds.maxZ() + 1;
                case WEST -> bounds.minX();
                default -> bounds.maxX() + 1;
            };
            Vec3 origin = nose.getAxis() == Direction.Axis.Z
                ? new Vec3(centreline.x, ground, tip)
                : new Vec3(tip, ground, centreline.z);
            return new Frame(origin, nose, autopilot.craft(), ZeppelinFlight.sizeOf(autopilot));
        }

        @Nullable
        static UUID airliner(BlockEntity blockEntity) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(blockEntity);
            return airliner == null ? null : airliner.getUniqueId();
        }

        static void letGo(LivingEntity entity) {
            ((LivingEntityMovementExtension) entity).sable$getInheritedVelocity().zero();
        }

        static boolean waterOcclusion(boolean on) {
            boolean was = WaterOcclusionRenderer.isEnabled();
            WaterOcclusionRenderer.setIsEnabled(on);
            return was;
        }

        @Nullable
        static View view(Vec3 point, Vec3 forward, Vec3 up, float partialTick) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(point);
            if (airliner == null) {
                return null;
            }
            Pose3dc pose = airliner.renderPose(partialTick);
            return new View(pose.transformPosition(point), pose.transformNormal(forward).normalize(), pose.transformNormal(up).normalize());
        }

        static List<Near> near(Level level, Vec3 point, double reach) {
            BoundingBox3d around = new BoundingBox3d(point.x - reach, point.y - reach, point.z - reach, point.x + reach, point.y + reach, point.z + reach);
            List<Near> found = new ArrayList<>();
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, around)) {
                found.add(new Near(airliner.getUniqueId(), airliner.logicalPose().transformPositionInverse(point)));
            }
            return found;
        }

        static List<Around> around(Level level, Vec3 point, float partialTick) {
            List<Around> found = new ArrayList<>();
            for (SubLevel airliner : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(BlockPos.containing(point)))) {
                if (airliner instanceof ClientSubLevel drawn) {
                    BoundingBox3dc bounds = drawn.boundingBox();
                    found.add(new Around(drawn.renderPose(partialTick).transformPositionInverse(point), bounds.minY(), bounds.maxY()));
                }
            }
            return found;
        }

        static List<Shelter> shelters(Level level, AABB box, float partialTick) {
            List<Shelter> found = new ArrayList<>();
            BoundingBox3d near = new BoundingBox3d(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            for (SubLevel ship : Sable.HELPER.getAllIntersecting(level, near)) {
                if (ship instanceof ClientSubLevel drawn) {
                    BoundingBox3dc bounds = drawn.boundingBox();
                    AABB world = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());
                    Pose3dc pose = drawn.renderPose(partialTick);
                    Vector3d up = pose.orientation().transformInverse(new Vector3d(0, 1, 0));
                    found.add(new Sheltering(world, pose, new Vec3(up.x, up.y, up.z)));
                }
            }
            return found;
        }

        private record Sheltering(AABB bounds, Pose3dc pose, Vec3 up) implements Shelter {
            @Override
            public Vec3 among(double x, double y, double z) {
                return pose.transformPositionInverse(new Vec3(x, y, z));
            }
        }

        @Nullable
        static Vec3 bodyCentre(UUID id) {
            ClientLevel level = Minecraft.getInstance().level;
            ClientSubLevelContainer bodies = level == null ? null : SubLevelContainer.getContainer(level);
            if (bodies == null || !(bodies.getSubLevel(id) instanceof ClientSubLevel body) || body.isRemoved()) {
                return null;
            }
            Vector3dc at = body.logicalPose().position();
            return new Vec3(at.x(), at.y(), at.z());
        }

        @Nullable
        static Placing placing(Vec3 point, float partialTick) {
            ClientSubLevel airliner = Sable.HELPER.getContainingClient(point);
            if (airliner == null) {
                return null;
            }
            Pose3dc pose = airliner.renderPose(partialTick);
            return new Placing(pose.bakeIntoMatrix(new Matrix4d()), new Quaterniond(pose.orientation()));
        }

        @Nullable
        static Ends ends(Vec3 aboard, Vec3 way, float partialTick) {
            ClientSubLevel ship = Sable.HELPER.getContainingClient(aboard);
            BoundingBox3ic blocks = ship == null ? null : ship.getPlot().getBoundingBox();
            if (blocks == null) {
                return null;
            }
            Pose3dc pose = ship.renderPose(partialTick);
            Vec3 middle = pose.transformPosition(aboard);
            double back = 0;
            double front = 0;
            for (int corner = 0; corner < 8; corner++) {
                Vector3d at = new Vector3d((corner & 1) == 0 ? blocks.minX() : blocks.maxX() + 1, (corner & 2) == 0 ? blocks.minY() : blocks.maxY() + 1,
                    (corner & 4) == 0 ? blocks.minZ() : blocks.maxZ() + 1);
                pose.transformPosition(at, at);
                double along = (at.x - middle.x) * way.x + (at.y - middle.y) * way.y + (at.z - middle.z) * way.z;
                back = Math.min(back, along);
                front = Math.max(front, along);
            }
            return new Ends(middle, middle.add(way.scale(back)), middle.add(way.scale(front)));
        }

        static boolean drawBlocks(Vec3 aboard, RenderType layer, ShaderInstance shader, Matrix4f modelView, Vec3 camera) {
            ClientSubLevel ship = Sable.HELPER.getContainingClient(aboard);
            if (ship == null || !(ship.getRenderData() instanceof VanillaChunkedSubLevelRenderData blocks)) {
                return false;
            }
            VanillaSubLevelRenderDispatcher.setupDynamicEffects(shader, true, true);
            blocks.renderChunkedSubLevel(layer, shader, modelView, camera.x, camera.y, camera.z);
            VanillaSubLevelRenderDispatcher.setupDynamicEffects(shader, false, true);
            return true;
        }

        private static Ride ride(SubLevel airliner, Level level) {
            Vector3dc middle = airliner.logicalPose().position();
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(middle.x()), Mth.floor(middle.z()));
            return new Ride(new Vector3d(middle), velocity(airliner), middle.y() - ground);
        }

        private static Vector3d velocity(SubLevel airliner) {
            Vector3d sent = sentReachable && airliner instanceof ClientSubLevel shown ? sentVelocity(shown) : null;
            return sent != null ? sent : new Vector3d(airliner.logicalPose().position()).sub(airliner.lastPose().position())
                .mul(SharedConstants.TICKS_PER_SECOND);
        }

        @Nullable
        private static Vector3d sentVelocity(ClientSubLevel airliner) {
            try {
                ClientSubLevelContainer container = SubLevelContainer.getContainer(airliner.getLevel());
                return container == null ? null : between(airliner.getInterpolator().buffer, container.getInterpolation().getTickPointer());
            } catch (LinkageError notThere) {
                sentReachable = false;
                return null;
            }
        }

        @Nullable
        private static Vector3d between(List<Snapshot> sent, double tick) {
            Snapshot from;
            Snapshot to;
            synchronized (sent) {
                if (sent.size() < 2) {
                    return null;
                }
                int after = 1;
                while (after < sent.size() - 1 && sent.get(after).gameTick() <= tick) {
                    after++;
                }
                from = sent.get(after - 1);
                to = sent.get(after);
            }
            int ticks = to.gameTick() - from.gameTick();
            return ticks <= 0 ? null : new Vector3d(to.pose().position()).sub(from.pose().position())
                .mul((double) SharedConstants.TICKS_PER_SECOND / ticks);
        }
    }
}
