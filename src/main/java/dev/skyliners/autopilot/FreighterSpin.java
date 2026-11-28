package dev.skyliners.autopilot;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

public final class FreighterSpin {
    static final double LEAST_HEIGHT = 250;
    private static final float ROAR_VOLUME = 2.5F;
    private static final float ROAR_PITCH = 0.8F;

    public enum Answer implements StringRepresentable {
        SPINNING,
        BUSY,
        NOT_FLYING,
        TOO_LOW,
        SWITCHED_OFF,
        NO_SHIP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Stage {
        UNAVAILABLE, READY, ROLLING
    }

    private boolean rolling;
    private boolean ready;

    Answer start(ServerLevel level, AutopilotBlockEntity autopilot, FreighterPilot pilot, double radio) {
        Answer refused = refusal(autopilot, pilot, radio);
        if (refused != null) {
            return refused;
        }
        pilot.spin();
        rolling = true;
        Vec3 at = heardAt(autopilot);
        level.playSound(null, at.x, at.y, at.z, SkylinersRegistry.SPEED_BOOST.get(), SoundSource.BLOCKS, ROAR_VOLUME, ROAR_PITCH);
        autopilot.changed();
        return Answer.SPINNING;
    }

    void tick(AutopilotBlockEntity autopilot, FreighterPilot pilot, double radio) {
        boolean could = refusal(autopilot, pilot, radio) == null;
        boolean now = pilot.rolling();
        if (could != ready || now != rolling) {
            ready = could;
            rolling = now;
            autopilot.changed();
        }
    }

    @Nullable
    private static Answer refusal(AutopilotBlockEntity autopilot, FreighterPilot pilot, double radio) {
        if (!SkylinersConfig.FREIGHTER_SPIN.get()) {
            return Answer.SWITCHED_OFF;
        }
        if (pilot.rolling()) {
            return Answer.BUSY;
        }
        if (!FreighterJump.flyingAlong(autopilot)) {
            return Answer.NOT_FLYING;
        }
        return radio < LEAST_HEIGHT ? Answer.TOO_LOW : null;
    }

    Stage stage() {
        if (rolling) {
            return Stage.ROLLING;
        }
        return ready ? Stage.READY : Stage.UNAVAILABLE;
    }

    private static Vec3 heardAt(AutopilotBlockEntity autopilot) {
        Vec3 middle = FreighterFlight.middleOf(autopilot);
        return middle == null ? Vec3.atCenterOf(autopilot.getBlockPos()) : middle;
    }

    void saveShown(CompoundTag tag) {
        tag.putBoolean("FreighterSpinRolling", rolling);
        tag.putBoolean("FreighterSpinReady", ready);
    }

    void loadShown(CompoundTag tag) {
        rolling = tag.getBoolean("FreighterSpinRolling");
        ready = tag.getBoolean("FreighterSpinReady");
    }
}
