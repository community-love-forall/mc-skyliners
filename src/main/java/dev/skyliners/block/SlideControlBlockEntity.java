package dev.skyliners.block;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FrameProtection;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.entity.SlideRide;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class SlideControlBlockEntity extends BlockEntity {
    private static final int WATCH_TICKS = 10;
    private static final int CLEAR_CHECK_TICKS = 10;
    private static final double MOVING = 1.0;
    private static final double REACH_PER_SCALE = 8;
    private static final int DOOR_SEARCH = 3;
    private static final float ON_FROM = 0.1F;
    private static final float SEAT_INSET = 0.6F;
    private static final float LANE_MARGIN = 0.5F;
    private static final float OFF_SHORT = 0.4F;
    private static final float OFF_GROUND = 0.25F;
    private static final float GAS_VOLUME = 1.6F;
    private static final float LEVER_VOLUME = 0.8F;

    @Nullable
    private BlockPos door;
    private boolean deployed;
    private int ticks;
    private int lastTicks;
    @Nullable
    private EvacuationSlide.Plan plan;
    private boolean laid;
    private boolean held;
    private int cooldown;
    private float doorWas;
    private boolean linkChecked;

    public SlideControlBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SLIDE_CONTROL_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos door) {
        this.door = door;
        linkChecked = true;
        deployed = false;
        ticks = 0;
        lastTicks = 0;
        plan = null;
        laid = false;
        held = false;
        setChanged();
    }

    void findDoor() {
        if (level == null || door != null) {
            return;
        }
        BlockPos nearest = null;
        for (BlockPos at : BlockPos.betweenClosed(worldPosition.offset(-DOOR_SEARCH, -DOOR_SEARCH, -DOOR_SEARCH),
            worldPosition.offset(DOOR_SEARCH, DOOR_SEARCH, DOOR_SEARCH))) {
            if (PlugDoorBlock.isController(level.getBlockState(at)) && (nearest == null || at.distSqr(worldPosition) < nearest.distSqr(worldPosition))) {
                nearest = at.immutable();
            }
        }
        if (nearest != null) {
            configure(nearest.subtract(worldPosition));
        }
    }

    @Nullable
    public BlockPos served() {
        if (level == null || door == null) {
            return null;
        }
        mendLink();
        BlockPos at = worldPosition.offset(door);
        return PlugDoorBlock.isController(level.getBlockState(at)) ? at : null;
    }

    private void mendLink() {
        if (!linkChecked && level != null && door != null) {
            linkChecked = true;
            Turning.mend(level, worldPosition, List.of(door), PlugDoorBlock::isController, this::turnLink);
        }
    }

    private void turnLink(Rotation turn) {
        door = Turning.turn(door, turn);
        sync();
    }

    @Nullable
    private PlugDoorBlockEntity servedDoor() {
        BlockPos at = served();
        return at == null || level == null ? null : PlugDoorBlockEntity.of(level, at);
    }

    @Nullable
    public EvacuationSlide.Plan plan() {
        return plan;
    }

    public float progress(float partialTick) {
        return Mth.lerp(partialTick, lastTicks, ticks) / EvacuationSlide.INFLATE;
    }

    public void toggle(@Nullable Player player) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        server.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, LEVER_VOLUME, deployed ? 0.5F : 0.6F);
        if (deployed) {
            retract(server);
        } else {
            deploy(server, player);
        }
    }

    boolean packed() {
        return !deployed && ticks == 0;
    }

    void stow() {
        if (deployed && level instanceof ServerLevel server) {
            retract(server);
        }
    }

    private void deploy(ServerLevel level, @Nullable Player player) {
        PlugDoorBlockEntity served = servedDoor();
        Frame frame = frame();
        if (served == null || frame == null) {
            refuse(level, player, "no_door");
            return;
        }
        if (moving(level)) {
            refuse(level, player, "moving");
            return;
        }
        if (ticks == 0) {
            EvacuationSlide.Outcome outcome = EvacuationSlide.plan((x, y, z) -> cell(level, frame, x, y, z), maxDrop());
            if (outcome.plan() == null) {
                refuse(level, player, outcome.refusal().name().toLowerCase(Locale.ROOT));
                return;
            }
            plan = outcome.plan();
        } else if (ticks < EvacuationSlide.INFLATE) {
            gas(level, SkylinersRegistry.SLIDE_INFLATE.get());
        }
        deployed = true;
        held = false;
        doorWas = served.progress(1);
        served.set(true);
        lever();
        sync();
    }

    private void retract(ServerLevel level) {
        deployed = false;
        lever();
        if (ticks == 0) {
            plan = null;
            shutDoor();
        } else if (laid && anyoneOn(level)) {
            held = true;
            cooldown = CLEAR_CHECK_TICKS;
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.0F, 0.7F);
        } else {
            deflate(level);
        }
        sync();
    }

    private void deflate(ServerLevel level) {
        if (laid) {
            takeUp(level);
        }
        gas(level, SkylinersRegistry.SLIDE_DEFLATE.get());
    }

    private void refuse(ServerLevel level, @Nullable Player player, String why) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.6F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("message.skyliners.slide." + why), true);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SlideControlBlockEntity slide) {
        if (level instanceof ServerLevel server) {
            slide.tick(server);
        }
    }

    private void tick(ServerLevel level) {
        lastTicks = ticks;
        if (plan == null) {
            return;
        }
        PlugDoorBlockEntity served = servedDoor();
        if (served == null) {
            stowAway();
            return;
        }
        float doorOpen = served.progress(1);
        if (deployed && (level.getGameTime() % WATCH_TICKS == 0 && moving(level) || ticks > 0 && doorOpen < 1 || ticks == 0 && doorOpen < doorWas)) {
            retract(level);
        }
        doorWas = doorOpen;
        if (deployed) {
            if (ticks < EvacuationSlide.INFLATE && doorOpen >= 1) {
                if (ticks == 0) {
                    gas(level, SkylinersRegistry.SLIDE_INFLATE.get());
                }
                ticks++;
                lay(level, EvacuationSlide.stepsOut(plan, (float) ticks / EvacuationSlide.INFLATE));
                if (ticks == 1 || ticks == EvacuationSlide.INFLATE) {
                    sync();
                }
                setChanged();
            } else if (ticks == EvacuationSlide.INFLATE) {
                carry(level);
            }
        } else if (held) {
            carry(level);
            if (--cooldown <= 0) {
                cooldown = CLEAR_CHECK_TICKS;
                if (!anyoneOn(level)) {
                    held = false;
                    deflate(level);
                    sync();
                }
            }
        } else if (ticks > 0) {
            ticks--;
            if (ticks == 0) {
                plan = null;
                shutDoor();
                sync();
            }
            setChanged();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SlideControlBlockEntity slide) {
        slide.lastTicks = slide.ticks;
        if (slide.plan == null || slide.held) {
            return;
        }
        if (slide.deployed) {
            PlugDoorBlockEntity served = slide.servedDoor();
            if (slide.ticks < EvacuationSlide.INFLATE && served != null && served.progress(1) >= 1) {
                slide.ticks++;
            }
        } else {
            slide.ticks = Math.max(0, slide.ticks - 1);
        }
    }

    @Nullable
    private Frame frame() {
        BlockPos at = served();
        if (at == null || level == null) {
            return null;
        }
        BlockState part = level.getBlockState(at);
        return new Frame(at, part.getValue(PlugDoorBlock.FACING), PlugDoorBlock.right(part));
    }

    private record Frame(BlockPos door, Direction out, Direction right) {
        BlockPos cell(int x, int y, int z) {
            return door.relative(right, x).above(y).relative(out, z);
        }

        Vec3 point(double x, double y, double z) {
            Vec3 corner = Vec3.atBottomCenterOf(door);
            return corner.add(Vec3.atLowerCornerOf(right.getNormal()).scale(x - 0.5)).add(0, y, 0)
                .add(Vec3.atLowerCornerOf(out.getNormal()).scale(z - 0.5));
        }

        Vec3 local(Vec3 point) {
            Vec3 from = point.subtract(Vec3.atBottomCenterOf(door));
            return new Vec3(from.dot(Vec3.atLowerCornerOf(right.getNormal())) + 0.5, from.y, from.dot(Vec3.atLowerCornerOf(out.getNormal())) + 0.5);
        }
    }

    private static EvacuationSlide.Cell cell(ServerLevel level, Frame frame, int x, int y, int z) {
        Vec3 point = SableFlight.toWorld(level, Vec3.atCenterOf(frame.cell(x, y, z)));
        BlockPos hit = SableFlight.find(level, point, SlideControlBlockEntity::solid);
        if (hit == null) {
            return EvacuationSlide.Cell.OPEN;
        }
        BlockState state = level.getBlockState(hit);
        return state.is(FrameProtection.UNBREAKABLE) || state.getBlock() instanceof AirstairStepBlock
            ? EvacuationSlide.Cell.BLOCKED : EvacuationSlide.Cell.GROUND;
    }

    private static boolean solid(BlockState state) {
        return !state.isAir() && !state.canBeReplaced() && !(state.getBlock() instanceof SlideStepBlock);
    }

    private static float maxDrop() {
        return (float) (REACH_PER_SCALE * SkylinersConfig.SCALE.get());
    }

    private boolean moving(ServerLevel level) {
        return SableFlight.velocity(level, Vec3.atCenterOf(worldPosition)).length() > MOVING;
    }

    private void lay(ServerLevel level, int[][] steps) {
        Frame frame = frame();
        if (frame == null || steps.length == 0) {
            return;
        }
        BlockState block = SkylinersRegistry.SLIDE_STEP.get().defaultBlockState();
        for (int[] step : steps) {
            BlockPos at = frame.cell(step[0], step[1], step[2]);
            BlockState there = level.getBlockState(at);
            if (there.isAir() || there.canBeReplaced()) {
                level.setBlock(at, SlideStepBlock.step(block, frame.out().getOpposite(), step[3]), Block.UPDATE_ALL);
            }
        }
        laid = true;
    }

    private void takeUp(ServerLevel level) {
        Frame frame = frame();
        if (frame != null && plan != null) {
            for (int[] step : EvacuationSlide.steps(plan)) {
                BlockPos at = frame.cell(step[0], step[1], step[2]);
                if (level.getBlockState(at).getBlock() instanceof SlideStepBlock) {
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        laid = false;
    }

    public boolean holds(Level level, BlockPos pos) {
        Frame frame = frame();
        if (!laid || level != this.level || frame == null || plan == null) {
            return false;
        }
        for (int[] step : EvacuationSlide.steps(plan)) {
            if (pos.equals(frame.cell(step[0], step[1], step[2]))) {
                return true;
            }
        }
        return false;
    }

    private <T extends Entity> List<T> around(ServerLevel level, Frame frame, EvacuationSlide.Path path, Class<T> type) {
        AABB all = null;
        for (int corner = 0; corner < 8; corner++) {
            double x = (corner & 1) == 0 ? -1 : EvacuationSlide.WIDTH + 1;
            double y = (corner & 2) == 0 ? path.groundY() - 1 : 3;
            double z = (corner & 4) == 0 ? 0 : 2 + path.reach();
            Vec3 point = SableFlight.toWorld(level, frame.point(x, y, z));
            all = all == null ? new AABB(point, point) : all.minmax(new AABB(point, point));
        }
        return level.getEntitiesOfClass(type, all, Entity::isAlive);
    }

    private Vec3 feet(ServerLevel level, Frame frame, Entity entity) {
        return frame.local(SableFlight.toPlot(level, worldPosition, entity.position(), false));
    }

    private void carry(ServerLevel level) {
        Frame frame = frame();
        if (frame == null || plan == null) {
            return;
        }
        EvacuationSlide.Path path = plan.path();
        for (LivingEntity entity : around(level, frame, path, LivingEntity.class)) {
            if (entity.isPassenger() || entity.isVehicle() || entity.isSpectator() || entity instanceof ArmorStand || entity instanceof Player player && player.getAbilities().flying) {
                continue;
            }
            Vec3 feet = feet(level, frame, entity);
            float u = (float) feet.z - 1;
            if (u < ON_FROM || u > path.rideEnd() - OFF_SHORT || feet.x < -LANE_MARGIN || feet.x > EvacuationSlide.WIDTH + LANE_MARGIN) {
                continue;
            }
            float surface = path.surface(u);
            if (feet.y < surface - 1 || feet.y > surface + 1.2) {
                continue;
            }
            float along = path.along(u);
            EvacuationSlide.Point point = path.at(along);
            Vec3 seat = frame.point(Mth.clamp(feet.x, SEAT_INSET, EvacuationSlide.WIDTH - SEAT_INSET), point.y(), 1 + point.u());
            Vec3 seatInWorld = SableFlight.toWorld(level, seat);
            Vec3 out = SableFlight.toWorld(level, seat.add(Vec3.atLowerCornerOf(frame.out().getNormal()))).subtract(seatInWorld);
            Vec3 up = SableFlight.toWorld(level, seat.add(0, 1, 0)).subtract(seatInWorld);
            SlideRide.carry(level, entity, seatInWorld, out, up, plan, along);
        }
    }

    private boolean anyoneOn(ServerLevel level) {
        Frame frame = frame();
        if (frame == null || plan == null) {
            return false;
        }
        EvacuationSlide.Path path = plan.path();
        if (!around(level, frame, path, SlideRide.class).isEmpty()) {
            return true;
        }
        for (LivingEntity entity : around(level, frame, path, LivingEntity.class)) {
            Vec3 feet = feet(level, frame, entity);
            float u = (float) feet.z - 1;
            if (u >= ON_FROM && u <= path.reach() && feet.x > -1 && feet.x < EvacuationSlide.WIDTH + 1) {
                float surface = path.surface(u);
                if (feet.y > Math.max(surface - 1.5, path.groundY() + OFF_GROUND) && feet.y < surface + 2) {
                    return true;
                }
            }
        }
        return false;
    }

    private void shutDoor() {
        PlugDoorBlockEntity served = servedDoor();
        if (served != null) {
            served.set(false);
        }
    }

    private void lever() {
        if (level != null && getBlockState().getValue(SlideControlBlock.DEPLOYED) != deployed) {
            level.setBlock(worldPosition, getBlockState().setValue(SlideControlBlock.DEPLOYED, deployed), Block.UPDATE_CLIENTS);
        }
    }

    private void gas(ServerLevel level, SoundEvent sound) {
        BlockPos at = served();
        level.playSound(null, at == null ? worldPosition : at, sound, SoundSource.BLOCKS, GAS_VOLUME, 1.0F);
    }

    public void stowAway() {
        if (level instanceof ServerLevel server && laid) {
            takeUp(server);
        }
        deployed = false;
        held = false;
        ticks = 0;
        plan = null;
        sync();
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
        if (door != null) {
            tag.put("Door", NbtUtils.writeBlockPos(door));
        }
        Turning.save(tag, getBlockState());
        tag.putBoolean("Deployed", deployed);
        tag.putInt("Ticks", ticks);
        tag.putBoolean("Laid", laid);
        tag.putBoolean("Held", held);
        if (plan != null) {
            tag.putFloat("Angle", plan.angle());
            tag.putFloat("ToeY", plan.toeY());
            tag.putFloat("Toe", plan.toe());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        door = Turning.turn(NbtUtils.readBlockPos(tag, "Door").orElse(null), Turning.since(tag, getBlockState()));
        deployed = tag.getBoolean("Deployed");
        int count = ToldTicks.count(level, ticks, Mth.clamp(tag.getInt("Ticks"), 0, EvacuationSlide.INFLATE), deployed);
        lastTicks = count == ticks ? lastTicks : count;
        ticks = count;
        laid = tag.getBoolean("Laid");
        held = tag.getBoolean("Held");
        plan = tag.contains("Angle") ? new EvacuationSlide.Plan(tag.getFloat("Angle"), tag.getFloat("ToeY"), tag.getFloat("Toe")) : null;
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
