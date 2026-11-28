package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.AirstairControllerBlockEntity;
import dev.skyliners.block.AirstairFlight;
import dev.skyliners.block.RocketStairsBlockEntity;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

final class RocketAirstairs implements RocketPiece {
    private static final int LEFT_COLUMN = -RocketLayout.DOOR_HALF;
    private static final int RIGHT_COLUMN = RocketLayout.DOOR_HALF;
    private static final int WIDTH = RIGHT_COLUMN - LEFT_COLUMN + 1;
    private static final int BUTTON_ACROSS = RIGHT_COLUMN + 1;
    private static final int BUTTON_UP = 2;
    private static final int CALL_BUTTON_UP = 1;
    private static final int LEAVES_DEEPEST = 2;
    private static final int LOWER_GROUND = 6;

    private final RocketLayout layout;

    RocketAirstairs(RocketLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted() {
        return SkylinersConfig.ROCKET_AIRSTAIRS.get();
    }

    @Override
    public void build() {
        if (layout.floors().isEmpty()) {
            return;
        }
        int floor = layout.floors().getFirst();
        int front = frontRow(floor);
        int leaves = leavesRow(floor, front);
        Button spot = button(floor, leaves);
        if (spot == null) {
            return;
        }
        BlockPos button = spot.at();
        BlockPos head = new BlockPos(RIGHT_COLUMN, floor + 1, front);
        BlockPos doorway = new BlockPos(RIGHT_COLUMN, floor + 1, leaves);
        doors(doorway);
        int mouthRow = floor - 1;
        int mouth = mouth(mouthRow, front);
        int bay = bayRoom(mouthRow, front + mouth);
        int reaching = AirstairFlight.sectionsFor(floor + 1 + LOWER_GROUND, bay);
        int rise = reaching > 0 ? floor + 1 + LOWER_GROUND : floor + 1;
        int fitting = reaching > 0 ? reaching : AirstairFlight.sectionsFor(rise, bay);
        int sections = fitting > 0 ? fitting : AirstairFlight.MOST_SECTIONS;
        List<AirstairControllerBlockEntity.Step> hatch = hatch(mouthRow, button);
        float inset = hatchInset(front);
        layout.set(button.getX(), button.getY(), button.getZ(), SkylinersRegistry.ROCKET_STAIRS_BUTTON.get().defaultBlockState()
            .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, spot.facing()));
        Rigging rigging = new Rigging(head.subtract(button), doorway.subtract(button), rise, sections, hatch, inset, mouth);
        layout.fit(button, (blockEntity, rotation) -> rig(blockEntity, rigging, rotation));
        callButton();
    }

    @Nullable
    private Button button(int floor, int leaves) {
        int y = floor + BUTTON_UP;
        int z = insideSkin(BUTTON_ACROSS, y);
        boolean held = z < 0 && layout.isOpen(BUTTON_ACROSS, y, z) && !layout.isOpen(BUTTON_ACROSS, y, z - 1);
        if (held && layout.isOpen(BUTTON_ACROSS, y, z + 1)) {
            return new Button(new BlockPos(BUTTON_ACROSS, y, z), Direction.SOUTH);
        }
        int inside = leaves + 1;
        boolean onJamb = layout.isOpen(RIGHT_COLUMN, y, inside) && !layout.isOpen(RIGHT_COLUMN + 1, y, inside);
        return onJamb ? new Button(new BlockPos(RIGHT_COLUMN, y, inside), Direction.WEST) : null;
    }

    private record Button(BlockPos at, Direction facing) {
    }

    private int frontRow(int floor) {
        int front = 0;
        for (int x = LEFT_COLUMN; x <= RIGHT_COLUMN; x++) {
            front = Math.min(front, layout.frontSkin(x, floor));
        }
        return front;
    }

    private int leavesRow(int floor, int front) {
        for (int z = front; z <= front + LEAVES_DEEPEST && z < 0; z++) {
            if (jambsAt(floor, z)) {
                return z;
            }
        }
        return front;
    }

