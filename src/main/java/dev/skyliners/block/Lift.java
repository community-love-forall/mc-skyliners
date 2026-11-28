package dev.skyliners.block;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlock;
import com.simibubi.create.content.contraptions.elevator.ElevatorContraption;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class Lift {
    private static final double REACH = 3;
    private static final double ARRIVED = 0.25;

    private Lift() {
    }

    public record Floor(int y, String shortName, String longName) {
    }

    public record View(List<Floor> floors, int at, int target, int heading) {
    }

    @Nullable
    public static AbstractContraptionEntity beside(Level level, BlockPos pos) {
        AbstractContraptionEntity nearest = null;
        double best = REACH * REACH;
        for (AbstractContraptionEntity cabin : cabins(level)) {
            ElevatorColumn.ColumnCoords column = elevator(cabin).getGlobalColumn();
            double distance = Mth.square(column.x() - pos.getX()) + Mth.square(column.z() - pos.getZ());
            if (distance <= best) {
                best = distance;
                nearest = cabin;
            }
        }
        return nearest;
    }

    @Nullable
    public static AbstractContraptionEntity aboard(Level level, BlockEntity panel) {
        for (AbstractContraptionEntity cabin : cabins(level)) {
            if (cabin.getContraption().getBlockEntityClientSide(panel.getBlockPos()) == panel) {
                return cabin;
            }
        }
        return null;
    }

    private static List<AbstractContraptionEntity> cabins(Level level) {
        Map<Integer, WeakReference<AbstractContraptionEntity>> loaded = ContraptionHandler.loadedContraptions.get(level);
        List<AbstractContraptionEntity> cabins = new ArrayList<>();
        for (WeakReference<AbstractContraptionEntity> reference : loaded.values()) {
            AbstractContraptionEntity entity = reference.get();
            if (entity != null && entity.isAlive() && entity.getContraption() instanceof ElevatorContraption) {
                cabins.add(entity);
            }
        }
        return cabins;
    }

    private static ElevatorContraption elevator(AbstractContraptionEntity cabin) {
        return (ElevatorContraption) cabin.getContraption();
    }

    public static List<Floor> floors(AbstractContraptionEntity cabin) {
        List<Floor> floors = new ArrayList<>();
        for (IntAttached<Couple<String>> named : elevator(cabin).namesList) {
            floors.addFirst(new Floor(named.getFirst(), named.getSecond().getFirst(), named.getSecond().getSecond()));
        }
        return floors;
    }

    public static View view(AbstractContraptionEntity cabin, float partialTick) {
        ElevatorContraption elevator = elevator(cabin);
        List<Floor> floors = floors(cabin);
        double y = Mth.lerp(partialTick, cabin.yo, cabin.getY()) + elevator.getContactYOffset();
        int target = elevator.clientYTarget;
        int heading = Math.abs(target - y) < ARRIVED ? 0 : target > y ? 1 : -1;
        int at = -1;
        int targetIndex = -1;
        for (int i = 0; i < floors.size(); i++) {
            Floor floor = floors.get(i);
            if (at < 0 || Math.abs(floor.y() - y) < Math.abs(floors.get(at).y() - y)) {
                at = i;
            }
            targetIndex = floor.y() == target ? i : targetIndex;
        }
        return new View(floors, at, targetIndex, heading);
    }

    public static boolean send(Level level, AbstractContraptionEntity cabin, Floor floor) {
        if (level.isClientSide) {
            return false;
        }
        ElevatorContraption elevator = elevator(cabin);
        ElevatorColumn column = ElevatorColumn.get(level, elevator.getGlobalColumn());
        if (column == null || elevator.isTargetUnreachable(floor.y())) {
            return false;
        }
        BlockPos contact = column.contactAt(floor.y());
        BlockState state = level.getBlockState(contact);
        if (!(state.getBlock() instanceof ElevatorContactBlock block)) {
            return false;
        }
        block.callToContactAndUpdate(column, state, level, contact, false);
        return true;
    }
}
