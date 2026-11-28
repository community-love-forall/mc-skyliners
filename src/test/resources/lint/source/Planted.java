package planted;

import dev.skyliners.client.CameraShake;
import java.util.List;
import net.minecraft.client.Minecraft;

class Planted {
    private Level level;
    private long start;

    void nesting(List<Integer> cells, int plantedNesting) {
        for (int a : cells) {
            for (int b : cells) {
                if (a > b) {
                    while (plantedNesting > 0) {
                        plantedNesting--;
                    }
                }
            }
        }
    }

    void allowedNesting(List<Integer> cells) {
        for (int a : cells) {
            for (int b : cells) {
                if (a > b) {
                    a++;
                } else if (a < b) {
                    b++;
                } else if (a == 0) {
                    a--;
                }
                cells.forEach(c -> {
                    if (c > 0) {
                        for (int d : cells) {
                            if (d > c) {
                                d++;
                            }
                        }
                    }
                });
            }
        }
    }

    void lambdas() {
        run(() -> { plantedLambda(); again(); });
        run(() -> { again(); });
        run(() -> again());
        Runnable kept = () -> {
            again();
            again();
        };
        new Thread(() -> { plantedConstructorLambda(); again(); });
    }

    void time(float partialTick) {
        double plantedPartial = level.getGameTime() + partialTick;
        double fine = level.getGameTime() * 2;
        float plantedFloat = level.getGameTime() * 0.05f;
        float age = (float) (level.getGameTime() - start);
        float glow = glow(level.getGameTime());
        use((float) level.getBlockPos().getX() + plantedCast());
        use((float) (level.getBlockPos().getX() - level.getBlockPos().getZ()));
    }

    void prints(Exception plantedTrace) {
        System.out.println(plantedPrint());
        plantedTrace.printStackTrace();
    }

    void saves(Tag tag, Kind kind, Buffer buffer) {
        tag.putInt("plantedOrdinal", kind.ordinal());
        Kind read = Kind.values()[tag.getInt("plantedRead")];
        tag.putString("kind", kind.name());
        buffer.writeByte(kind.ordinal());
        Kind sent = Kind.values()[buffer.readByte()];
    }

    void client() {
        Object plantedClient = Minecraft.getInstance();
        Object plantedFullyNamed = net.minecraft.client.Minecraft.getInstance();
        Runnable shake = () -> CameraShake.impact(1);
        Runnable named = () -> net.minecraft.client.Minecraft.getInstance();
    }
}