    private boolean jambsAt(int floor, int z) {
        for (int y = floor + 1; y <= floor + RocketLayout.DOOR_ROWS; y++) {
            if (layout.isOpen(LEFT_COLUMN - 1, y, z) || layout.isOpen(RIGHT_COLUMN + 1, y, z)) {
                return false;
            }
        }
        return true;
    }

    private void doors(BlockPos corner) {
        BlockState shut = SkylinersRegistry.AIRLOCK_DOOR.get().shut(Direction.NORTH);
        for (int x = LEFT_COLUMN; x <= RIGHT_COLUMN; x++) {
            for (int up = 0; up < RocketLayout.DOOR_ROWS; up++) {
                layout.set(x, corner.getY() + up, corner.getZ(), shut);
            }
        }
    }

    private int insideSkin(int x, int y) {
        int z = layout.frontSkin(x, y);
        while (z < 0 && !layout.isOpen(x, y, z)) {
            z++;
        }
        return z;
    }

    private int mouth(int row, int front) {
        int deepest = 1;
        for (int x = LEFT_COLUMN; x <= RIGHT_COLUMN; x++) {
            deepest = Math.max(deepest, insideSkin(x, row) - front);
        }
        return deepest;
    }

    private int bayRoom(int row, int start) {
        int room = 0;
        while (start + room <= layout.reach() && openAcross(row, start + room)) {
            room++;
        }
        return room;
    }

    private boolean openAcross(int y, int z) {
        for (int x = LEFT_COLUMN; x <= RIGHT_COLUMN; x++) {
            if (!layout.isOpen(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private List<AirstairControllerBlockEntity.Step> hatch(int row, BlockPos button) {
        List<AirstairControllerBlockEntity.Step> hatch = new ArrayList<>();
        for (int x = LEFT_COLUMN; x <= RIGHT_COLUMN; x++) {
            for (int z = layout.frontSkin(x, row); z < insideSkin(x, row); z++) {
                hatch.add(new AirstairControllerBlockEntity.Step(new BlockPos(x, row, z).subtract(button), layout.stateAt(x, row, z)));
            }
        }
        return List.copyOf(hatch);
    }

    private float hatchInset(int front) {
        double middle = (LEFT_COLUMN + RIGHT_COLUMN) / 2.0;
        double radius = layout.radius();
        double surface = -Math.sqrt(Math.max(0, radius * radius - middle * middle));
        return (float) Math.max(0, surface - (front - 0.5));
    }

    private void callButton() {
        BlockState fin = SkylinersRegistry.ZEPPELIN_FABRIC.get().defaultBlockState();
        for (int out = layout.reach(); out > 0; out--) {
            BlockPos at = new BlockPos(out, CALL_BUTTON_UP, -out - 2);
            if (layout.stateAt(out, CALL_BUTTON_UP, -out - 1).is(fin.getBlock()) && layout.isOpen(at.getX(), at.getY(), at.getZ())) {
                layout.set(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.ROCKET_STAIRS_BUTTON.get().defaultBlockState()
                    .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.NORTH));
                return;
            }
        }
    }

    private static void rig(BlockEntity blockEntity, Rigging rigging, Rotation rotation) {
        if (blockEntity instanceof RocketStairsBlockEntity stairs) {
            Direction out = rotation.rotate(Direction.NORTH);
            Direction right = rotation.rotate(Direction.WEST);
            stairs.rigAirstairs(rigging.head().rotate(rotation), out, right, WIDTH, rigging.rise(), rigging.sections(),
                rigging.hatch().stream().map(part -> new AirstairControllerBlockEntity.Step(part.offset().rotate(rotation), part.state().rotate(rotation))).toList(),
                rigging.inset(), rigging.mouth());
            stairs.rigDoors(rigging.doorway().rotate(rotation), out, right, WIDTH, RocketLayout.DOOR_ROWS);
        }
    }

    private record Rigging(BlockPos head, BlockPos doorway, int rise, int sections, List<AirstairControllerBlockEntity.Step> hatch, float inset,
                           int mouth) {
    }
}
