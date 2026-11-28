package dev.skyliners.airframe;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

enum RocketQuarter {
    FRONT_RIGHT(1, -1),
    BACK_RIGHT(1, 1),
    BACK_LEFT(-1, 1),
    FRONT_LEFT(-1, -1);

    static final int INNER = RocketLayout.SHAFT + 2;
    private static final int ROOMY = 4;

    private final int right;
    private final int back;

    RocketQuarter(int right, int back) {
        this.right = right;
        this.back = back;
    }

    int x(int across) {
        return right * across;
    }

    int z(int along) {
        return back * along;
    }

    static boolean roomy(int reach) {
        return reach - INNER >= ROOMY;
    }

    static int middle(int reach) {
        return (INNER + reach + 1) / 2;
    }

    static int gap(int reach, RandomSource random) {
        return roomy(reach) ? INNER + 1 + random.nextInt(reach - INNER - 1) : -1;
    }

    Direction side() {
        return right > 0 ? Direction.EAST : Direction.WEST;
    }

    Direction end() {
        return back > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
