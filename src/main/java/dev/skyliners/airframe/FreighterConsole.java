package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.console.ConsoleBlock;
import dev.skyliners.console.ConsoleBlockEntity;
import dev.skyliners.console.ConsoleShape;
import dev.skyliners.block.Mount;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class FreighterConsole {
    private static final double INNER = 1.95;
    private static final double OUTER = 2.7;
    private static final double SWEEP = 72;
    private static final List<Supplier<? extends Block>> MODULES = List.of(FreighterConsole::climbOrSwitches, FreighterConsole::slamOrReadouts,
        SkylinersRegistry.CONSOLE_SPIN, SkylinersRegistry.CONSOLE_BOOST, FreighterConsole::jumpOrReadouts, SkylinersRegistry.CONSOLE_SCANNER,
        FreighterConsole::readoutsOrSwitches);
    private static final List<Supplier<? extends Block>> MODULES_NO_SPIN = List.of(FreighterConsole::climbOrSwitches,
        FreighterConsole::slamOrReadouts, SkylinersRegistry.CONSOLE_BOOST, SkylinersRegistry.CONSOLE_SCANNER, FreighterConsole::jumpOrReadouts,
        SkylinersRegistry.CONSOLE_ENGINES, FreighterConsole::readoutsOrSwitches);

    private FreighterConsole() {
    }

    private static Block jumpOrReadouts() {
        return SkylinersConfig.FREIGHTER_HYPERSPACE_JUMP.get() ? SkylinersRegistry.CONSOLE_JUMP.get() : SkylinersRegistry.CONSOLE_READOUTS.get();
    }

    private static Block climbOrSwitches() {
        return SkylinersConfig.FREIGHTER_CLIMB_BOOST.get() ? SkylinersRegistry.CONSOLE_CLIMB.get() : SkylinersRegistry.CONSOLE_SWITCHES.get();
    }

    private static Block slamOrReadouts() {
        return SkylinersConfig.FREIGHTER_SLAM_LANDING.get() ? SkylinersRegistry.CONSOLE_SLAM.get() : SkylinersRegistry.CONSOLE_READOUTS.get();
    }

    private static Block readoutsOrSwitches() {
        return SkylinersConfig.FREIGHTER_SLAM_LANDING.get() ? SkylinersRegistry.CONSOLE_READOUTS.get() : SkylinersRegistry.CONSOLE_SWITCHES.get();
    }

    static void build(HullLayout layout, BlockPos head) {
        if (!SkylinersConfig.FREIGHTER_CONSOLE.get()) {
            return;
        }
        List<Supplier<? extends Block>> modules = SkylinersConfig.FREIGHTER_SPIN.get() ? MODULES : MODULES_NO_SPIN;
        double step = 2 * SWEEP / modules.size();
        for (int slice = 0; slice < modules.size(); slice++) {
            double from = -SWEEP + step * slice;
            module(layout, head, modules.get(slice).get(), from, from + step, slice == 0, slice == modules.size() - 1);
        }
    }

    private static void module(HullLayout layout, BlockPos head, Block kind, double from, double to, boolean first, boolean last) {
        double middleX = head.getX() + 0.5;
        double middleZ = head.getZ() + 0.5;
        double bearing = Math.toRadians((from + to) / 2);
        double out = (INNER + OUTER) / 2;
        BlockPos at = BlockPos.containing(middleX + out * Math.sin(bearing), head.getY(), middleZ - out * Math.cos(bearing));
        if (!layout.isOpen(at.getX(), at.getY(), at.getZ())) {
            return;
        }
        Direction facing = Direction.getNearest((float) -Math.sin(bearing), 0, (float) Math.cos(bearing));
        BlockState module = kind.defaultBlockState().setValue(ConsoleBlock.FACING, facing).setValue(ConsoleBlock.MOUNT, Mount.FLOOR);
        layout.set(at.getX(), at.getY(), at.getZ(), module);
        ConsoleShape.Facet facet = new ConsoleShape.Facet(middleX - (at.getX() + 0.5), middleZ - (at.getZ() + 0.5), INNER, OUTER, from, to,
            first, last);
        BlockPos toHead = head.subtract(at);
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof ConsoleBlockEntity console) {
                console.arc(facet, toHead, rotation);
            }
        });
    }
}
