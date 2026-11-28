package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.airframe.ZeppelinSize;
import dev.skyliners.block.Announcement;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.parachute.SafetyCanopy;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;

public final class ZeppelinFlight extends CraftFlight {
    private static final int SHOW_CONTROLS = 20;
    private static final int CLIMB = 60;
    private static final double CRUISE = 15;

    private final ZeppelinPilot pilot = new ZeppelinPilot();
    private ZeppelinSize size = ZeppelinSize.FULL;

    @Override
    public Craft craft() {
        return Craft.ZEPPELIN;
    }

    public void configure(List<ZeppelinPilot.Cell> cells, Map<Integer, List<BlockPos>> ahead, Map<Integer, List<BlockPos>> astern,
                          double gasAbove, double middleAft, ZeppelinSize size) {
        this.size = size;
        pilot.configure(cells, ahead, astern, gasAbove, middleAft);
    }

    public void wireControls(BlockPos rudder, BlockPos elevator, BlockPos port, BlockPos starboard, BlockPos lever) {
        pilot.wireControls(rudder, elevator, port, starboard, lever);
    }

    public ZeppelinSize size() {
        return size;
    }

    public static ZeppelinSize sizeOf(AutopilotBlockEntity autopilot) {
        ZeppelinFlight zeppelin = autopilot.flight(ZeppelinFlight.class);
        return zeppelin == null ? ZeppelinSize.FULL : zeppelin.size;
    }

    public ZeppelinPilot.Report report() {
        return pilot.report();
    }

    @Override
    boolean wired() {
        return pilot.wired();
    }

    @Override
    boolean assembledThroughSable() {
        return true;
    }

    @Override
    String unwiredKey() {
        return "message.skyliners.autopilot.no_burners";
    }

    @Override
    String assemblingKey() {
        return "message.skyliners.autopilot.assembling_zeppelin";
    }

    @Override
    String offKey() {
        return "message.skyliners.autopilot.off_zeppelin";
    }

    @Override
    List<BlockPos> links() {
        return pilot.links();
    }

    @Override
    void turn(Rotation turn) {
        pilot.turn(turn);
    }

    @Override
    void save(CompoundTag tag) {
        tag.put("Zeppelin", pilot.save());
    }

    @Override
    void load(CompoundTag tag, Rotation turn) {
        pilot.load(tag.getCompound("Zeppelin"), turn);
    }

    @Override
    void saveShared(CompoundTag tag) {
        tag.putString("ZeppelinSize", size.name());
    }

    @Override
    void loadShared(CompoundTag tag) {
        size = ZeppelinSize.named(tag.getString("ZeppelinSize"));
    }

    @Override
    void engage(AutopilotBlockEntity autopilot, SableFlight.State state) {
        pilot.engage(state);
    }

    @Override
    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        BlockPos origin = autopilot.getBlockPos();
        if (Math.floorMod(level.getGameTime() + origin.asLong(), AutopilotBlockEntity.ABOARD_LOOK) == 0) {
            SafetyCanopy.aboard(Aboard.players(autopilot), level.getGameTime());
        }
        double radio = keptAloft(level, autopilot, flight);
        autopilot.watchUnattended(level, flight, radio);
        if (autopilot.phase != AutopilotBlockEntity.Phase.OFF) {
            ZeppelinPilot.Orders orders = new ZeppelinPilot.Orders(autopilot.phase, autopilot.targetAltitude, autopilot.targetSpeed,
                autopilot.targetHeading, autopilot.lateral, autopilot.orbitX, autopilot.orbitZ, autopilot.orbitRadius, autopilot.landAtPin);
            follow(level, autopilot, flight, pilot.fly(level, origin, orders, flight, radio, SableFlight.mass(autopilot)));
            if (autopilot.phase != AutopilotBlockEntity.Phase.OFF
                && Math.floorMod(level.getGameTime() + origin.asLong(), SHOW_CONTROLS) == 0) {
                pilot.showControls(level, origin);
            }
        } else {
            pilot.flyByHand(level, origin, flight, radio, SableFlight.mass(autopilot));
        }
        watchArrival(autopilot, flight, radio);
    }

    private void follow(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight, AutopilotBlockEntity.Phase next) {
        if (next == AutopilotBlockEntity.Phase.OFF && autopilot.phase == AutopilotBlockEntity.Phase.TAKEOFF) {
            tooHeavy(level, autopilot, flight);
            return;
        }
        if (next == AutopilotBlockEntity.Phase.OFF) {
            pilot.rest(level, autopilot.getBlockPos(), flight, SableFlight.mass(autopilot));
            autopilot.settle(level);
            return;
        }
        autopilot.advance(next, AutopilotBlockEntity.Phase.LAND);
    }

    private void tooHeavy(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        pilot.rest(level, autopilot.getBlockPos(), flight, SableFlight.mass(autopilot));
        autopilot.phase = AutopilotBlockEntity.Phase.OFF;
        autopilot.changed();
        autopilot.thud();
        AutopilotBlockEntity.tell(level, flight.position(), Component.translatable("message.skyliners.autopilot.too_heavy"));
    }

    @Override
    void stop(ServerLevel level, AutopilotBlockEntity autopilot) {
        pilot.stop(level, autopilot.getBlockPos());
    }

    @Nullable
    @Override
    Component comeDown(AutopilotBlockEntity autopilot, SableFlight.State state) {
        autopilot.announcements.announce(Announcement.LANDING, autopilot);
        autopilot.phase = AutopilotBlockEntity.Phase.LAND;
        autopilot.lateral = AutopilotBlockEntity.Lateral.HEADING;
        autopilot.targetHeading = state.heading();
        autopilot.targetSpeed = 0;
        autopilot.changed();
        return Component.translatable("message.skyliners.autopilot.coming_down");
    }

    @Override
    int climb() {
        return CLIMB;
    }

    @Override
    double cruise() {
        return CRUISE;
    }

    @Override
    double ceiling(Level level, AutopilotBlockEntity autopilot, double highest) {
        SableFlight.State state = SableFlight.read(autopilot, autopilot.nose());
        double floats = state == null ? Double.NaN : pilot.ceiling(state, SableFlight.mass(autopilot));
        return Double.isNaN(floats) ? highest : Math.min(highest, floats);
    }
}
